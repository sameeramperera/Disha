package com.disha.bike;

import com.disha.MainActivity;
import com.disha.MapsListener;
import com.disha.rides.RideStore;
import com.disha.rides.RideTracker;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Keeps the Bluetooth LE link to the TVS cluster and writes navigation frames. */
@SuppressLint("MissingPermission")
public class BikeService extends Service {
    // TVS cluster BLE service ("TVSMVGSASBENTORQ" in ASCII).
    public static final UUID SERVICE = UUID.fromString("5456534d-5647-5341-5342-454e544f5251");
    static final UUID WRITE_CHAR = UUID.fromString("00005352-0000-1000-8000-00805f9b34fb");
    static final UUID NOTIFY_CHAR = UUID.fromString("00005354-0000-1000-8000-00805f9b34fb");
    static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    public static final String ACTION_CONNECT = "connect", ACTION_DISCONNECT = "disconnect";

    public static volatile BikeService instance;
    public static volatile String status = "Not connected";
    private static final List<String> LOG = new ArrayList<>();

    private final Handler h = new Handler(Looper.getMainLooper());
    private final ArrayDeque<Runnable> opsHigh = new ArrayDeque<>(); // Music, calls, nav, phone status
    private final ArrayDeque<Runnable> ops = new ArrayDeque<>();     // Low-priority (5A 55 image chunks)

    private boolean busy;
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic writeChar, notifyChar;
    private boolean wantConnected, ready;

    // The cluster leaves navigation mode after ~8 s without data, and it hides the navigation bar
    // ~1.5 s after the last update. So the last update is repeated every 0.7 s to keep the bar on screen.
    private static final long KEEPALIVE_MS = 700;
    /** Text last written to the bike, so it can be sent only when it changes. null = must send. */
    private String lastTextSent;
    private TvsProtocol.Nav lastNav;
    private long lastSendAt;
    private final java.util.Map<String, String> lastFromBike = new java.util.HashMap<>();

    // ---------- logging: shown live on the screen, and saved to one file per day ----------
    // The screen shows only this run's lines. With Settings > Developer options > Save logs to a
    // file on (the default), every line is also written to files/logs/dd-MM-yyyy.txt, the file of
    // the day it was logged. Only the newest KEEP_DAYS day files are kept: when an eighth day
    // starts, the oldest file is deleted.
    private static final int MEM_LINES = 5000;
    public static final int KEEP_DAYS = 7;
    private static final String DAY_FILE = "dd-MM-yyyy";
    private static final java.util.regex.Pattern DAY_NAME =
            java.util.regex.Pattern.compile("(\\d{2})-(\\d{2})-(\\d{4})\\.txt");
    private static final java.util.concurrent.ExecutorService LOG_IO =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private static java.io.File logDir;
    private static volatile boolean toFile;
    private static String lastDay = "";
    // Log thread only: the open day file and its day.
    private static java.io.Writer logOut;
    private static String openDay;

    public static void log(String s) {
        Date now = new Date();
        String day = new SimpleDateFormat("yyyy-MM-dd EEE", Locale.ROOT).format(now);
        String fileDay = new SimpleDateFormat(DAY_FILE, Locale.ROOT).format(now);
        String line = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(now) + " " + s;
        Log.i("Disha", line);
        synchronized (LOG) {
            if (!day.equals(lastDay)) {
                lastDay = day;
                addLine("---- " + day + " ----", fileDay);
            }
            addLine(line, fileDay);
        }
    }

    /** Caller holds LOG. */
    private static void addLine(final String line, final String fileDay) {
        LOG.add(line);
        while (LOG.size() > MEM_LINES) LOG.remove(0);
        if (toFile) LOG_IO.execute(() -> writeLine(fileDay, line));
    }

    private static String today() {
        return new SimpleDateFormat(DAY_FILE, Locale.ROOT).format(new Date());
    }

