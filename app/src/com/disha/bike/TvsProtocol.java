package com.disha.bike;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * TVS SmartXonnect (N360 / Raider) navigation frames. Every frame is 20 bytes and ends with 0xFF.
 */
public final class TvsProtocol {
    // Turn arrow ("pictogram") codes understood by the cluster.
    public static final int P_LEFT = 0, P_SHARP_LEFT = 1, P_SLIGHT_LEFT = 2, P_RIGHT = 3,
            P_SHARP_RIGHT = 4, P_SLIGHT_RIGHT = 5, P_UTURN_LEFT = 6, P_STRAIGHT = 7, P_ARRIVE = 8,
            P_KEEP_LEFT = 15, P_KEEP_RIGHT = 16, P_LEAVE_HWY_LEFT = 34, P_ENTER_HWY_RIGHT = 35,
            P_LEAVE_HWY_RIGHT = 37, P_UTURN_RIGHT = 41,
            P_REROUTING = 72;

    /**
     * Real Welcome / Rider Name frame (5B 52) — does NOT trigger "Calling".
     */
    public static byte[] welcomeFrame(String text) {
        byte[] pkt = new byte[20];
        pkt[0] = 0x5B;
        pkt[1] = 0x52; // 'R'
        byte[] raw = (text != null ? text : "").getBytes(StandardCharsets.UTF_8);
        int len = Math.min(raw.length, 17);
        System.arraycopy(raw, 0, pkt, 2, len);
        pkt[19] = (byte) 0xFF;
        return pkt;
    }

    public static final int P_RB_SHARP_LEFT = 65,   // down-left
            P_RB_LEFT = 66,                          // left (9 o'clock)
            P_RB_SLIGHT_LEFT = 67,                   // up-left
            P_RB_STRAIGHT = 68,                      // straight up (12 o'clock)
            P_RB_SLIGHT_RIGHT = 69,                  // up-right
            P_RB_RIGHT = 70,                         // right (3 o'clock)
            P_RB_SHARP_RIGHT = 71;                   // down-right

    public static boolean isRoundabout(int p) {
        return p >= P_RB_SHARP_LEFT && p <= P_RB_SHARP_RIGHT;
    }

    /** Exit direction drawn by a roundabout code (degrees: 0 = right, 90 = up, 180 = left). */
    public static int roundaboutAngle(int p) {
        return 90 - (p - P_RB_STRAIGHT) * 45;
    }

    /**
     * Code for a roundabout whose exit leaves in direction a (degrees, 0 = right, 90 = up,
     * 180 = left, 270 = back down). Going all the way round (U-turn) there is no "down" picture:
     * show the last exit before the entry, which is down-right for clockwise (left-hand traffic).
     */
    public static int roundaboutCode(double a, boolean leftHandTraffic) {
        while (a < -90) a += 360;
        while (a >= 270) a -= 360;               // -90 .. 270
        if (a > 247.5 || a < -67.5) return leftHandTraffic ? P_RB_SHARP_RIGHT : P_RB_SHARP_LEFT;
        int steps = (int) Math.round((90 - a) / 45.0);   // 0 = up, +1 = up-right, -1 = up-left ...
        return Math.max(P_RB_SHARP_LEFT, Math.min(P_RB_SHARP_RIGHT, P_RB_STRAIGHT + steps));
    }

    private TvsProtocol() {}

    /** One navigation update. */
    public static final class Nav {
        public int distNextM;   // metres to the next turn
        public int minutesLeft; // minutes to destination
        public int distLeftM;   // metres to destination
        public int picto;       // arrow code
        public String text;     // short instruction, max 17 ASCII chars on the cluster

        public Nav(int distNextM, int minutesLeft, int distLeftM, int picto, String text) {
            this.distNextM = distNextM;
            this.minutesLeft = minutesLeft;
            this.distLeftM = distLeftM;
            this.picto = picto;
            this.text = text;
        }

        @Override public String toString() {
            return "\"" + text + "\" picto=" + picto + " next=" + distNextM + "m left=" + distLeftM
                    + "m " + minutesLeft + "min";
        }
    }

    /** Status byte (index 14). */
    static int status(Nav n) {
        if (n.picto == P_ARRIVE) return 8;
        if (n.picto == P_REROUTING) return 0;
        // Roundabouts: status 1 between 65 m and 1 km, otherwise 0.
        if (isRoundabout(n.picto)) return n.distNextM >= 65 && n.distNextM <= 1000 ? 1 : 0;
        int def = n.picto == P_STRAIGHT ? 5 : 0;
        String t = n.text == null ? "" : n.text.toLowerCase();
        if (n.distNextM < 65) {
            if (t.contains("left")) return 3;
            if (t.contains("right")) return 4;
            return def;
        }
        if (n.distNextM <= 1000) return 1;
        return def;
    }

