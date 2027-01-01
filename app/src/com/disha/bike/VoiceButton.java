package com.disha.bike;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.telecom.TelecomManager;
import android.view.KeyEvent;

import java.util.List;

/**
 * The (i) button on the left handlebar. The bike reports a press as the low nibble of byte 11 of its
 * telemetry frame going to 4, and keeps it there until the phone says the voice assistant is active.
 * Each press is turned into the action chosen in Settings, and the bike is then told "active" for a
 * moment so it lets go and the next press is seen too.
 */
public final class VoiceButton {
    private VoiceButton() {}

    public static final String KEY = "iButton";
    public static final String OFF = "off", PLAY_PAUSE = "playpause", NEXT = "next", PREVIOUS = "previous",
            REPEAT = "repeat", SMART = "smart";
    /** Settings order: what is stored, and what the list shows. */
    public static final String[] ACTIONS = {OFF, PLAY_PAUSE, NEXT, PREVIOUS, REPEAT, SMART};
    public static final String[] LABELS = {"Off", "Play / pause", "Next track", "Previous track",
            "Repeat current track", "Answer or end a call, else play / pause"};

    private static final Handler main = new Handler(Looper.getMainLooper());
    /** The last state seen, so a press is the change into "pressed", not the state itself. */
    private static boolean seenFrame, wasDown;
    private static long lastClear;
    /** The call code (1 to 3) the bike showed last, 0 for none: the bike repeats it until the button is let go. */
    private static int lastCall;
    /** While the bike still shows the button down, ask it to let go again this often. */
    private static final long RETRY_MS = 4000;

    public static String action(Context c) {
        String a = BikeService.prefs(c).getString(KEY, OFF);
        for (String s : ACTIONS) if (s.equals(a)) return a;
        return OFF;
    }

    public static String label(Context c) {
        String a = action(c);
        for (int i = 0; i < ACTIONS.length; i++) if (ACTIONS[i].equals(a)) return LABELS[i];
        return LABELS[0];
    }

    /** The next connection starts from scratch: the button may already be down. */
    static void reset() {
        lastCall = 0;
        seenFrame = false;
        wasDown = false;
        lastClear = 0;
    }

    /** Byte 11 of each valid telemetry frame. */
    static void frame(BikeService s, int byte11) {
        int code = byte11 & 0x0F;
        boolean down = code == 4;
        String act = action(s);
        // While a call rings or runs the bike reports the button as 1, 2 or 3 instead of 4.
        boolean callCode = code >= 1 && code <= 3;
        if (act.equals(SMART) && seenFrame && callCode && code != lastCall) callButton(s, code);
        lastCall = callCode ? code : 0;   // a code already showing when connected is not a new press
        if (act.equals(OFF)) {
            wasDown = down;
            seenFrame = true;
            return;
        }
        long now = System.currentTimeMillis();
        if (!seenFrame) {
            // Left down from before this connection: let go of it, but do not act on it.
            seenFrame = true;
            wasDown = down;
            if (down) { lastClear = now; s.voiceClear(); }
            return;
        }
        if (down && !wasDown) {
            lastClear = now;
            run(s.getApplicationContext(), act);
            s.voiceClear();
        } else if (down && now - lastClear >= RETRY_MS) {
            lastClear = now;
            s.voiceClear();
        } else if (!down && wasDown) {
            s.voiceEnd();
        }
        wasDown = down;
    }

    /** A press during a call: while the phone rings it answers (whichever code the bike sends), during a call it ends it. */
    private static void callButton(BikeService s, int code) {
        final Context c = s.getApplicationContext();
        final boolean answer = code == 1 || CallWatcher.isRinging();
        BikeService.log("Bike call button " + code + ": " + (answer ? "answer" : "end the call"));
        main.post(() -> {
            try {
                callControl(c, answer);
            } catch (RuntimeException e) {
                BikeService.log("Call button failed: " + e.getClass().getSimpleName());
            }
        });
    }

