package com.disha.bike;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;

public class WhatsappWatcher {
    private static String lastKey = "";

    public static boolean posted(StatusBarNotification sbn) {
        if (sbn == null) return false;
        String pkg = sbn.getPackageName();
        if (!"com.whatsapp".equals(pkg) && !"com.whatsapp.w4b".equals(pkg)) return false;

        Notification n = sbn.getNotification();
        if (n == null || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return true;

        Bundle extras = n.extras;
        if (extras == null) return true;

        BikeService bike = BikeService.instance;
        if (bike == null || !BikeService.prefs(bike).getBoolean("whatsappAlert", true)) {
            return true;
        }

        String sender = extras.getString(Notification.EXTRA_TITLE, "").trim();
        CharSequence textCs = extras.getCharSequence(Notification.EXTRA_TEXT);
        String msg = textCs != null ? textCs.toString().trim() : "";

        if (sender.isEmpty()) return true;
        String dedupKey = sender + "|" + msg + "|" + sbn.getPostTime();
        if (dedupKey.equals(lastKey)) return true;
        lastKey = dedupKey;

        // Pass only the sender; BikeService / TvsProtocol.whatsappAlertFrame formats it as "WA: <sender>"
        bike.setWhatsappText(sender);
        return true;
    }

    public static void onPosted(StatusBarNotification sbn) {
        posted(sbn);
    }

    public static void onRemoved(StatusBarNotification sbn) {
        if (sbn == null) return;
        String pkg = sbn.getPackageName();
        if (!"com.whatsapp".equals(pkg) && !"com.whatsapp.w4b".equals(pkg)) return;
        lastKey = "";

        BikeService bike = BikeService.instance;
        if (bike != null) {
            bike.setWhatsappText(null);
        }
    }
}
