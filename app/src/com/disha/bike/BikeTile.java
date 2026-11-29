package com.disha.bike;

import com.disha.MainActivity;

import android.Manifest;
import android.app.PendingIntent;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * The Disha switch in the Quick Settings panel. On while the bike link is running (connected or
 * waiting for the bike); tapping it does what Connect / Disconnect do in the app. With Bluetooth
 * off it is off and says so, and tapping it asks to turn Bluetooth on.
 */
public class BikeTile extends TileService {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** The tile while the panel is open, so a status change can redraw it straight away. */
    private static volatile BikeTile showing;

    /** Called when the link's status changes. */
    static void refresh() {
        MAIN.post(() -> { BikeTile t = showing; if (t != null) t.update(); });
    }

    /** Bluetooth switched on or off (e.g. from the same panel) while the panel is open. */
    private final BroadcastReceiver btChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { update(); }
    };
    private boolean btWatching;

    @Override public void onStartListening() {
        showing = this;
        if (!btWatching) {
            registerReceiver(btChanged, new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED));
            btWatching = true;
        }
        update();
    }

    @Override public void onStopListening() {
        if (showing == this) showing = null;
        if (btWatching) { unregisterReceiver(btChanged); btWatching = false; }
    }

    private boolean bluetoothOn() {
        BluetoothManager m = getSystemService(BluetoothManager.class);
        BluetoothAdapter a = m == null ? null : m.getAdapter();
        return a != null && a.isEnabled();
    }

    @Override
    public void onClick() {
        if (BikeService.instance != null && bluetoothOn()) {
            BikeService.log("Quick Settings tile: disconnect");
            startService(new Intent(this, BikeService.class).setAction(BikeService.ACTION_DISCONNECT));
            draw(false, "Off");   // the service stops a moment later
            return;
        }
        // No bike chosen yet, or no Bluetooth permission: the app has to do that first.
        boolean allowed = Build.VERSION.SDK_INT < 31
                || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
        if (BikeService.prefs(this).getString("mac", "").isEmpty() || !allowed) { openApp(); return; }
        boolean btOn = bluetoothOn();
        BikeService.log("Quick Settings tile: connect" + (btOn ? "" : " (Bluetooth off: asking to turn it on)"));
        // With Bluetooth off the link still starts: it waits and connects once Bluetooth is on.
        if (BikeService.instance == null) {
            try {
                startForegroundService(new Intent(this, BikeService.class).setAction(BikeService.ACTION_CONNECT));
            } catch (Exception e) {
                BikeService.log("Quick Settings tile: Android refused to start the link: " + e);
                openApp();
                return;
            }
        }
        if (btOn) draw(true, "Connecting");
        else open(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE));
    }

    private void update() {
        BikeService s = BikeService.instance;
        if (!bluetoothOn()) draw(false, "Bluetooth off");
        else if (s == null) draw(false, "Off");
        else draw(true, s.isReady() ? "Connected" : "Waiting for bike");
    }

    private void draw(boolean on, String sub) {
        Tile t = getQsTile();
        if (t == null) return;
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel("Disha");
        if (Build.VERSION.SDK_INT >= 29) t.setSubtitle(sub);
        t.updateTile();
    }

    private void openApp() {
        open(new Intent(this, MainActivity.class));
    }

    /** Starts an activity and closes the panel so it can be seen. */
    @SuppressWarnings("deprecation")
    private void open(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 5, i, PendingIntent.FLAG_IMMUTABLE));
        } else {
            startActivityAndCollapse(i);
        }
    }
}
