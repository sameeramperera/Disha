package com.disha.bike;

import android.app.Notification;
import android.content.Context;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Counts unread text messages and WhatsApp messages from their notifications, so the cluster can
 * light its envelope and WhatsApp icons while some are waiting. Only the count is used: no sender
 * or message text is read, stored or logged.
 */
public final class MessageWatcher {
    private MessageWatcher() {}

    private static final int NONE = 0, SMS = 1, WHATSAPP = 2, MISSED = 3;

    /** Notification key per unread message notification (WhatsApp: its chat, to count chats). */
    private static final Set<String> sms = new HashSet<>(), missed = new HashSet<>();
    private static final Map<String, String> whatsapp = new HashMap<>();

    /** Settings > Messages on the cluster (on by default). */
    static boolean on(Context c) {
        return BikeService.prefs(c).getBoolean("msgAlert", true);
    }

    public static void posted(Context c, StatusBarNotification sbn) {
        int kind = kindOf(c, sbn);
        if (kind == NONE) return;
        if (kind == SMS) sms.add(sbn.getKey());
        else if (kind == MISSED) missed.add(sbn.getKey());
        else {
            CharSequence t = sbn.getNotification().extras.getCharSequence(Notification.EXTRA_TITLE);
            whatsapp.put(sbn.getKey(), t == null ? "" : t.toString());
        }
        push(c);
    }

    public static void removed(Context c, StatusBarNotification sbn) {
        boolean had = sms.remove(sbn.getKey());
        had |= missed.remove(sbn.getKey());
        had |= whatsapp.remove(sbn.getKey()) != null;
        if (had) push(c);
    }

    private static void push(Context c) {
        Set<String> chats = new HashSet<>(whatsapp.values());
        BikeService.showMessages(on(c) ? sms.size() : 0, on(c) ? whatsapp.size() : 0, on(c) ? chats.size() : 0, on(c) ? missed.size() : 0);
    }

    /** Settings switch turned off: clear the icons. */
    public static void refresh(Context c) {
        push(c);
    }

    private static int kindOf(Context c, StatusBarNotification sbn) {
        Notification n = sbn.getNotification();
        if (n == null) return NONE;
        if ((n.flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_GROUP_SUMMARY)) != 0) return NONE;
        if (Notification.CATEGORY_MISSED_CALL.equals(n.category)) return MISSED;
        String pkg = sbn.getPackageName();
        if ("com.whatsapp".equals(pkg) || "com.whatsapp.w4b".equals(pkg)) return WHATSAPP;
        String def = android.provider.Telephony.Sms.getDefaultSmsPackage(c);
        if (def != null && def.equals(pkg)) return SMS;
        return NONE;
    }
}
