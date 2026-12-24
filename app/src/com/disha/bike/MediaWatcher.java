package com.disha.bike;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MediaWatcher {

    public interface Listener {
        void onMediaChanged(String title, String artist, String packageName, Bitmap artwork, boolean isPlaying);
    }

    // Singleton instance so static start(context) / stop() / refresh() work cleanly
    private static MediaWatcher instance;
    private static Listener globalListener;

    // Volatile snapshots for MainActivity / BikeService to read directly
    public static volatile String currentTitle = "";
    public static volatile String currentArtist = "";
    public static volatile String currentPackage = "";
    public static volatile Bitmap currentArtwork = null;
    public static volatile boolean isPlaying = false;

    private final Context context;
    private final ComponentName listenerComponent;
    private final MediaSessionManager sessionManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Track ALL active controllers so we catch playback starting in any app
    private final Map<MediaSession.Token, MediaController> controllersMap = new HashMap<>();
    private final Map<MediaSession.Token, MediaController.Callback> callbacksMap = new HashMap<>();
    private MediaController activeController;

    // Prevent redundant BLE writes when nothing actually changed
    private String lastSentTitle = "";
    private String lastSentArtist = "";
    private boolean lastSentPlaying = false;
    private boolean forceNextBikePush = false;

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsChangedListener =
            this::updateControllersAndPick;

    private MediaWatcher(Context context, Class<?> notificationListenerClass) {
        this.context = context.getApplicationContext();
        this.listenerComponent = new ComponentName(this.context, notificationListenerClass);
        this.sessionManager = (MediaSessionManager) this.context.getSystemService(Context.MEDIA_SESSION_SERVICE);
    }

    /** Optional: attach a UI or BikeService callback to receive live updates + artwork. */
    public static void setListener(Listener listener) {
        globalListener = listener;
        if (instance != null) {
            instance.emitCurrent(false);
        }
    }

    /** Matches MapsListener.java: MediaWatcher.start(this); */
    public static void start(Context context) {
        if (instance == null) {
            instance = new MediaWatcher(context, context.getClass());
        }
        try {
            // Avoid duplicate listener registration
            try {
                instance.sessionManager.removeOnActiveSessionsChangedListener(instance.sessionsChangedListener);
            } catch (Exception ignored) {}

            instance.sessionManager.addOnActiveSessionsChangedListener(
                    instance.sessionsChangedListener, instance.listenerComponent, instance.mainHandler);

            List<MediaController> controllers =
                    instance.sessionManager.getActiveSessions(instance.listenerComponent);
            BikeService.log("MediaWatcher started, active sessions=" + (controllers != null ? controllers.size() : 0));
            instance.forceNextBikePush = true;
            instance.updateControllersAndPick(controllers);
        } catch (SecurityException e) {
            BikeService.log("MediaWatcher start SecurityException: " + e.getMessage());
        }
    }

    /** Matches MapsListener.java: MediaWatcher.stop(); */
    public static void stop() {
        if (instance == null) return;
        try {
            instance.sessionManager.removeOnActiveSessionsChangedListener(
                    instance.sessionsChangedListener);
        } catch (Exception ignored) {}
        instance.detachAll();
        BikeService.log("MediaWatcher stopped");
    }

    /** Matches BikeService.java: MediaWatcher.refresh(); */
    public static void refresh() {
        if (instance == null) return;
        try {
            List<MediaController> controllers =
                    instance.sessionManager.getActiveSessions(instance.listenerComponent);
            BikeService.log("MediaWatcher refresh, active sessions=" + (controllers != null ? controllers.size() : 0));
            instance.forceNextBikePush = true;
            instance.updateControllersAndPick(controllers);
        } catch (SecurityException e) {
            BikeService.log("MediaWatcher refresh SecurityException: " + e.getMessage());
        }
    }

    private void updateControllersAndPick(List<MediaController> controllers) {
        if (controllers == null || controllers.isEmpty()) {
            detachAll();
            updateState("", "", "", null, false);
            return;
        }

        Set<MediaSession.Token> currentTokens = new HashSet<>();
        for (MediaController c : controllers) {
            MediaSession.Token token = c.getSessionToken();
            currentTokens.add(token);

            if (!controllersMap.containsKey(token)) {
                MediaController.Callback cb = new MediaController.Callback() {
                    @Override
                    public void onPlaybackStateChanged(PlaybackState state) {
                        pickBestAndEmit();
                    }

                    @Override
                    public void onMetadataChanged(MediaMetadata metadata) {
                        pickBestAndEmit();
                    }

                    @Override
                    public void onSessionDestroyed() {
                        refresh();
                    }
                };
                try {
                    c.registerCallback(cb, mainHandler);
                    controllersMap.put(token, c);
                    callbacksMap.put(token, cb);
                } catch (Exception e) {
                    BikeService.log("MediaWatcher registerCallback failed: " + e.getMessage());
                }
            }
        }

        // Clean up destroyed/removed sessions
        Set<MediaSession.Token> toRemove = new HashSet<>(controllersMap.keySet());
        toRemove.removeAll(currentTokens);
        for (MediaSession.Token oldToken : toRemove) {
            detachSingle(oldToken);
        }

        pickBestAndEmit();
    }

    private void pickBestAndEmit() {
        if (controllersMap.isEmpty()) {
            activeController = null;
            updateState("", "", "", null, false);
            return;
        }

        MediaController chosen = null;

        // 1. Prefer any session that is actively playing
        for (MediaController c : controllersMap.values()) {
            PlaybackState st = c.getPlaybackState();
            if (st != null && st.getState() == PlaybackState.STATE_PLAYING) {
                chosen = c;
                break;
            }
        }

        // 2. Fallback: keep current active controller if it still exists and has metadata
        if (chosen == null && activeController != null && controllersMap.containsKey(activeController.getSessionToken())) {
            MediaMetadata meta = activeController.getMetadata();
            if (meta != null) {
                chosen = activeController;
            }
        }

        // 3. Fallback: first session that has a title
        if (chosen == null) {
            for (MediaController c : controllersMap.values()) {
                MediaMetadata meta = c.getMetadata();
                if (meta != null && !extractTitle(meta).isEmpty()) {
                    chosen = c;
                    break;
                }
            }
        }

        // 4. Last resort: first available controller
        if (chosen == null) {
            chosen = controllersMap.values().iterator().next();
        }

        activeController = chosen;
        emitCurrent(false);
    }

    private void detachSingle(MediaSession.Token token) {
        MediaController c = controllersMap.remove(token);
        MediaController.Callback cb = callbacksMap.remove(token);
        if (c != null && cb != null) {
            try {
                c.unregisterCallback(cb);
            } catch (Exception ignored) {}
        }
        if (activeController != null && activeController.getSessionToken().equals(token)) {
            activeController = null;
        }
    }

    private void detachAll() {
        for (MediaSession.Token token : new HashSet<>(controllersMap.keySet())) {
            detachSingle(token);
        }
        activeController = null;
    }

    private void emitCurrent(boolean forceBike) {
        if (activeController == null) {
            updateState("", "", "", null, false);
            return;
        }

        MediaMetadata meta = activeController.getMetadata();
        PlaybackState state = activeController.getPlaybackState();
        boolean playing = state != null && state.getState() == PlaybackState.STATE_PLAYING;

        String title = "";
        String artist = "";
        Bitmap artwork = null;

        if (meta != null) {
            title = extractTitle(meta);
            artist = extractArtist(meta);

            artwork = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (artwork == null) {
                artwork = meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
            }
            if (artwork == null) {
                artwork = meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            }
        }

        if (forceBike) {
            forceNextBikePush = true;
        }

        updateState(title, artist, activeController.getPackageName(), artwork, playing);
    }

    private String extractTitle(MediaMetadata meta) {
        CharSequence t = meta.getText(MediaMetadata.METADATA_KEY_TITLE);
        if (t == null || t.length() == 0) {
            t = meta.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        }
        return t != null ? t.toString() : "";
    }

    private String extractArtist(MediaMetadata meta) {
        CharSequence a = meta.getText(MediaMetadata.METADATA_KEY_ARTIST);
        if (a == null || a.length() == 0) {
            a = meta.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
        }
        if (a == null || a.length() == 0) {
            a = meta.getText(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
        }
        return a != null ? a.toString() : "";
    }

    private void updateState(String title, String artist, String pkg, Bitmap art, boolean playing) {
        currentTitle = title != null ? title : "";
        currentArtist = artist != null ? artist : "";
        currentPackage = pkg != null ? pkg : "";
        currentArtwork = art;
        isPlaying = playing;

        boolean changed = forceNextBikePush
                || !currentTitle.equals(lastSentTitle)
                || !currentArtist.equals(lastSentArtist)
                || playing != lastSentPlaying;

        if (changed) {
            forceNextBikePush = false;
            lastSentTitle = currentTitle;
            lastSentArtist = currentArtist;
            lastSentPlaying = playing;

            BikeService.log("MediaWatcher update: pkg=" + currentPackage
                    + " playing=" + playing
                    + " title=\"" + currentTitle + "\""
                    + " artist=\"" + currentArtist + "\"");

            // Forward live media state straight to the TVS Raider cluster
            BikeService s = BikeService.instance;
            if (s != null) {
                if (playing && !currentTitle.isEmpty()) {
                    s.setMusic(currentTitle, currentArtist);
                } else {
                    s.setMusic("", "");
                }
            }
        }

        if (globalListener != null) {
            globalListener.onMediaChanged(currentTitle, currentArtist, currentPackage, currentArtwork, playing);
        }
    }
}