    static byte[] asciiText(String s) {
        if (s == null) s = "";
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) if (c >= 32 && c < 127) b.append(c);
        byte[] raw = b.toString().getBytes(StandardCharsets.US_ASCII);
        if (raw.length > 17) {
            byte[] cut = new byte[17];
            System.arraycopy(raw, 0, cut, 0, 17);
            return cut;
        }
        return raw;
    }

    /** Frame 1: 0x5A 0x4E ... (distances, arrow, status). */
    public static byte[] controlFrame(Nav n) {
        byte[] f = new byte[20];
        int dNext = n.picto == P_ARRIVE || n.picto == P_REROUTING ? 0 : clamp(n.distNextM, 0xFFFF);
        int mins = clamp(n.minutesLeft, 0xFFFF);
        int dLeft = clamp(n.distLeftM, 0xFFFFFF);
        f[0] = 0x5A;
        f[1] = 0x4E;
        f[2] = (byte) (dNext >> 8);
        f[3] = (byte) dNext;
        f[4] = (byte) (mins >> 8);
        f[5] = (byte) mins;
        f[6] = (byte) (dLeft >> 16);
        f[7] = (byte) (dLeft >> 8);
        f[8] = (byte) dLeft;
        f[9] = (byte) n.picto;
        f[10] = (byte) (asciiText(n.text).length > 17 ? 2 : 1);
        f[11] = 1;
        f[12] = 0;
        f[13] = 0;
        f[14] = (byte) status(n);
        // 15..18 stay 0
        f[19] = (byte) 0xFF;
        return f;
    }

    /** Frame 2: 0x5B 0x4F + instruction text. */
    public static byte[] textFrame(Nav n) {
        byte[] f = new byte[20];
        f[0] = 0x5B;
        f[1] = 0x4F;
        byte[] t = asciiText(n.text);
        System.arraycopy(t, 0, f, 2, t.length);
        f[19] = (byte) 0xFF;
        return f;
    }

    /**
     * Incoming call: 0x5B 0x43 + up to 17 ASCII chars + 0xFF. The Raider shows "Calling <text>"
     * for each one (TVS Connect's numbered 3-part form just flashes each part).
     */
    public static byte[] callerFrame(String who) {
        byte[] f = new byte[20];
        f[0] = 0x5B;
        f[1] = 0x43;
        byte[] t = asciiText(clusterText(who));
        System.arraycopy(t, 0, f, 2, t.length);
        f[19] = (byte) 0xFF;
        return f;
    }

    /** Letters, digits and single spaces only (as TVS Connect sends); accents are dropped. */
    static String clusterText(String s) {
        if (s == null) return "";
        String plain = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder();
        for (char c : plain.toCharArray()) {
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) b.append(c);
            else if (Character.getType(c) == Character.NON_SPACING_MARK) continue;
            else if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' ');
        }
        String out = b.toString().trim();
        return out.length() > 17 ? out.substring(0, 17).trim() : out;
    }

    /** Second copy TVS sends: checksum in byte[len-2], then XOR bytes 2..len-2 with 0xEA. */
    public static byte[] protectedCopy(byte[] plain) {
        int len = plain.length;
        byte[] out = plain.clone();
        int sum = 0;
        for (int i = 0; i < len - 2; i++) sum += plain[i] & 0xFF;
        out[len - 2] = (byte) (255 - (sum % 256));
        out[len - 1] = (byte) 0xFF;
        for (int i = 2; i <= len - 2; i++) out[i] = (byte) (out[i] ^ 0xEA);
        return out;
    }

    /** All writes for one update, in TVS order: control (plain, protected), text (plain, protected). */
    public static List<byte[]> frames(Nav n, boolean plain, boolean prot) {
        List<byte[]> list = new ArrayList<>();
        for (byte[] f : new byte[][]{controlFrame(n), textFrame(n)}) {
            if (plain) list.add(f);
            if (prot) list.add(protectedCopy(f));
        }
        return list;
    }

    /**
     * Phone status 0x5B 0x4A, sent every 2 s like TVS Connect: byte 2 = signal and battery bars as
     * two hex digits, 5 = 2, 6-9 = clock (12-hour, midnight is 12, then 0 AM / 1 PM), 12-14 = date
     * (day, month, year % 100). No checksum.
     */
    public static byte[] phoneStatusFrame(int batteryBars, java.util.Calendar cal) {
        byte[] f = new byte[20];
        f[0] = 0x5B;
        f[1] = 0x4A;
        f[2] = (byte) (0x50 | clamp(batteryBars, 5));   // signal 5 bars (not read), battery
        f[5] = 2;
        int hour = cal.get(java.util.Calendar.HOUR);
        f[6] = (byte) (hour == 0 ? 12 : hour);
        f[7] = (byte) cal.get(java.util.Calendar.MINUTE);
        f[8] = (byte) cal.get(java.util.Calendar.SECOND);
        f[9] = (byte) (cal.get(java.util.Calendar.AM_PM) == java.util.Calendar.AM ? 0 : 1);
        f[12] = (byte) cal.get(java.util.Calendar.DAY_OF_MONTH);
        f[13] = (byte) (cal.get(java.util.Calendar.MONTH) + 1);
        f[14] = (byte) (cal.get(java.util.Calendar.YEAR) % 100);
        f[19] = (byte) 0xFF;
        return f;
    }

    static int clamp(int v, int max) {
        return Math.max(0, Math.min(v, max));
    }

    public static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02X ", x & 0xFF));
        return s.toString().trim();
    }

    // 1. Music Title (cmd = 0x62) & Artist (cmd = 0x65), 17-byte payload XOR 0xED
    public static byte[] musicFrame(byte cmd, String text) {
        byte[] pkt = new byte[20];
        pkt[0] = 0x5B;
        pkt[1] = cmd; // 0x62 = Title, 0x65 = Artist
        byte[] raw = (text != null ? text : "").getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < 17; i++) {
            byte b = (i < raw.length) ? raw[i] : 0x00;
            pkt[2 + i] = (byte) (b ^ 0xED);
        }
        pkt[19] = (byte) 0xFF;
        return pkt;
    }

    public static byte[] musicTitleFrame(String title) {
        return musicFrame((byte) 0x62, title);
    }

    public static byte[] musicArtistFrame(String artist) {
        return musicFrame((byte) 0x65, artist);
    }

    // 2. WhatsApp icon badge on/off (0x08 = ON, 0x00 = OFF)
    public static byte[] whatsappBadgeFrame(boolean show) {
        byte[] pkt = new byte[20];
        pkt[0] = 0x5B;
        pkt[1] = (byte) 0x9C;
        pkt[2] = show ? (byte) 0x08 : (byte) 0x00;
        pkt[19] = (byte) 0xFF;
        return pkt;
    }

    /**
     * WhatsApp message popup via incoming call frame (0x5B 0x43):
     * sends "WA: <sender>" trimmed to 17 ASCII chars (max 13 chars for sender name).
     */
    public static byte[] whatsappAlertFrame(String sender) {
        String clean = clusterText(sender);
        if (clean.isEmpty()) clean = "Msg";

        byte[] f = new byte[20];
        f[0] = 0x5B;
        f[1] = 0x43;
        byte[] t = asciiText("WA: " + clean);
        System.arraycopy(t, 0, f, 2, t.length);
        f[19] = (byte) 0xFF;
        return f;
    }

    /** Location / city string (5B 5C), 20 bytes, ends with 0xFF. */
    public static byte[] locationFrame(String city) {
        byte[] pkt = new byte[20];
        pkt[0] = 0x5B;
        pkt[1] = 0x5C;
        byte[] raw = (city != null ? city : "").getBytes(StandardCharsets.UTF_8);
        System.arraycopy(raw, 0, pkt, 2, Math.min(raw.length, 17));
        pkt[19] = (byte) 0xFF;
        return pkt;
    }

    /** Start welcome image upload (5A 53): 100 chunks (80x80 RGB565 LE). */
    public static byte[] welcomeImageHeaderFrame(int chunkCount) {
        byte[] pkt = new byte[22];
        pkt[0] = 0x5A;
        pkt[1] = 0x53;
        pkt[2] = 0x04;
        pkt[3] = (byte) ((chunkCount >> 8) & 0xFF);
        pkt[4] = (byte) (chunkCount & 0xFF);
        pkt[5] = 0x00;
        pkt[6] = 0x01;
        pkt[7] = 0x01;
        pkt[8] = 0x05;
        byte[] tag = "user".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(tag, 0, pkt, 9, tag.length);
        pkt[21] = (byte) 0xFF;
        return pkt;
    }

    /** One 134-byte image data chunk (5A 55): 1-based index + 128 B RGB565 LE + 00 FF. */
    public static List<byte[]> welcomeImageChunks(android.graphics.Bitmap src) {
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createScaledBitmap(src, 80, 80, true);
        int[] px = new int[80 * 80];
        bmp.getPixels(px, 0, 80, 0, 0, 80, 80);

        byte[] rgb565 = new byte[80 * 80 * 2];
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int r = (c >> 16) & 0xFF;
            int g = (c >> 8) & 0xFF;
            int b = c & 0xFF;
            int v = ((r & 0xF8) << 8) | ((g & 0xFC) << 3) | (b >> 3);
            rgb565[i * 2]     = (byte) (v & 0xFF);        // LE low byte
            rgb565[i * 2 + 1] = (byte) ((v >> 8) & 0xFF); // LE high byte
        }

        List<byte[]> frames = new ArrayList<>();
        int totalChunks = rgb565.length / 128; // 100
        for (int idx = 0; idx < totalChunks; idx++) {
            byte[] pkt = new byte[134];
            pkt[0] = 0x5A;
            pkt[1] = 0x55;
            int seq = idx + 1; // 1-based (0x0001..0x0064)
            pkt[2] = (byte) ((seq >> 8) & 0xFF);
            pkt[3] = (byte) (seq & 0xFF);
            System.arraycopy(rgb565, idx * 128, pkt, 4, 128);
            pkt[132] = 0x00;
            pkt[133] = (byte) 0xFF;
            frames.add(pkt);
        }
        return frames;
    }
}