    private static String stamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date());
    }

    /** Sets up the log folder (once per process) and starts writing if saving is on. */
    public static void initLog(Context c) {
        final List<String> early;
        final java.io.File files = c.getApplicationContext().getFilesDir();
        synchronized (LOG) {
            if (logDir != null) return;
            logDir = new java.io.File(files, "logs");
            early = new ArrayList<>(LOG);   // logged before this, so not written yet
            toFile = saveLogsWanted(c);
        }
        LOG_IO.execute(() -> {
            // The single rotating log of earlier versions is not carried over.
            //noinspection ResultOfMethodCallIgnored
            new java.io.File(files, "disha.log").delete();
            //noinspection ResultOfMethodCallIgnored
            new java.io.File(files, "disha-prev.log").delete();
            if (!toFile) return;
            String d = today();
            writeLine(d, "==== Disha started " + stamp() + " ====");
            for (String l : early) writeLine(d, l);
        });
        LinkGuard.logLastExit(c);
        BikeTile.watch(c);
    }

    /** Developer options on and, inside them, Save logs to a file on (both are on by default). */
    public static boolean saveLogsWanted(Context c) {
        SharedPreferences p = prefs(c);
        return p.getBoolean("devOptions", true) && p.getBoolean("saveLogs", true);
    }

    /** Starts or stops writing the day files, after a change in Settings. */
    public static void setSaveToFile(final boolean on) {
        synchronized (LOG) {
            if (logDir == null || toFile == on) return;
            toFile = on;
        }
        final String d = today();
        // Queued behind any lines still being written, so those land before the file closes.
        LOG_IO.execute(() -> {
            writeLine(d, "==== Log saving " + (on ? "on " : "off ") + stamp() + " ====");
            if (!on) closeWriter();
        });
    }

    /** Log thread only. Flushed every line, so nothing is lost if the app is killed. */
    private static void writeLine(String day, String line) {
        try {
            if (logOut == null || !day.equals(openDay)) {
                closeWriter();
                if (!logDir.isDirectory() && !logDir.mkdirs()) return;
                logOut = new java.io.BufferedWriter(new java.io.OutputStreamWriter(
                        new java.io.FileOutputStream(new java.io.File(logDir, day + ".txt"), true),
                        java.nio.charset.StandardCharsets.UTF_8));
                openDay = day;
                prune();
            }
            logOut.write(line);
            logOut.write('\n');
            logOut.flush();
        } catch (java.io.IOException e) {
            Log.w("Disha", "log write: " + e);
            closeWriter();
        }
    }

    private static void closeWriter() {
        try { if (logOut != null) logOut.close(); } catch (java.io.IOException ignored) { }
        logOut = null;
        openDay = null;
    }

    /** Log thread only: the day files, oldest day first (by the date in the name). */
    private static List<java.io.File> dayFiles() {
        List<java.io.File> out = new ArrayList<>();
        java.io.File[] all = logDir == null ? null : logDir.listFiles();
        if (all != null) for (java.io.File f : all) if (DAY_NAME.matcher(f.getName()).matches()) out.add(f);
        java.util.Collections.sort(out, (a, b) -> sortKey(a).compareTo(sortKey(b)));
        return out;
    }

    /** "19-11-2026.txt" -> "20261119". */
    private static String sortKey(java.io.File f) {
        java.util.regex.Matcher m = DAY_NAME.matcher(f.getName());
        return m.matches() ? m.group(3) + m.group(2) + m.group(1) : f.getName();
    }

    /** Log thread only: deletes the oldest day files beyond KEEP_DAYS. */
    private static void prune() {
        List<java.io.File> days = dayFiles();
        for (int i = 0; i < days.size() - KEEP_DAYS; i++) {
            if (days.get(i).delete()) Log.i("Disha", "old log deleted: " + days.get(i).getName());
        }
    }

    /** The saved day files, oldest first, once every line logged so far has been written. */
    public static List<java.io.File> logFiles() {
        try {
            return LOG_IO.submit(BikeService::dayFiles).get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            Log.w("Disha", "log files: " + e);
            return new ArrayList<>();
        }
    }

    /** The newest maxLines lines, oldest first (for the styled log on screen). */
    public static List<String> logLines(int maxLines) {
        synchronized (LOG) {
            return new ArrayList<>(LOG.subList(Math.max(0, LOG.size() - maxLines), LOG.size()));
        }
    }

    /** Newest first, at most maxLines lines (for the screen). */
    public static String logText(int maxLines) {
        synchronized (LOG) {
            StringBuilder b = new StringBuilder();
            int stop = Math.max(0, LOG.size() - maxLines);
            for (int i = LOG.size() - 1; i >= stop; i--) b.append(LOG.get(i)).append('\n');
            return b.toString();
        }
    }

    /** This run's lines, oldest first (exported when nothing is saved to files). */
    public static String liveLog() {
        synchronized (LOG) {
            StringBuilder b = new StringBuilder();
            for (String s : LOG) b.append(s).append('\n');
            return b.toString();
        }
    }

    /** Empties the live log on the screen; the saved files are kept (Logs > Clear). */
    public static void clearScreen() {
        synchronized (LOG) {
            LOG.clear();
            lastDay = "";
        }
    }

    /** Empties the log and deletes every saved day file (Developer options > Delete logs). */
    public static void clearLog() {
        synchronized (LOG) {
            LOG.clear();
            lastDay = "";
            if (logDir != null) LOG_IO.execute(() -> {
                closeWriter();
                for (java.io.File f : dayFiles()) //noinspection ResultOfMethodCallIgnored
                    f.delete();
            });
        }
        log("Log deleted");
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("disha", MODE_PRIVATE);
    }

    // ---------- service lifecycle ----------
    @Override public IBinder onBind(Intent i) { return null; }

    // ---------- rides ----------
    /** Ride in progress, for the screen (null when not riding). */
    public static volatile RideTracker.Ride currentRide;
    private RideTracker rides;
    private long rideSavedAt;

    /**
     * Ends the ride in progress now (the End button on the ride card). Call on the main thread.
     * False when there was none or it was too short to keep (under 0.3 km), so it was dropped.
     */
    public boolean endRide() {
        RideTracker.Ride r = rides.current();
        if (r == null) return false;
        boolean keep = r.km() >= RideTracker.MIN_KM;
        log("RIDE ended by hand" + (keep ? "" : " (too short, dropped)"));
        rides.finish();
        return keep;
    }

    private final Runnable rideTick = new Runnable() {
        @Override public void run() {
            rides.tick(System.currentTimeMillis());
            h.postDelayed(this, 10_000);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        initLog(this);
        MapsListener.rebind(this);
        rides = new RideTracker(new RideTracker.Listener() {
            @Override public void finished(RideTracker.Ride r) {
                currentRide = null;
                // Keep the last reading taken during the ride if the bike is no longer sending
                // (e.g. the app restarted after the bike went off)
                if (BikeFrames.avgKmL > 0) r.avgKmL = BikeFrames.avgKmL;
                RideStore.add(BikeService.this, r);
                log("RIDE finished: " + RideTracker.summary(r));
                notifyRide(r);
                com.disha.records.ServiceReminder.checkKm(BikeService.this, r.odoEnd / 10);
            }
            @Override public void changed(RideTracker.Ride r) {
                currentRide = r;
                long now = System.currentTimeMillis();
                if (r == null) { RideStore.saveActive(BikeService.this, null); rideSavedAt = 0; }
                else if (now - rideSavedAt > 30_000) { RideStore.saveActive(BikeService.this, r); rideSavedAt = now; }
            }
        });
        // A ride that was going when the app was closed: carry on, or end it if it is long over.
        RideTracker.Ride saved = RideStore.active(this);
        if (saved != null) {
            rides.resume(saved, saved.end);
            currentRide = saved;
            rides.tick(System.currentTimeMillis());
        }
        h.postDelayed(rideTick, 10_000);
        registerReceiver(btChanged, new android.content.IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED));
    }

    /**
     * Bluetooth turned on (e.g. from the Quick Settings tile's prompt): connect now. The 4 s retry
     * alone is not enough, as some phones freeze our timers while the app is not on screen; this
     * broadcast comes from the system and wakes the app.
     */
    private final android.content.BroadcastReceiver btChanged = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (i.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1) != BluetoothAdapter.STATE_ON) return;
            if (!wantConnected || gatt != null) return;
            log("Bluetooth turned on: connecting");
            h.removeCallbacks(retry);
            failCount = 0;
            connect();
        }
    };

    // ---------- alerts (Settings > Alerts) ----------
    private boolean speedArmed = true, rpmArmed = true;

    /**
     * Speed alert: vibrate once when the bike reaches the set speed; again only after dropping 5
     * km/h below it. Low fuel: one notification when the gauge falls to the set bars; again only
     * after it has been above that (a fill-up), even across app restarts.
     */
    private void checkAlerts() {
        SharedPreferences p = prefs(this);
        long now = System.currentTimeMillis();
        if (p.getBoolean("speedAlert", false) && now - telemetryAt < 3000) {
            int limit = p.getInt("speedLimit", 80), kmh = speedKmh;
            if (kmh < limit - 5) speedArmed = true;
            else if (speedArmed && kmh >= limit) {
                speedArmed = false;
                log("ALERT speed " + kmh + " km/h (limit " + limit + ")");
                vibrate();
            }
        }
        // RPM alert: ECO mode only. Re-arms once the revs fall 500 below the limit.
        if (p.getBoolean("rpmAlert", false) && now - BikeFrames.engineAt < 3000) {
            int limit = p.getInt("rpmLimit", 5000), rpm = BikeFrames.rpm;
            if (rpm < limit - 500) rpmArmed = true;
            else if (rpmArmed && rpm >= limit && BikeFrames.powerMode == 0) {
                rpmArmed = false;
                log("ALERT rpm " + rpm + " in ECO (limit " + limit + ")");
                vibrate();
            }
        }
        int bars = BikeFrames.fuelBars;
        if (p.getBoolean("fuelAlert", true) && bars >= 0) {
            int level = p.getInt("fuelLevel", 1);
            boolean warned = p.getBoolean("fuelWarned", false);
            if (bars > level && warned) p.edit().putBoolean("fuelWarned", false).apply();
            else if (bars <= level && !warned) {
                p.edit().putBoolean("fuelWarned", true).apply();
                log("ALERT low fuel: " + bars + " of 5 bars (warn at " + level + ")");
                notifyLowFuel(bars);
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void vibrate() {
        long[] pattern = {0, 450, 150, 450, 150, 450};
        android.os.Vibrator vib = Build.VERSION.SDK_INT >= 31
                ? getSystemService(android.os.VibratorManager.class).getDefaultVibrator()
                : (android.os.Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (vib == null || !vib.hasVibrator()) return;
        android.os.VibrationEffect fx = android.os.VibrationEffect.createWaveform(pattern, -1);
        if (Build.VERSION.SDK_INT >= 33) {
            // Alarm usage: still vibrates when the phone is on silent.
            vib.vibrate(fx, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_ALARM));
        } else {
            vib.vibrate(fx);
        }
    }

    private void notifyLowFuel(int bars) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("alerts", "Low fuel",
                NotificationManager.IMPORTANCE_HIGH));
        PendingIntent pi = PendingIntent.getActivity(this, 2, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        nm.notify(4242, new Notification.Builder(this, "alerts")
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle("Low fuel")
                .setContentText(bars == 0 ? "The fuel gauge is empty. Fill up soon."
                        : "Fuel is down to " + bars + " of 5 bars. Time to fill up.")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build());
    }

    private void notifyRide(RideTracker.Ride r) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("rides", "Ride summary",
                NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent pi = PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        nm.notify((int) (r.start / 1000), new Notification.Builder(this, "rides")
                .setSmallIcon(android.R.drawable.ic_menu_directions)
                .setContentTitle("Ride finished")
                .setContentText(RideTracker.summary(r))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        goForeground();
        String a = intent == null ? ACTION_CONNECT : intent.getAction();
        if (ACTION_DISCONNECT.equals(a)) {
            prefs(this).edit().putBoolean("autoConnect", false).apply(); // user said stop: no auto-start after restart
            shutDown();
        } else {
            prefs(this).edit().putBoolean("autoConnect", true).apply();
            wantConnected = true;
            // Asked to connect (button, auto-connect): try fast again, not the slow standby wait.
            failCount = 0;
            if (gatt != null && bgConnect && !ready) closeGatt();
            connect();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        foreground = false;
        unregisterReceiver(btChanged);
        h.removeCallbacks(rideTick);
        // Keep the ride in progress: the next start carries on with it, or ends it if it is over.
        RideStore.saveActive(this, rides.current());
        currentRide = null;   // nothing is being recorded while the service is stopped
        wantConnected = false;
        closeGatt();
        instance = null;
        setStatus("Not connected");
        super.onDestroy();
    }

    private void shutDown() {
        foreground = false;
        disconnect();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    /** The notification is up; off before it is removed, so a late status change cannot bring it back. */
    private boolean foreground;
    private String noteText;

    /** What the notification says: the real state of the link. */
    private String notificationText() {
        if (ready) return lastNav != null ? "Sending Google Maps directions to the bike" : "Connected to the bike";
        if (status.equals("Bluetooth is off")) return "Bluetooth is off";
        return status.startsWith("Waiting for the bike") ? "Waiting for the bike" : "Looking for the bike";
    }

    private void refreshNotification() {
        if (!foreground || notificationText().equals(noteText)) return;
        getSystemService(NotificationManager.class).notify(1, notification());
    }

    private void goForeground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("bike", "Bike connection",
                NotificationManager.IMPORTANCE_LOW));
        Notification n = notification();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        } else {
            startForeground(1, n);
        }
        foreground = true;
    }

    private Notification notification() {
        noteText = notificationText();
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "bike")
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle("Disha")
                .setContentText(noteText)
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(disconnectAction())
                .build();
    }

    /** The notification's Disconnect button: the same as Disconnect in the app (stops the service). */
    private Notification.Action disconnectAction() {
        PendingIntent stop = PendingIntent.getService(this, 3,
                new Intent(this, BikeService.class).setAction(ACTION_DISCONNECT),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                "Disconnect", stop).build();
    }

    private void setStatus(String s) {
        boolean repeat = s.equals(status) && s.equals("Bluetooth is off");   // retried every few s: log once
        status = s;
        if (!repeat) log("STATUS " + s);
        refreshNotification();
        if (!repeat) BikeTile.refresh(this);
    }

    // ---------- auto-connect ----------
    private static long lastAutoStart;

    /**
     * Brings back a bike link that died by itself: while a Google Maps trip is running ("maps"),
     * after the phone stopped the app (LinkGuard), or after a phone restart / app update ("restart").
     * Never after the user pressed Disconnect: starting directions does not connect the bike then.
     * Needs a remembered bike.
     */
    public static void autoStart(Context c, String why) {
        SharedPreferences p = prefs(c);
        if (p.getString("mac", "").isEmpty()) return;
        if (!p.getBoolean("autoConnect", false)) return;   // Disconnect was pressed, or never connected
        BikeService s = instance;
        if (s != null && s.wantConnected) return;
        long now = System.currentTimeMillis();
        if (now - lastAutoStart < 10_000) return;
        lastAutoStart = now;
        log("Auto-connect (" + why + ")");
        try {
            c.startForegroundService(new Intent(c, BikeService.class).setAction(ACTION_CONNECT));
        } catch (Exception e) {
            // Android 12+ can refuse to start from the background unless battery optimisation is off.
            log("Auto-connect blocked by Android: " + e);
        }
    }

    // ---------- connection ----------
    // After 3 failed fast attempts (bike off or out of range) switch to Android's "connect when it
    // appears" mode (autoConnect=true): it waits in the background at low power instead of retrying
    // every few seconds, and connects within seconds of the ignition going on.
    private static final int FAST_TRIES = 3;
    private int failCount;
    private boolean bgConnect;

    private void connect() {
        if (gatt != null) return;
        BluetoothAdapter ad = getSystemService(BluetoothManager.class).getAdapter();
        if (ad == null || !ad.isEnabled()) {
            setStatus("Bluetooth is off");
            retryLater();
            return;
        }
        String mac = prefs(this).getString("mac", "");
        if (mac.isEmpty()) {
            wantConnected = false;
            setStatus("No bike chosen. Tap Find bike");
            return;
        }
        BluetoothDevice dev;
        try {
            dev = ad.getRemoteDevice(mac);
        } catch (IllegalArgumentException e) {
            setStatus("Bad bike address: " + mac);
            return;
        }
        bgConnect = failCount >= FAST_TRIES;
        setStatus(bgConnect ? "Waiting for the bike (ignition on?) " + mac : "Connecting to " + mac + " ...");
        gatt = dev.connectGatt(this, bgConnect, cb, BluetoothDevice.TRANSPORT_LE);
    }

    private final Runnable retry = this::connect;

    private void retryLater() {
        if (wantConnected) { h.removeCallbacks(retry); h.postDelayed(retry, 4000); }
    }

    private void disconnect() {
        wantConnected = false;
        h.removeCallbacksAndMessages(null);
        closeGatt();
        setStatus("Disconnected");
    }

    private void closeGatt() {
        ready = false;
        callerSentAt = 0;     // a reconnect mid-call shows the caller again
        lastTextSent = null;
        lastStatusAt = 0;
        lastMusicTitleSent = null;
        lastMusicArtistSent = null;
        lastWaBadgeSent = null;
        musicSentAt = 0;
        lastCallerSent = null;
        lastWelcomeSent = null;
        welcomeSentAt = 0;


        h.removeCallbacks(keepAlive);
        lastFromBike.clear();
        // Inside closeGatt():
opsHigh.clear();
ops.clear();
busy = false;

        writeChar = notifyChar = null;
        if (gatt != null) {
            try {
                gatt.disconnect();
                gatt.close();
            } catch (Exception ignored) { }
            gatt = null;
        }
    }

    public boolean isReady() { return ready; }
        public void sendRaw(byte[] frame) {
        if (frame == null || !ready || gatt == null || writeChar == null) return;
        enqueueWrite(frame, true);
    }


    /** Connected, or trying / waiting to connect (so the screen offers Disconnect). */
    public boolean isActive() { return ready || wantConnected; }

    private final BluetoothGattCallback cb = new BluetoothGattCallback() {
        @Override
        public void onConnectionStateChange(BluetoothGatt g, int st, int newState) {
            h.post(() -> {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    setStatus("Connected, setting up ...");
                    g.requestMtu(137);
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    // A working link that drops almost always means the ignition went off: go straight
                    // to the low-power wait (it reconnects within seconds once the bike is back).
                    boolean wasReady = ready;
                    if (wasReady) failCount = FAST_TRIES; else failCount++;
                    setStatus("Disconnected (code " + st + ")" + (wantConnected ? ", retrying" : ""));
                    closeGatt();
                    // Start that wait now, not after a timer: with the screen off, some phones
                    // freeze the app and its timers. The wait itself runs in Android's Bluetooth
                    // service, which wakes the app when the bike is back.
                    if (wasReady && wantConnected) connect();
                    else retryLater();
                }
            });
        }

        @Override
        public void onMtuChanged(BluetoothGatt g, int mtu, int st) {
            h.post(() -> {
                log("MTU " + mtu + " (status " + st + ")");
                g.discoverServices();
            });
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt g, int st) {
            h.post(() -> setupCharacteristics(g));
        }

        @Override
        public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int st) {
            h.post(() -> {
                if (st != BluetoothGatt.GATT_SUCCESS) log("Write failed, status " + st);
                opDone();
            });
        }

        @Override
        public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int st) {
            h.post(() -> {
                log("Notifications on (status " + st + ")");
                opDone();
            });
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] v) {
            fromBike(v);
        }

        @Override
        @SuppressWarnings("deprecation")
        public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
            if (Build.VERSION.SDK_INT < 33) fromBike(c.getValue());
        }
    };

    // ---------- live data from the bike ----------
    /** Bike speed in km/h, odometer in 0.1 km, and when they arrived (0 = never). */
    public static volatile int speedKmh = 0, odoTenths = 0;
    public static volatile long telemetryAt = 0;

    /**
     * Frame 5A 10 (about 3 a second): byte 2 = speed km/h, bytes 3-5 = odometer in 100 m.
     * Byte 18 = 255 - (sum of bytes 0..17) % 256; frames with a bad checksum are dropped.
     */
    static boolean decodeTelemetry(byte[] v) {
        if (v.length < 20 || (v[0] & 0xFF) != 0x5A || (v[1] & 0xFF) != 0x10) return false;
        int sum = 0;
        for (int i = 0; i < 18; i++) sum += v[i] & 0xFF;
        if ((255 - sum % 256) != (v[18] & 0xFF)) return false;
        speedKmh = v[2] & 0xFF;
        odoTenths = (v[3] & 0xFF) << 16 | (v[4] & 0xFF) << 8 | (v[5] & 0xFF);
        telemetryAt = System.currentTimeMillis();
        return true;
    }

    /** Logs a bike frame only when it differs from the last one of the same type (the bike repeats a lot). */
    private void fromBike(byte[] v) {
        if (v == null) return;
        // Inside fromBike(byte[] v), right after `if (v == null) return;`:
if (v.length >= 2 && (v[0] & 0xFF) == 0x5A && (v[1] & 0xFF) == 0x54) {
    h.post(() -> {
        if (imgWaitingAck && imgChunks != null) {
            imgWaitingAck = false;
            sendNextImageChunk();
        }
    });
}

        if (decodeTelemetry(v)) {
            final int kmh = speedKmh, odo = odoTenths;
            final long t = telemetryAt;
            // Engine values from this same frame; the gear is the latest from 0x11.
            BikeFrames.update(v);
            final int rpm = BikeFrames.rpm, gear = BikeFrames.gear, mode = BikeFrames.powerMode, thr = BikeFrames.throttle;
            final int rpmLimit = prefs(this).getInt("rpmLimit", 5000);
            final int kml = BikeFrames.avgKmL;
            h.post(() -> {
                rides.rpmLimit = rpmLimit;
                rides.sample(kmh, odo, t, rpm, gear, mode, thr);
                if (rides.current() != null && kml > 0) rides.current().avgKmL = kml;
            });
        }
        final String hex = TvsProtocol.hex(v);
        BikeFrames.update(v);
        h.post(this::checkAlerts);
        final String meaning = BikeFrames.describe(v);
        h.post(() -> {
            String type = hex.length() >= 5 ? hex.substring(0, 5) : hex;
            boolean navRestart = type.equals("5A 9D");
            if (navRestart) {
    lastTextSent = null;
    musicDirty = true;
    musicSentAt = 0;
}

            if (!navRestart && hex.equals(lastFromBike.get(type))) return;
            lastFromBike.put(type, hex);
            log("FROM BIKE " + hex + (navRestart ? "   <- bike (re)started navigation mode" : ""));
            if (meaning != null) log(meaning);
        });
    }

    private void setupCharacteristics(BluetoothGatt g) {
        for (BluetoothGattService s : g.getServices()) {
            log("Service " + s.getUuid());
            for (BluetoothGattCharacteristic c : s.getCharacteristics()) {
                log("  char " + c.getUuid() + " props=" + props(c.getProperties()));
            }
        }
        BluetoothGattService s = g.getService(SERVICE);
        if (s == null) {
            // Fallback: first non-standard service that has a writable characteristic.
            for (BluetoothGattService cand : g.getServices()) {
                if (cand.getUuid().toString().endsWith("-0000-1000-8000-00805f9b34fb")
                        && cand.getUuid().toString().startsWith("000018")) continue;
                for (BluetoothGattCharacteristic c : cand.getCharacteristics()) {
                    if ((c.getProperties() & (BluetoothGattCharacteristic.PROPERTY_WRITE
                            | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0) { s = cand; break; }
                }
                if (s != null) break;
            }
        }
        if (s == null) {
            setStatus("TVS service not found on this device");
            return;
        }
        log("Using service " + s.getUuid());
        writeChar = s.getCharacteristic(WRITE_CHAR);
        notifyChar = s.getCharacteristic(NOTIFY_CHAR);
        for (BluetoothGattCharacteristic c : s.getCharacteristics()) {
            int p = c.getProperties();
            boolean canWrite = (p & (BluetoothGattCharacteristic.PROPERTY_WRITE
                    | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0;
            boolean canNotify = (p & (BluetoothGattCharacteristic.PROPERTY_NOTIFY
                    | BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0;
            if (canWrite && writeChar == null) writeChar = c;
            if (canNotify && notifyChar == null) notifyChar = c;
        }
        if (writeChar == null) {
            setStatus("No writable characteristic in TVS service");
            return;
        }
        log("Using write char " + writeChar.getUuid());
        if (notifyChar != null) {
            log("Using notify char " + notifyChar.getUuid());
            final BluetoothGattCharacteristic nc = notifyChar;
            enqueue(() -> {
                g.setCharacteristicNotification(nc, true);
                BluetoothGattDescriptor d = nc.getDescriptor(CCCD);
                if (d == null) { opDone(); return; }
                byte[] val = (nc.getProperties() & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                        ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        : BluetoothGattDescriptor.ENABLE_INDICATION_VALUE;
                writeDescriptor(g, d, val);
            });
        }
       ready = true;
String profileName = prefs(this).getString("profileName", "Mavitha");
h.postDelayed(() -> {
    if (!ready) return;
    showWelcome(profileName, 4000);
    MediaWatcher.refresh();
}, 500);
h.postDelayed(() -> {
    if (!ready) return;
    android.graphics.Bitmap savedBmp = BikePhoto.thumbnail(this, 80);
    if (savedBmp != null) {
        sendWelcomeImage(savedBmp);
    }
}, 2500);

        failCount = 0;




        // Connected mid-trip: start with the turn Maps shows now, not the next change.
        if (lastNav == null && prefs(this).getBoolean("mirrorNav", true)) lastNav = MapsListener.current;
        setStatus("READY - connected to bike");
        h.removeCallbacks(keepAlive);
        h.postDelayed(keepAlive, KEEPALIVE_MS);
    }

    @SuppressWarnings("deprecation")
    private void writeDescriptor(BluetoothGatt g, BluetoothGattDescriptor d, byte[] val) {
        if (Build.VERSION.SDK_INT >= 33) {
            g.writeDescriptor(d, val);
        } else {
            d.setValue(val);
            g.writeDescriptor(d);
        }
    }

    static String props(int p) {
        StringBuilder b = new StringBuilder();
        if ((p & BluetoothGattCharacteristic.PROPERTY_READ) != 0) b.append("READ ");
        if ((p & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) b.append("WRITE ");
        if ((p & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) b.append("WRITE_NO_RESP ");
        if ((p & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) b.append("NOTIFY ");
        if ((p & BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) b.append("INDICATE ");
        return b.toString().trim();
    }

    // ---------- one-at-a-time GATT operation queue ----------
    private void enqueue(Runnable op) {
    enqueue(op, false);
}

private void enqueue(Runnable op, boolean highPriority) {
    if (highPriority) opsHigh.add(op);
    else ops.add(op);
    if (!busy) next();
}

    private void next() {
    Runnable op = opsHigh.poll();
    if (op == null) op = ops.poll();
    if (op == null) { busy = false; return; }
    busy = true;
    h.postDelayed(watchdog, 1500);
    try {
        op.run();
    } catch (Exception e) {
        log("GATT op error: " + e);
        opDone();
    }
}

    private final Runnable watchdog = () -> {
        log("GATT op timed out, continuing");
        opDone();
    };

    private void opDone() {
        h.removeCallbacks(watchdog);
        busy = false;
        next();
    }

    private void enqueueDelay(long ms) {
    enqueue(() -> h.postDelayed(this::opDone, ms), true);
}

    @SuppressWarnings("deprecation")
    private void enqueueWrite(byte[] data, boolean logHex) {
    enqueueWrite(data, logHex, false);
}

@SuppressWarnings("deprecation")
private void enqueueWrite(byte[] data, boolean logHex, boolean highPriority) {
    enqueue(() -> {
        BluetoothGattCharacteristic c = writeChar;
        if (gatt == null || c == null) { opDone(); return; }
        int type = (c.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                ? BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                : BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT;
        if (logHex) log("TO BIKE " + TvsProtocol.hex(data));
        boolean ok;
        if (Build.VERSION.SDK_INT >= 33) {
            ok = gatt.writeCharacteristic(c, data, type) == 0;
        } else {
            c.setWriteType(type);
            c.setValue(data);
            ok = gatt.writeCharacteristic(c);
        }
        if (!ok) { log("Write rejected by Android"); opDone(); }
    }, highPriority);
}

    // ---------- public API ----------
    /** Sends one navigation update and keeps re-sending it every 0.7 s until the next one. */
    public void sendNav(TvsProtocol.Nav nav) {
        h.post(() -> {
            lastNav = nav;
            if (!ready) return;   // sent once the bike connects
            refreshNotification();
            log("SEND " + nav);
            writeNav(nav, true);
        });
    }

    // ---------- incoming calls ----------
    // /** Who is calling while the phone rings (null = no call). Not logged: it is a contact's name. */
    // private String caller;
    // /**
    //  * When the caller frame last went out (0 = not yet). The cluster drops "Calling <name>" after
    //  * about 3 s, and each frame redraws it (a short flicker), so it is resent every CALLER_REPEAT_MS.
    //  */
    // private long callerSentAt;
    // private static final long CALLER_REPEAT_MS = 2500;

    // /** The phone is ringing: show "Calling <who>" on the cluster (repeated while it rings, at once if the name changes). */
    // public void showCaller(String who) {
    //     h.post(() -> {
    //         boolean isNew = caller == null;
    //         if (!who.equals(caller)) callerSentAt = 0;
    //         caller = who;
    //         if (isNew) log("CALL incoming" + (ready ? ", shown on the cluster" : " (bike not ready)"));
    //     });
    // }

    // /** The call was answered, declined or missed. */
    // public void stopCaller() {
    //     h.post(() -> {
    //         if (caller == null) return;
    //         caller = null;
    //         log("CALL ended or answered");
    //     });
    // }

    /** Navigation ended in Google Maps: stop re-sending. */
    public void stopNav() {
        h.post(() -> { lastNav = null; lastSendAt = 0; refreshNotification(); });
    }

    /** Connected to the bike right now. */
    public static boolean linked() {
        BikeService s = instance;
        return s != null && s.ready;
    }

    private static final long STATUS_MS = 2000;
    private long lastStatusAt;

    /** Phone battery as 0..5 bars for the cluster's phone icon. */
    private int phoneBatteryBars() {
        try {
            int pct = getSystemService(android.os.BatteryManager.class)
                    .getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
            return pct < 0 ? 5 : Math.max(0, Math.min(5, Math.round(pct / 20f)));
        } catch (Exception e) {
            return 5;
        }
    }

    private final Runnable keepAlive = new Runnable() {
        @Override public void run() {
            if (!ready) return;
            LinkGuard.connected(BikeService.this);
            long now = System.currentTimeMillis();
            // Only when idle, so a slow link never builds up a queue of stale updates.
            if (lastNav != null && !busy && ops.isEmpty() && now - lastSendAt >= KEEPALIVE_MS) {
                writeNav(lastNav, false);
            }
            // Phone status every 2 s, as TVS Connect does. The bike sends no data (fuel, odometer,
            // ...) until it gets the first one, and it keeps the cluster clock right.
            if (now - lastStatusAt >= STATUS_MS && ops.size() < 4) {
                boolean first = lastStatusAt == 0;
                lastStatusAt = now;
                enqueueWrite(TvsProtocol.phoneStatusFrame(phoneBatteryBars(), java.util.Calendar.getInstance()), first);
            }
            // Incoming call: the caller frame, repeated so the cluster keeps showing it
            // (not logged: it is a contact's name).
                       // Multiplexed Call Alert slot: Call > Welcome > Music / WhatsApp
                        // 1. Native Music track (5B 62 title + 5B 65 artist, XOR 0xED) — repeated every 2.5 s while playing
            // 1. Native Music track (5B 62 title + 5B 65 artist, XOR 0xED)
// Always use highPriority=true and log on track change so media appears in the .txt log.
boolean hasMusic = (musicTitle != null && !musicTitle.isEmpty())
        || (musicArtist != null && !musicArtist.isEmpty());
if (hasMusic && (musicDirty || now - musicSentAt >= MUSIC_REPEAT_MS) && opsHigh.size() < 4) {
    boolean isChange = musicDirty;
    musicDirty = false;
    musicSentAt = now;
    String t = musicTitle == null ? "" : musicTitle;
    String a = musicArtist == null ? "" : musicArtist;
    if (isChange) log("MUSIC send: title=\"" + t + "\" artist=\"" + a + "\"");
    enqueueWrite(TvsProtocol.musicTitleFrame(t), isChange, true);
    enqueueDelay(90);
    enqueueWrite(TvsProtocol.musicArtistFrame(a), isChange, true);
} else if (!hasMusic && musicDirty && opsHigh.size() < 4) {
    musicDirty = false;
    musicSentAt = 0;
    log("MUSIC clear");
    enqueueWrite(TvsProtocol.musicTitleFrame(""), true, true);
    enqueueDelay(90);
    enqueueWrite(TvsProtocol.musicArtistFrame(""), true, true);
}

            // 2. Native WhatsApp badge (5B 9C 08 = ON, 00 = OFF)
            boolean wantWaBadge = whatsappText != null && now < whatsappUntil;
            if ((lastWaBadgeSent == null || wantWaBadge != lastWaBadgeSent) && ops.size() < 4) {
                lastWaBadgeSent = wantWaBadge;
                enqueueWrite(TvsProtocol.whatsappBadgeFrame(wantWaBadge), false);
            }

            
            // 3. Incoming call OR WhatsApp popup on 5B 43 (real call always wins)
String waPopup = (caller == null && whatsappText != null && now < whatsappUntil) ? whatsappText : null;
if (caller != null) {
    if ((!caller.equals(lastCallerSent) || now - callerSentAt >= CALLER_REPEAT_MS) && ops.size() < 4) {
        callerSentAt = now;
        lastCallerSent = caller;
        enqueueWrite(TvsProtocol.callerFrame(caller), false);
    }
} else if (waPopup != null) {
    String key = "WA:" + waPopup;
    if ((!key.equals(lastCallerSent) || now - callerSentAt >= CALLER_REPEAT_MS) && ops.size() < 4) {
        callerSentAt = now;
        lastCallerSent = key;
        enqueueWrite(TvsProtocol.whatsappAlertFrame(waPopup), false);
    }
} else {
    lastCallerSent = null;
}


            // 4. Welcome / WhatsApp text on 5B 52 (does NOT trigger "Calling")
            String activeWelcome = currentWelcomeText(now);
            if (activeWelcome != null && (!activeWelcome.equals(lastWelcomeSent) || now - welcomeSentAt >= WELCOME_REPEAT_MS) && ops.size() < 4) {
                welcomeSentAt = now;
                lastWelcomeSent = activeWelcome;
                enqueueWrite(TvsProtocol.welcomeFrame(activeWelcome), true);
            } else if (activeWelcome == null) {
                lastWelcomeSent = null;
            }



            h.postDelayed(this, 100);
        }
    };

    /** 2 frames, each optionally in plain + protected form. */
    private void writeNav(TvsProtocol.Nav nav, boolean logHex) {
        long now = System.currentTimeMillis();
        // The bike gives up on navigation after ~8 s without data. A long gap here means Android
        // paused the app (battery saver / screen off), which shows as the panel closing on the bike.
        if (lastSendAt > 0 && now - lastSendAt > 6000) {
            log("GAP " + (now - lastSendAt) / 1000 + " s without sending (phone paused the app?)");
        }
        lastSendAt = now;
        // Plain frames only (the protected copy garbles numbers), instruction text only when it
        // changes (keeps the nav bar from blinking).
        final boolean plain = true, prot = false;
        String text = nav.text == null ? "" : nav.text;
        boolean sendText = !text.equals(lastTextSent);
        byte[] control = TvsProtocol.controlFrame(nav), textFrame = TvsProtocol.textFrame(nav);
        if (plain) enqueueWrite(control, logHex);
        if (prot) enqueueWrite(TvsProtocol.protectedCopy(control), logHex);
        if (sendText) {
            enqueueDelay(100); // TVS waits 100 ms before the text frame
            if (plain) enqueueWrite(textFrame, logHex);
            if (prot) enqueueWrite(TvsProtocol.protectedCopy(textFrame), logHex);
            lastTextSent = text;
        }
    }

        // ---------- alert slot multiplexer (Call > Welcome > Music/WhatsApp) ----------
       // ---------- alert slot multiplexer (5B 43: Call > Welcome > WhatsApp) ----------
        // ---------- calls (5B 43), welcome & WhatsApp (5B 52 + 5B 9C), music (5B 62/65) ----------
    private String caller;
    private String lastCallerSent;
    private long callerSentAt;

    private String welcomeText;
    private long welcomeUntil;
    private String whatsappText;
    private long whatsappUntil;
    private String lastWelcomeSent;
    private long welcomeSentAt;
    private Boolean lastWaBadgeSent;

    private String musicTitle;
    private String musicArtist;
    private String lastMusicTitleSent;
    private String lastMusicArtistSent;
    private long musicSentAt;
    private boolean musicDirty;

    private static final long CALLER_REPEAT_MS = 2500;
    private static final long WELCOME_REPEAT_MS = 2500;
    private static final long MUSIC_REPEAT_MS = 2500;
    private static final long WHATSAPP_SHOW_MS = 10_000;

    public void showCaller(String who) {
        h.post(() -> {
            boolean isNew = caller == null;
            if (!who.equals(caller)) callerSentAt = 0;
            caller = who;
            if (isNew) log("CALL incoming" + (ready ? ", shown on the cluster" : " (bike not ready)"));
        });
    }

    public void stopCaller() {
        h.post(() -> {
            if (caller == null) return;
            caller = null;
            callerSentAt = 0;
            log("CALL ended or answered");
        });
    }

    public void showWelcome(String text, long durationMs) {
        h.post(() -> {
            welcomeText = text;
            welcomeUntil = System.currentTimeMillis() + durationMs;
            welcomeSentAt = 0;
        });
    }

    public void setMusic(String title, String artist) {
        h.post(() -> {
            musicTitle = (title == null) ? "" : title.trim();
            musicArtist = (artist == null) ? "" : artist.trim();
            musicDirty = true;
            musicSentAt = 0; // send immediately on track change
        });
    }

    public void setMusicText(String text) {
        if (text == null || text.trim().isEmpty()) {
            setMusic("", "");
            return;
        }
        String[] parts = text.split("\\s+-\\s+", 2);
        setMusic(parts[0], parts.length > 1 ? parts[1] : "");
    }

    public void setWhatsappText(String text) {
    h.post(() -> {
        String clean = (text == null || text.trim().isEmpty()) ? null : text.trim();
        whatsappText = clean;
        whatsappUntil = (clean == null) ? 0 : System.currentTimeMillis() + WHATSAPP_SHOW_MS;
        callerSentAt = 0; // send immediately on the 5B 43 slot (if no real call is active)
        if (clean == null && lastCallerSent != null && lastCallerSent.startsWith("WA:")) {
            lastCallerSent = null;
        }
    });
}


    /** Picks what goes on the 5B 52 welcome/rider-name slot (skipped during an active call). */
        /** Only the rider's profile name goes on 5B 52 (WhatsApp is badge-only via 5B 9C). */
    private String currentWelcomeText(long now) {
        if (caller != null) return null;
        if (welcomeText != null && now < welcomeUntil) return welcomeText;
        welcomeText = null;
        return null;
    }

    /** Optional helper to send the profile name immediately when edited in Settings. */
    public void sendProfileName(String name) {
        String clean = (name == null || name.trim().isEmpty()) ? "Rider" : name.trim();
        prefs(this).edit().putString("profileName", clean).apply();
        showWelcome(clean, 4000);
    }
        /**
     * Uploads an 80x80 RGB565 LE welcome image to the cluster:
     * sends the 5A 53 header (100 chunks, "user"), then 100 x 134-byte 5A 55 chunks.
     */
    // Add these fields near your other alert/upload fields in BikeService:
private List<byte[]> imgChunks;
private int imgIndex = -1;
private boolean imgWaitingAck;
private final Runnable imgRetry = this::sendNextImageChunk;

public void sendWelcomeImage(android.graphics.Bitmap bmp) {
    if (bmp == null) return;
    h.post(() -> {
        if (!ready || gatt == null || writeChar == null) {
            log("IMG upload skipped: bike not connected");
            return;
        }
        List<byte[]> chunks = TvsProtocol.welcomeImageChunks(bmp);
        if (chunks.isEmpty()) return;

        // Cancel any previous upload
        h.removeCallbacks(imgRetry);
        imgChunks = chunks;
        imgIndex = 0;
        imgWaitingAck = true;

        log("IMG upload starting: " + chunks.size() + " chunks (80x80 RGB565 LE)");
        enqueueWrite(TvsProtocol.welcomeImageHeaderFrame(chunks.size()), true);
        // Fallback in case the cluster drops the initial 5A 54 ACK
        h.postDelayed(imgRetry, 1200);
    });
}

private void sendNextImageChunk() {
    h.removeCallbacks(imgRetry);
    if (imgChunks == null || imgIndex < 0) return;
    if (imgIndex >= imgChunks.size()) {
        log("IMG upload finished (" + imgChunks.size() + " chunks)");
        imgChunks = null;
        imgIndex = -1;
        imgWaitingAck = false;
        return;
    }
    byte[] pkt = imgChunks.get(imgIndex);
    boolean logIt = (imgIndex == 0 || imgIndex == imgChunks.size() - 1 || imgIndex % 25 == 0);
    enqueueWrite(pkt, logIt);
    imgIndex++;
    imgWaitingAck = true;
    // Wait up to 800 ms for 5A 54 before pushing the next chunk
    h.postDelayed(imgRetry, 800);
}




}