    private static void run(final Context c, final String act) {
        BikeService.log("(i) button pressed: " + act);
        main.post(() -> {
            try {
                switch (act) {
                    case PLAY_PAUSE: key(c, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); break;
                    case NEXT: key(c, KeyEvent.KEYCODE_MEDIA_NEXT); break;
                    case PREVIOUS: key(c, KeyEvent.KEYCODE_MEDIA_PREVIOUS); break;
                    case REPEAT: repeat(c); break;
                    case SMART: smart(c); break;
                    default: break;
                }
            } catch (RuntimeException e) {
                BikeService.log("(i) button action failed: " + e.getClass().getSimpleName());
            }
        });
    }

    private static void key(Context c, int code) {
        AudioManager am = c.getSystemService(AudioManager.class);
        if (am == null) return;
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
    }

    /** Back to the start of the song that is playing (needs the notification access Disha already asks for). */
    private static void repeat(Context c) {
        MediaSessionManager m = c.getSystemService(MediaSessionManager.class);
        if (m == null) return;
        List<MediaController> list;
        try {
            list = m.getActiveSessions(new ComponentName(c, com.disha.MapsListener.class));
        } catch (SecurityException e) {
            BikeService.log("(i) button: no access to the music player (turn on notification access)");
            return;
        }
        MediaController pick = null;
        for (MediaController mc : list) {
            PlaybackState st = mc.getPlaybackState();
            if (st != null && st.getState() == PlaybackState.STATE_PLAYING) { pick = mc; break; }
            if (pick == null) pick = mc;
        }
        if (pick == null) {
            BikeService.log("(i) button: no music player is open");
            return;
        }
        pick.getTransportControls().seekTo(0);
    }

    /** Ringing: answer. In a call: end it. Otherwise play or pause the music. */
    private static void smart(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        int mode = am == null ? AudioManager.MODE_NORMAL : am.getMode();
        boolean ringing = CallWatcher.isRinging() || mode == AudioManager.MODE_RINGTONE;
        boolean inCall = mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION;
        BikeService.log("(i) button: ringing " + ringing + ", in a call " + inCall + ", sound mode " + mode
                + ", call permission " + canControlCalls(c));
        if (ringing) callControl(c, true);
        else if (inCall) callControl(c, false);
        else key(c, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
    }

    /** The call's own notification button first (works for phone calls and WhatsApp), then the system, then the headset button. */
    @SuppressWarnings("deprecation")
    private static void callControl(Context c, boolean accept) {
        if (accept ? CallWatcher.answerWithNotification(c) : CallWatcher.endWithNotification(c)) {
            BikeService.log("(i) button: pressed the call notification's " + (accept ? "Answer" : "Decline / Hang up") + " button");
            if (accept) {
                // Some calling apps (WhatsApp) ignore that from the background: if it still rings, use the headset button.
                main.postDelayed(() -> {
                    if (CallWatcher.isRinging()) {
                        BikeService.log("(i) button: still ringing, using the headset button");
                        key(c, KeyEvent.KEYCODE_HEADSETHOOK);
                    }
                }, 1500);
            }
            return;
        }
        TelecomManager tm = c.getSystemService(TelecomManager.class);
        if (tm != null && canControlCalls(c)) {
            try {
                if (accept) {
                    tm.acceptRingingCall();
                    BikeService.log("(i) button: asked the phone to answer");
                    return;
                }
                boolean ended = tm.endCall();
                BikeService.log("(i) button: asked the phone to end the call, " + (ended ? "done" : "nothing to end"));
                if (ended) return;
            } catch (SecurityException e) {
                BikeService.log("(i) button: call control refused");
            }
        } else {
            BikeService.log("(i) button: no call permission");
        }
        // The headset button answers a ringing call, but it would pause the music if the call is already on.
        if (accept) key(c, KeyEvent.KEYCODE_HEADSETHOOK);
        else BikeService.log("(i) button: could not end the call");
    }

    public static boolean canControlCalls(Context c) {
        return c.checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED;
    }
}
