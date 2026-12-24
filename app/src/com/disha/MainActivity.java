package com.disha;

import com.disha.backup.AutoBackup;
import com.disha.backup.Backup;
import com.disha.backup.CsvExport;
import com.disha.bike.BikeFrames;
import com.disha.bike.BikePhoto;
import com.disha.bike.BikeService;
import com.disha.bike.TvsProtocol;
import com.disha.logs.LogFileProvider;
import com.disha.logs.LogRedactor;
import com.disha.records.Records;
import com.disha.records.ServiceReminder;
import com.disha.rides.RideStore;
import com.disha.rides.RideTracker;
import com.disha.rides.SpeedTrace;
import com.disha.ui.ArrowView;
import com.disha.ui.LineIcon;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.LeadingMarginSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    // ---------- palette: stone and cobalt, dark (night) or light (day) ----------
    private int BG, BAR, BAR_LINE, HERO, HERO_LINE, TILE, TILE_LINE, PILL, PILL_LINE, SELECTED, LOG_BG,
            ACCENT, ON_ACCENT, TEXT, TEXT2, SUB, MUTED, FAINT, EMPTY, OK, WARN, WARN_BG, ON_WARN, BAD,
            RED_TEXT, RED_BG, RED_LINE, PURPLE, BLUE, SCALE_HI, ARROW_DIM, ON_ACCENT_DIM, RIPPLE,
            TOGGLE_OFF, KNOB_OFF;
    /**
     * Cobalt is the one accent: as a fill (with ON_ACCENT on it) for the turn, the main button and the
     * selected tab, as LINK where it is text, and as GAUGE for gauges and charts. Kept as three names so
     * a palette whose accent can't be text (a yellow, say) can split them.
     */
    private int LINK, GAUGE;
    /** Kept for the scan pop-up's rows. */
    private int SURFACE, SURFACE2, LINE, ACCENT_DARK;
    private boolean darkNow;

    private void applyPalette(boolean dark) {
        darkNow = dark;
        if (dark) {
            BG = 0xFF131416; BAR = 0xF21D1F23; BAR_LINE = 0xFF2B2E33; HERO = 0xFF1D1F23; HERO_LINE = 0xFF2B2E33;
            TILE = 0xFF181A1D; TILE_LINE = 0xFF26292E; PILL = 0xFF26292E; PILL_LINE = 0xFF34383E;
            SELECTED = 0xFF26292E; LOG_BG = 0xFF0C0D0F; ACCENT = 0xFF7C9CFF; ON_ACCENT = 0xFF0B1330;
            TEXT = 0xFFF1F2F4; TEXT2 = 0xFFD6D9DE; SUB = 0xFFAEB3BB; MUTED = 0xFF9AA0A9; FAINT = 0xFF6E747D;
            EMPTY = 0xFF2B2E33; OK = 0xFF6BCB8B; WARN = 0xFFF2B44B; WARN_BG = 0xFF3A2E1A; ON_WARN = 0xFF2A1E00;
            BAD = 0xFFFF7A6E; RED_TEXT = 0xFFFF9E95; RED_BG = 0xFF261817; RED_LINE = 0xFF402825;
            PURPLE = 0xFFB59CFF; BLUE = 0xFF5ECFC0; SCALE_HI = 0xFFF2B44B; ARROW_DIM = 0x33FFFFFF;
            ON_ACCENT_DIM = 0x550B1330; RIPPLE = 0x33FFFFFF; TOGGLE_OFF = 0xFF26292E; KNOB_OFF = 0xFF9AA0A9;
            LINK = 0xFF7C9CFF; GAUGE = 0xFF7C9CFF;
        } else {
            BG = 0xFFF2F1EE; BAR = 0xF5FFFFFF; BAR_LINE = 0xFFDDDAD4; HERO = 0xFFFFFFFF; HERO_LINE = 0xFFDDDAD4;
            TILE = 0xFFFFFFFF; TILE_LINE = 0xFFE6E3DE; PILL = 0xFFE8E6E1; PILL_LINE = 0xFFD0CCC5;
            SELECTED = 0xFFE8E6E1; LOG_BG = 0xFFFFFFFF; ACCENT = 0xFF2F55D4; ON_ACCENT = 0xFFFFFFFF;
            TEXT = 0xFF17181B; TEXT2 = 0xFF2A2C30; SUB = 0xFF555A62; MUTED = 0xFF5A5F67; FAINT = 0xFF7C8088;
            EMPTY = 0xFFE2DFD9; OK = 0xFF1E7F4A; WARN = 0xFF975800; WARN_BG = 0xFFF8ECD6; ON_WARN = 0xFFFFFFFF;
            BAD = 0xFFC2362C; RED_TEXT = 0xFFB3261E; RED_BG = 0xFFFBEDEB; RED_LINE = 0xFFF0CBC6;
            PURPLE = 0xFF6B4FC8; BLUE = 0xFF0E7C72; SCALE_HI = 0xFF975800; ARROW_DIM = 0x22000000;
            ON_ACCENT_DIM = 0x66FFFFFF; RIPPLE = 0x22000000; TOGGLE_OFF = 0xFFE8E6E1; KNOB_OFF = 0xFF5A5F67;
            LINK = 0xFF2F55D4; GAUGE = 0xFF2F55D4;
        }
        SURFACE = TILE; SURFACE2 = PILL; LINE = HERO_LINE; ACCENT_DARK = SELECTED;
    }

    // ---------- theme: Settings > Appearance ----------
    static final String[] THEMES = {"dark", "light", "system", "auto"};

    /** Dark or light right now, from the setting: always, the phone's dark mode, or the clock. */
    private boolean wantDark() {
        String t = BikeService.prefs(this).getString("theme", "dark");
        if ("light".equals(t)) return false;
        if ("system".equals(t)) {
            return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                    == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        }
        if ("auto".equals(t)) {
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            return hour < AUTO_LIGHT_FROM || hour >= AUTO_DARK_FROM;
        }
        return true;
    }

    /** Auto: light 6 AM to 6 PM. Near the equator (Sri Lanka, south India) sunrise and sunset stay close to these all year. */
    static final int AUTO_LIGHT_FROM = 6, AUTO_DARK_FROM = 18;

    private final Handler h = new Handler(Looper.getMainLooper());

    // ---------- fonts (assets/fonts, OFL): Space Grotesk for numbers and titles, Inter for text ----------
    private final Map<String, Typeface> fonts = new HashMap<>();

    private Typeface font(String file, int weight) {
        String key = file + weight;
        Typeface t = fonts.get(key);
        if (t == null) {
            try {
                t = new Typeface.Builder(getAssets(), "fonts/" + file)
                        .setFontVariationSettings("'wght' " + weight).build();
            } catch (Exception e) {
                t = null;
            }
            if (t == null) t = Typeface.create(Typeface.SANS_SERIF, weight, false);
            fonts.put(key, t);
        }
        return t;
    }

    private Typeface display(int w) { return font("SpaceGrotesk.ttf", w); }
    private Typeface body(int w) { return font("Inter.ttf", w); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        BikeService.initLog(this);
        applyPalette(wantDark());
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setBackgroundColor(BG);
        if (!darkNow) getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        SharedPreferences p = BikeService.prefs(this);

        // The pages fill the screen and the bar floats over their bottom edge.
        FrameLayout outer = new FrameLayout(this);
        outer.setBackgroundColor(BG);

        FrameLayout content = new FrameLayout(this);
        outer.addView(content, new FrameLayout.LayoutParams(-1, -1));

        buildHome(tabPage(content, true));
        // Same order as the TAB_ numbers: the bar's tabs first, then the pages opened from them.
        buildRides(tabPage(content, true));
        buildAnalytics(tabPage(content, true));
        buildRecords(tabPage(content, true));
        buildSettings(tabPage(content, true), p);
        buildRidePage(tabPage(content, true));   // opened from a ride in Rides
        buildLog(tabPage(content, false));       // opened from Settings > Developer options

        buildNavBar(outer);
        setContentView(outer);
        if (b != null) {
            rideFrom = b.getLong("rideFrom");
            rideTo = b.getLong("rideTo");
            ridePage = b.getInt("ridePage");
        }
        showTab(b != null ? b.getInt("tab", TAB_HOME) : TAB_HOME);
        handleOpen(getIntent());
        askPermissions();
    }

    /** The service reminder opens Records > Service history. */
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handleOpen(i);
    }

    private void handleOpen(Intent i) {
        if (i == null || !ServiceReminder.OPEN_SERVICE.equals(i.getStringExtra(ServiceReminder.EXTRA_OPEN))) return;
        i.removeExtra(ServiceReminder.EXTRA_OPEN);
        setRecKind(REC_SERVICE);
        showTab(TAB_RECORDS);
    }

    @Override protected void onResume() {
        super.onResume();
        h.post(refresh);
        h.post(rideUiTick);
        h.post(speedTick);
        if (BikeService.instance == null) RideStore.finishStale(this);
        MapsListener.rebind(this);
        refreshRides();
        if (tab == TAB_ANALYTICS) refreshAnalytics();
        ServiceReminder.check(this);
        checkBackup();
        // First run (no bike remembered): open the device list by itself, once per app start.
        if (!autoScanned && BikeService.prefs(this).getString("mac", "").isEmpty()
                && (Build.VERSION.SDK_INT < 31
                    || checkSelfPermission("android.permission.BLUETOOTH_SCAN") == PackageManager.PERMISSION_GRANTED)) {
            autoScanned = true;
            h.postDelayed(this::findBike, 600);
        }
        if (hasNotificationAccess()) {
            android.service.notification.NotificationListenerService.requestRebind(
                    new android.content.ComponentName(this, MapsListener.class));
        } else {
            toast("Enable Notification Access for Disha to sync music");
            // Optional: call requestNotificationAccess() here, or wire it to a button in Settings
        }
    }

    @Override protected void onPause() { super.onPause(); h.removeCallbacks(refresh); h.removeCallbacks(rideUiTick); h.removeCallbacks(speedTick); }

    private boolean autoScanned;

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);   // keep the tab when the theme switches
        out.putLong("rideFrom", rideFrom);
        out.putLong("rideTo", rideTo);
        out.putInt("ridePage", ridePage);
    }

    static final String REPO_URL = "https://github.com/sameeramperera/Disha";
    static final String BIKE_MODEL = "TVS Raider 125";

    // =====================================================================================
    // Tabs and the bottom bar
    // =====================================================================================

    static final int TAB_HOME = 0, TAB_RIDES = 1, TAB_ANALYTICS = 2, TAB_RECORDS = 3, TAB_SETTINGS = 4,
            TAB_RIDE = 5, TAB_LOG = 6;   // not in the bar
    private final List<View> pages = new ArrayList<>();
    private final List<NavItem> navItems = new ArrayList<>();
    private int tab = TAB_HOME;

    /** One tab's page: a scrolling column, or (for the log) a plain column that fills the screen. */
    private LinearLayout tabPage(FrameLayout content, boolean scroll) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(20), dp(16), dp(NAV_SPACE));
        View page = col;
        if (scroll) {
            ScrollView sv = new ScrollView(this);
            sv.setFillViewport(true);
            sv.setVerticalScrollBarEnabled(false);
            sv.addView(col);
            page = sv;
        }
        page.setVisibility(View.GONE);
        content.addView(page, new FrameLayout.LayoutParams(-1, -1));
        pages.add(page);
        return col;
    }

    private void showTab(int t) {
        tab = t;
        for (int i = 0; i < pages.size(); i++) pages.get(i).setVisibility(i == t ? View.VISIBLE : View.GONE);
        int lit = t == TAB_RIDE ? TAB_RIDES : t == TAB_LOG ? TAB_SETTINGS : t;   // the bar tab it was opened from
        for (int i = 0; i < navItems.size(); i++) navItems.get(i).set(i == lit);
        if (t == TAB_LOG) updateLog(true);
        if (t == TAB_RIDES) refreshRides();
        if (t == TAB_ANALYTICS) refreshAnalytics();
        if (t == TAB_RECORDS) refreshRecords();
        if (t == TAB_SETTINGS) updateSettings();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (tab == TAB_RIDE) showTab(TAB_RIDES);
        else if (tab == TAB_LOG) showTab(TAB_SETTINGS);
        else if (tab != TAB_HOME) showTab(TAB_HOME);
        else super.onBackPressed();
    }

    /** Room left under each page's last card, so the floating bar never covers it (bar 64 + gaps). */
    static final int NAV_SPACE = 104;

    /** The bottom bar: a floating pill. The open tab is a cobalt pill with its name, the others just icons. */
    private void buildNavBar(FrameLayout outer) {
        LinearLayout bar = hbox();
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(round(BAR, 32, BAR_LINE));
        bar.setElevation(dp(6));
        bar.setPadding(dp(8), 0, dp(8), 0);
        String[] names = {"Home", "Rides", "Analytics", "Records", "Settings"};
        int[] icons = {LineIcon.HOME, LineIcon.BIKE, LineIcon.CHART, LineIcon.RECORDS, LineIcon.SETTINGS};
        for (int i = 0; i < names.length; i++) {
            final int t = i;
            NavItem item = new NavItem(bar, names[i], icons[i]);
            item.root.setOnClickListener(v -> showTab(t));
            navItems.add(item);
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, dp(64), Gravity.BOTTOM);
        lp.setMargins(dp(16), 0, dp(16), dp(16));
        outer.addView(bar, lp);
    }

    /** A bar entry. Selected: icon and name in a cobalt pill, sized to fit. Otherwise: the icon alone. */
    private final class NavItem {
        final FrameLayout root;
        final LinearLayout pill;
        final LineIcon icon;
        final TextView name;

        NavItem(LinearLayout bar, String text, int kind) {
            root = new FrameLayout(MainActivity.this);
            root.setClickable(true);
            root.setContentDescription(text);
            pill = hbox();
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(dp(14), 0, dp(16), 0);
            icon = new LineIcon(MainActivity.this, kind, SUB);
            pill.addView(icon, new LinearLayout.LayoutParams(dp(22), dp(22)));
            name = text(text, 14, ON_ACCENT, body(600));
            name.setPadding(dp(8), 0, 0, 0);
            name.setSingleLine(true);
            pill.addView(name);
            root.addView(pill, new FrameLayout.LayoutParams(-2, dp(48), Gravity.CENTER));
            bar.addView(root, new LinearLayout.LayoutParams(0, -1, 1));
        }

        void set(boolean on) {
            pill.setBackground(on ? ripple(round(ACCENT, 24, 0)) : null);
            pill.setPadding(on ? dp(14) : dp(13), 0, on ? dp(16) : dp(13), 0);
            icon.setColor(on ? ON_ACCENT : SUB);
            name.setVisibility(on ? View.VISIBLE : View.GONE);
            root.setLayoutParams(on ? new LinearLayout.LayoutParams(-2, -1) : new LinearLayout.LayoutParams(0, -1, 1));
            root.setSelected(on);
        }
    }

    // =====================================================================================
    // Home
    // =====================================================================================

    private TextView statusTitle, statusSub, pillText, distView, instrView, roadView,
            timeLeftView, distLeftView, etaView, homeFuelText, homeMileage, homeBattery,
            setupNote;
    private View pillDot, setupCard;
    private FrameLayout powerBtn;
    private LineIcon powerIcon;
    private FrameLayout arrowTile;
    private ArrowView arrow;
    private final View[] homeFuelSegs = new View[5];
    // ---------- home media card ----------
    private LinearLayout mediaCard;
    private android.widget.ImageView mediaArtImg;
    private LineIcon mediaArtIcon;
    private TextView mediaTitleView, mediaArtistView, mediaAppView;

    private boolean blink;

    private void buildHome(LinearLayout root) {
        // Disha + connection pill + power button
        LinearLayout top = hbox();
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text("Disha", 22, TEXT, display(700));
        top.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout pill = hbox();
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(12), dp(9), dp(14), dp(9));
        pill.setBackground(round(TILE, 99, 0));
        pillDot = new View(this);
        pill.addView(pillDot, new LinearLayout.LayoutParams(dp(8), dp(8)));
        pillText = text("", 13, SUB, body(500));
        pillText.setPadding(dp(8), 0, 0, 0);
        pill.addView(pillText);
        top.addView(pill);
        // Connect / disconnect (and turn Bluetooth on first when it is off)
        powerBtn = new FrameLayout(this);
        powerBtn.setClickable(true);
        powerIcon = new LineIcon(this, LineIcon.POWER, TEXT);
        powerBtn.addView(powerIcon, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        powerBtn.setOnClickListener(v -> {
            BikeService s = BikeService.instance;
            if (!bluetoothOn()) requestBluetooth(this::connect);
            else if (s != null && s.isActive()) disconnect();
            else connect();
        });
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(dp(44), dp(44));
        pl.setMargins(dp(8), 0, 0, 0);
        top.addView(powerBtn, pl);
        root.addView(top);

        statusSub = text("", 14, SUB, body(400));
        statusSub.setPadding(0, dp(18), 0, dp(2));
        root.addView(statusSub);
        statusTitle = text("", 26, TEXT, display(700));
        root.addView(statusTitle);

        // Shown only while something in Settings > Setup still needs fixing.
        setupCard = hbox();
        ((LinearLayout) setupCard).setGravity(Gravity.CENTER_VERTICAL);
        setupCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        setupCard.setBackground(ripple(round(WARN_BG, 18, 0)));
        setupCard.setClickable(true);
        setupCard.setOnClickListener(v -> showTab(TAB_SETTINGS));
        TextView bang = text("!", 14, ON_WARN, body(700));
        bang.setGravity(Gravity.CENTER);
        bang.setBackground(round(WARN, 99, 0));
        ((LinearLayout) setupCard).addView(bang, new LinearLayout.LayoutParams(dp(26), dp(26)));
        LinearLayout st = new LinearLayout(this);
        st.setOrientation(LinearLayout.VERTICAL);
        st.setPadding(dp(12), 0, dp(8), 0);
        st.addView(text("Finish setup", 14, TEXT, body(600)));
        setupNote = text("", 12, MUTED, body(400));
        st.addView(setupNote);
        ((LinearLayout) setupCard).addView(st, new LinearLayout.LayoutParams(0, -2, 1));
        ((LinearLayout) setupCard).addView(new LineIcon(this, LineIcon.CHEVRON, WARN), new LinearLayout.LayoutParams(dp(18), dp(18)));
        root.addView(setupCard, marginTop(-1, -2, 16));

        // The main card: the next turn, then gear, speed and ride mode. Tap it to open Google Maps.
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(16));
        card.setBackground(ripple(round(HERO, 28, HERO_LINE)));
        card.setClickable(true);
        card.setContentDescription("Open Google Maps");
        card.setOnClickListener(v -> openMaps());
        LinearLayout row = hbox();
        row.setGravity(Gravity.CENTER_VERTICAL);
        arrowTile = new FrameLayout(this);
        arrow = new ArrowView(this);
        int pad = dp(14);
        arrowTile.setPadding(pad, pad, pad, pad);
        arrowTile.addView(arrow, new FrameLayout.LayoutParams(-1, -1));
        row.addView(arrowTile, new LinearLayout.LayoutParams(dp(88), dp(88)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(18), 0, 0, 0);
        distView = text("", 56, TEXT, display(600));
        distView.setIncludeFontPadding(false);
        distView.setLetterSpacing(-0.02f);
        col.addView(distView);
        instrView = text("", 18, TEXT, body(600));
        instrView.setPadding(0, dp(6), 0, 0);
        col.addView(instrView);
        roadView = text("", 15, SUB, body(400));
        roadView.setMaxLines(3);
        roadView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(roadView);
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(row);

        LinearLayout dash = hbox();
        dash.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout gearCol = new LinearLayout(this);
        gearCol.setOrientation(LinearLayout.VERTICAL);
        gearCol.addView(caps("GEAR"));
        gearText = text("--", 40, TEXT, display(600));
        gearText.setIncludeFontPadding(false);
        gearText.setGravity(Gravity.CENTER_VERTICAL);
        gearCol.addView(gearText, marginTop(-1, dp(48), 6));
        gearNote = text("", 12, SUB, body(400));
        gearCol.addView(gearNote, marginTop(-2, -2, 4));
        dash.addView(gearCol, new LinearLayout.LayoutParams(0, -2, 1));
        dash.addView(buildSpeed(), new LinearLayout.LayoutParams(dp(180), dp(180)));
        LinearLayout modeCol = new LinearLayout(this);
        modeCol.setOrientation(LinearLayout.VERTICAL);
        modeCol.setGravity(Gravity.END);
        modeCol.addView(caps("MODE"));
        modeText = text("--", 24, TEXT, display(700));
        modeText.setIncludeFontPadding(false);
        modeText.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        modeCol.addView(modeText, marginTop(-1, dp(48), 6));
        modeNote = text("", 12, SUB, body(400));
        modeNote.setGravity(Gravity.END);
        modeCol.addView(modeNote, marginTop(-2, -2, 4));
        dash.addView(modeCol, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(dash, marginTop(-1, -2, 12));
        root.addView(card, marginTop(-1, -2, 16));

        // Time left, distance and arrival in one strip
        LinearLayout trip = hbox();
        trip.setPadding(dp(16), dp(14), dp(8), dp(14));
        trip.setBackground(round(TILE, 20, 0));
        timeLeftView = stat(trip, "TIME LEFT", 19);
        distLeftView = stat(trip, "DISTANCE", 19);
        etaView = stat(trip, "ARRIVE", 19);
        root.addView(trip, marginTop(-1, -2, 12));
        buildMediaCard(root);

        // Bike at a glance
        LinearLayout tiles = hbox();
        LinearLayout fuel = tile(tiles, "FUEL", 0);
        LinearLayout segs = hbox();
        for (int i = 0; i < 5; i++) {
            homeFuelSegs[i] = new View(this);
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, dp(8), 1);
            if (i < 4) sl.setMargins(0, 0, dp(3), 0);
            segs.addView(homeFuelSegs[i], sl);
        }
        fuel.addView(segs, marginTop(-1, -2, 10));
        homeFuelText = text("--", 15, TEXT, display(600));
        homeFuelText.setPadding(0, dp(10), 0, 0);
        fuel.addView(homeFuelText);
        homeMileage = tileValue(tile(tiles, "MILEAGE", dp(8)), "km/L avg");
        homeBattery = tileValue(tile(tiles, "BATTERY", dp(8)), "volts");
        for (int i = 0; i < tiles.getChildCount(); i++) tiles.getChildAt(i).setClickable(false);
        root.addView(tiles, marginTop(-1, -2, 12));

        buildRpm(root);

        LinearLayout ot = hbox();
        odoText = bigTile(ot, "ODO", "km", 0);
        tripBText = bigTile(ot, "TRIP B", "km", dp(8));
        root.addView(ot, marginTop(-1, -2, 12));
        updateBikeTiles();
    }
    private void buildMediaCard(LinearLayout root) {
    mediaCard = hbox();
    mediaCard.setGravity(Gravity.CENTER_VERTICAL);
    mediaCard.setPadding(dp(14), dp(12), dp(16), dp(12));
    mediaCard.setBackground(round(HERO, 20, HERO_LINE));

    FrameLayout artBox = new FrameLayout(this);
    artBox.setBackground(round(PILL, 14, 0));
    mediaArtIcon = new LineIcon(this, LineIcon.OVERVIEW, MUTED);
    artBox.addView(mediaArtIcon, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
    mediaArtImg = new android.widget.ImageView(this);
    mediaArtImg.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
    mediaArtImg.setOutlineProvider(new android.view.ViewOutlineProvider() {
        @Override public void getOutline(View v, android.graphics.Outline o) {
            o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(14));
        }
    });
    mediaArtImg.setClipToOutline(true);
    artBox.addView(mediaArtImg, new FrameLayout.LayoutParams(-1, -1));
    mediaCard.addView(artBox, new LinearLayout.LayoutParams(dp(56), dp(56)));

    LinearLayout texts = new LinearLayout(this);
    texts.setOrientation(LinearLayout.VERTICAL);
    texts.setPadding(dp(14), 0, 0, 0);
    mediaAppView = caps("NOW PLAYING");
    texts.addView(mediaAppView);
    mediaTitleView = text("", 15, TEXT, body(600));
    mediaTitleView.setSingleLine(true);
    mediaTitleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
    mediaTitleView.setPadding(0, dp(2), 0, 0);
    texts.addView(mediaTitleView);
    mediaArtistView = text("", 13, SUB, body(400));
    mediaArtistView.setSingleLine(true);
    mediaArtistView.setEllipsize(android.text.TextUtils.TruncateAt.END);
    texts.addView(mediaArtistView);
    mediaCard.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));

    mediaCard.setVisibility(View.GONE);
    root.addView(mediaCard, marginTop(-1, -2, 12));
}

private void updateMediaCard() {
    if (mediaCard == null) return;
    String title = com.disha.bike.MediaWatcher.currentTitle;
    String artist = com.disha.bike.MediaWatcher.currentArtist;
    String pkg = com.disha.bike.MediaWatcher.currentPackage;
    android.graphics.Bitmap art = com.disha.bike.MediaWatcher.currentArtwork;
    boolean playing = com.disha.bike.MediaWatcher.isPlaying;

    if (title == null || title.isEmpty()) {
        mediaCard.setVisibility(View.GONE);
        return;
    }

    mediaCard.setVisibility(View.VISIBLE);
    mediaAppView.setText((playing ? "Playing" : "Paused") + " · " + friendlyAppName(pkg));
    mediaTitleView.setText(title);
    mediaArtistView.setText(artist == null || artist.isEmpty() ? "Unknown artist" : artist);
    if (art != null) {
        mediaArtImg.setImageBitmap(art);
        mediaArtImg.setVisibility(View.VISIBLE);
        mediaArtIcon.setVisibility(View.GONE);
    } else {
        mediaArtImg.setImageDrawable(null);
        mediaArtImg.setVisibility(View.GONE);
        mediaArtIcon.setVisibility(View.VISIBLE);
    }
}

private static String friendlyAppName(String pkg) {
    if (pkg == null) return "Media";
    if (pkg.contains("youtube.music")) return "YT Music";
    if (pkg.contains("youtube")) return "YouTube";
    if (pkg.contains("spotify")) return "Spotify";
    if (pkg.contains("brave")) return "Brave";
    if (pkg.contains("chrome")) return "Chrome";
    return "Media";
}


    private TextView gearText, gearNote, modeText, modeNote, odoText, tripBText;

    // ---------- live speed ----------
    private static final int SPEED_SCALE = 120;
    private TextView speedView, speedMax;
    private SpeedArc speedArc;
    private int maxTodaySaved;     // fastest in today's finished rides (from refreshRides)

    /** The speedometer: an arc filling from 0 to 120 km/h around the number, with a tick at today's top speed. */
    private View buildSpeed() {
        FrameLayout f = new FrameLayout(this);
        speedArc = new SpeedArc();
        f.addView(speedArc, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        speedView = text("--", 60, TEXT, display(600));
        speedView.setIncludeFontPadding(false);
        speedView.setLetterSpacing(-0.03f);
        // Full width, not wrapped to the text: a box still sized for one digit showed 39 as "3".
        speedView.setGravity(Gravity.CENTER);
        speedView.setMaxLines(1);
        c.addView(speedView, new LinearLayout.LayoutParams(-1, -2));
        c.addView(text("km/h", 13, SUB, body(400)), marginTop(-2, -2, 2));
        speedMax = text("", 12, SUB, body(400));
        speedMax.setGravity(Gravity.CENTER);
        speedMax.setMaxLines(1);
        c.addView(speedMax, marginTop(-1, -2, 4));
        f.addView(c, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        updateSpeed();
        return f;
    }

    /** A 270° arc: track, the speed so far, the amber zone past the alert, and today's top speed as a tick. */
    private final class SpeedArc extends View {
        int kmh = -1, max, warnAt = 100;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF r = new android.graphics.RectF();

        SpeedArc() {
            super(MainActivity.this);
            p.setStyle(Paint.Style.STROKE);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void set(int kmh, int max, int warnAt) {
            if (kmh == this.kmh && max == this.max && warnAt == this.warnAt) return;
            this.kmh = kmh; this.max = max; this.warnAt = warnAt;
            invalidate();
        }

        private float sweep(int v) { return 270f * Math.max(0, Math.min(SPEED_SCALE, v)) / SPEED_SCALE; }

        @Override protected void onDraw(Canvas c) {
            float w = dp(12), s = Math.min(getWidth(), getHeight()) - w - dp(8);
            float x = (getWidth() - s) / 2, y = (getHeight() - s) / 2;
            r.set(x, y, x + s, y + s);
            p.setStrokeWidth(w);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(EMPTY);
            c.drawArc(r, 135, 270, false, p);
            if (warnAt < SPEED_SCALE) {   // amber track past the alert speed
                p.setStrokeCap(Paint.Cap.BUTT);
                p.setColor(WARN_BG);
                c.drawArc(r, 135 + sweep(warnAt), 270 - sweep(warnAt), false, p);
                p.setStrokeCap(Paint.Cap.ROUND);
                c.drawArc(r, 404.9f, 0.1f, false, p);   // the track's rounded end, amber too
            }
            if (kmh > 0) {
                p.setColor(kmh >= warnAt ? WARN : GAUGE);
                c.drawArc(r, 135, Math.max(1, sweep(kmh)), false, p);
            }
            if (max > 0) {   // today's top speed: a short line across the arc
                double a = Math.toRadians(135 + sweep(max));
                float cx = r.centerX(), cy = r.centerY(), rad = s / 2;
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(dp(3));
                p.setColor(TEXT);
                c.drawLine(cx + (float) Math.cos(a) * (rad - w * 0.9f), cy + (float) Math.sin(a) * (rad - w * 0.9f),
                        cx + (float) Math.cos(a) * (rad + w * 0.9f), cy + (float) Math.sin(a) * (rad + w * 0.9f), p);
            }
        }
    }

    /** Refreshed about 3 times a second on Home, as fast as the bike sends its speed. */
    private void updateSpeed() {
        if (speedView == null) return;
        boolean live = BikeService.instance != null && BikeService.instance.isReady()
                && System.currentTimeMillis() - BikeService.telemetryAt < 3000;
        int kmh = live ? BikeService.speedKmh : -1;
        SharedPreferences p = BikeService.prefs(this);
        // Amber zone: from the speed alert when it is on, else 100+ km/h.
        int warnAt = p.getBoolean("speedAlert", false) ? p.getInt("speedLimit", 80) : 100;
        RideTracker.Ride r = BikeService.currentRide;
        int max = Math.max(maxTodaySaved, r != null ? r.maxKmh : 0);
        speedArc.set(kmh, max, warnAt);
        if (kmh < 0) {
            speedView.setText("--");
            speedView.setTextColor(MUTED);
        } else {
            speedView.setText(String.valueOf(kmh));
            speedView.setTextColor(kmh >= warnAt ? WARN : TEXT);
        }
        speedView.setContentDescription(kmh < 0 ? "Speed: no data" : "Speed " + kmh + " kilometres an hour");
        speedMax.setText(max <= 0 ? "" : "max " + max);
    }

    // ---------- engine RPM (0x10 bytes 16-17) ----------
    private static final int RPM_SCALE = 10000, RPM_SEGS = 20, RPM_HIGH = 8000;
    private TextView rpmView;
    private final View[] rpmSegs = new View[RPM_SEGS];

    /** One strip: the revs as a number and as 20 segments, amber past the alert level. */
    private void buildRpm(LinearLayout root) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
        c.setBackground(round(TILE, 18, 0));
        LinearLayout head = hbox();
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(caps("ENGINE RPM"), new LinearLayout.LayoutParams(0, -2, 1));
        rpmView = text("--", 17, TEXT, display(600));
        head.addView(rpmView);
        c.addView(head);
        LinearLayout bar = hbox();
        for (int i = 0; i < RPM_SEGS; i++) {
            rpmSegs[i] = new View(this);
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, -1, 1);
            if (i < RPM_SEGS - 1) sl.setMargins(0, 0, dp(3), 0);
            bar.addView(rpmSegs[i], sl);
        }
        c.addView(bar, marginTop(-1, dp(14), 12));
        root.addView(c, marginTop(-1, -2, 12));
        updateRpm();
    }

    /** With the speed, about 3 times a second on Home. */
    private void updateRpm() {
        if (rpmView == null) return;
        int rpm = engineLive() ? BikeFrames.rpm : -1;
        SharedPreferences p = BikeService.prefs(this);
        int warnAt = p.getBoolean("rpmAlert", false) && BikeFrames.powerMode == 0 ? p.getInt("rpmLimit", 5000) : RPM_HIGH;
        int lit = rpm <= 0 ? 0 : Math.min(RPM_SEGS, Math.round(rpm * (float) RPM_SEGS / RPM_SCALE));
        for (int i = 0; i < RPM_SEGS; i++) {
            boolean high = (i + 1) * RPM_SCALE / (float) RPM_SEGS > warnAt;
            rpmSegs[i].setBackground(round(i < lit ? (high ? WARN : GAUGE) : (high ? WARN_BG : EMPTY), 3, 0));
        }
        if (rpm < 0) { rpmView.setText("--"); rpmView.setTextColor(MUTED); return; }
        String n = String.format(Locale.ROOT, "%,d", rpm);
        SpannableString sp = new SpannableString(n + " rpm");
        sp.setSpan(new AbsoluteSizeSpan(13, true), n.length(), sp.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sp.setSpan(new ForegroundColorSpan(MUTED), n.length(), sp.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        rpmView.setText(sp);
        rpmView.setTextColor(rpm >= warnAt ? WARN : TEXT);
    }

    /** RPM, gear and mode are fresh (the bike sends 0x10 about 3 times a second while on). */
    private static boolean engineLive() {
        return BikeService.instance != null && BikeService.instance.isReady()
                && System.currentTimeMillis() - BikeFrames.engineAt < 3000;
    }

    private final Runnable speedTick = new Runnable() {
        @Override public void run() {
            if (tab == TAB_HOME) updateSpeed();
            if (tab == TAB_HOME) updateRpm();
            h.postDelayed(this, 300);
        }
    };

    /** A rounded tile in a row of equal tiles, with its small caps label. */
    private LinearLayout tile(LinearLayout row, String label, int leftGap) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(14), dp(14), dp(14), dp(14));
        t.setBackground(ripple(round(TILE, 18, 0)));
        t.setClickable(true);
        t.addView(caps(label));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
        lp.setMargins(leftGap, 0, 0, 0);
        row.addView(t, lp);
        return t;
    }

    private TextView tileValue(LinearLayout t, String unit) {
        TextView v = text("--", 22, TEXT, display(600));
        v.setIncludeFontPadding(false);
        v.setPadding(0, dp(12), 0, 0);
        t.addView(v);
        TextView u = text(unit, 12, MUTED, body(400));
        u.setPadding(0, dp(8), 0, 0);
        t.addView(u);
        return v;
    }

    private TextView stat(LinearLayout row, String title, int sp) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.addView(caps(title));
        TextView v = text("--", sp, TEXT, display(600));
        v.setPadding(0, dp(4), 0, 0);
        c.addView(v);
        row.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        return v;
    }

    private void updateStatus() {
        String st = BikeService.status;
        BikeService s = BikeService.instance;
        boolean ready = s != null && s.isReady();
        boolean standby = !ready && s != null && st.startsWith("Waiting for the bike");
        boolean connecting = !ready && !standby && s != null && (st.startsWith("Connect") || st.contains("retrying"));
        boolean navigating = MapsListener.current != null;
        boolean mirror = MapsListener.mirrorOn(this);
        String mac = BikeService.prefs(this).getString("mac", "");
        boolean btOff = !bluetoothOn();
        int dot;
        String pill, title, sub;
        if (btOff) {
            dot = BAD; pill = "Bluetooth off"; title = "Turn Bluetooth on";
            sub = "Disha needs Bluetooth to reach the bike";
        } else if (ready) {
            dot = OK; pill = "Raider connected";
            title = navigating ? "On the way" : "Ready to ride";
            sub = navigating ? (mirror ? "Sending to the cluster" : "Mirror navigation is off")
                    : "Start directions in Google Maps";
        } else if (standby) {
            dot = MUTED; pill = "Standby"; title = "Bike is off";
            sub = "Connects by itself when you switch the ignition on";
        } else if (connecting) {
            dot = WARN; pill = "Connecting"; title = "Looking for your bike";
            sub = "Ignition on, and TVS Connect closed?";
        } else {
            dot = MUTED; pill = "Offline"; title = "Not connected";
            sub = mac.isEmpty() ? "No bike chosen yet: tap the power button" : "Tap the power button to reach your bike";
        }
        blink = !blink;
        pillDot.setBackground(round(dot, 99, 0));
        pillDot.setAlpha(connecting && blink ? 0.3f : 1f);
        pillText.setText(pill);
        statusTitle.setText(title);
        statusSub.setText(sub);
        boolean linked = ready || connecting || standby;   // the service is holding or seeking the link
        powerBtn.setContentDescription(btOff ? "Turn on Bluetooth" : standby ? "Stop waiting" : linked ? "Disconnect" : "Connect");
        // Filled while the app holds (or is seeking) the link, outlined when it is off.
        powerBtn.setBackground(ripple(linked ? round(ACCENT, 99, 0) : round(PILL, 99, PILL_LINE)));
        powerIcon.setColor(linked ? ON_ACCENT : TEXT);
    }

    private void updateHero() {
        // Turns show only while the bike is connected.
        TvsProtocol.Nav n = BikeService.linked() ? MapsListener.current : null;
        if (n == null) {
            boolean trip = MapsListener.current != null;
            arrowTile.setBackground(round(PILL, 22, 0));
            arrow.setColors(MUTED, ARROW_DIM);
            arrow.setPicto(-1);
            distView.setVisibility(View.GONE);   // no distance: the message alone, centred by the arrow tile
            instrView.setText(trip ? "Bike not connected" : "No navigation");
            roadView.setText(trip ? "Turns show here once your bike is connected."
                    : "Start directions in Google Maps. Turns show here and on your bike.");
            timeLeftView.setText("--");
            distLeftView.setText("--");
            etaView.setText("--");
            return;
        }
        boolean close = n.distNextM <= 100 && n.picto != TvsProtocol.P_ARRIVE && n.picto != TvsProtocol.P_STRAIGHT;
        arrowTile.setBackground(round(close ? WARN : ACCENT, 22, 0));
        arrow.setColors(ON_ACCENT, ON_ACCENT_DIM);
        arrow.setPicto(n.picto);
        distView.setVisibility(View.VISIBLE);
        distView.setText(distance(n.distNextM, n.picto));
        distView.setTextColor(TEXT);
        instrView.setText(n.text);
        roadView.setText(MapsListener.road);
        timeLeftView.setText(minutes(n.minutesLeft));
        distLeftView.setText(km(n.distLeftM));
        etaView.setText(MapsListener.eta.isEmpty() ? "--" : MapsListener.eta);
    }

    private void updateHomeTiles() {
        int bars = BikeFrames.fuelBars;
        paintFuel(homeFuelSegs, bars);
        homeFuelText.setText(bars < 0 ? "--" : bars + " / 5");
        homeMileage.setText(BikeFrames.avgKmL > 0 ? String.valueOf(BikeFrames.avgKmL) : "--");
        homeBattery.setText(BikeFrames.batteryTenths > 0 ? BikeFrames.tenthsText(BikeFrames.batteryTenths) : "--");
    }

    private void paintFuel(View[] segs, int bars) {
        for (int i = 0; i < segs.length; i++)
            segs[i].setBackground(round(i < bars ? (bars <= 1 ? WARN : GAUGE) : EMPTY, segs == homeFuelSegs ? 3 : 6, 0));
    }

    /** "150 m" / "1.8 km" with the unit smaller and grey. */
    private CharSequence distance(int m, int picto) {
        if (picto == TvsProtocol.P_ARRIVE) return "Here";
        if (picto == TvsProtocol.P_REROUTING) return "...";
        String num, unit;
        if (m >= 1000) { num = String.format(Locale.ROOT, m >= 10000 ? "%.0f" : "%.1f", m / 1000.0); unit = " km"; }
        else { num = String.valueOf(m); unit = " m"; }
        SpannableString s = new SpannableString(num + unit);
        s.setSpan(new AbsoluteSizeSpan(22, true), num.length(), s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new ForegroundColorSpan(MUTED), num.length(), s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    private static String minutes(int min) {
        if (min <= 0) return "--";
        return min >= 60 ? (min / 60) + " h " + (min % 60) + " min" : min + " min";
    }

    private static String km(int m) {
        if (m <= 0) return "--";
        return m >= 10000 ? (m / 1000) + " km" : String.format(Locale.ROOT, "%.1f km", m / 1000.0);
    }

    // =====================================================================================
    // Rides
    // =====================================================================================

    private static final int RIDES_PER_PAGE = 10;
    private TextView ridesTotal, liveRideTitle, liveRideSum;
    private LinearLayout rideFilter, rideFilterInfo, ridePager;
    private TextView rideFromText, rideToText, rideFilterSum, ridePrev, rideNext, ridePageText;
    private long rideFrom, rideTo;     // the date filter: midnight of the first and last day shown, 0 = open
    private int ridePage;              // from 0, the newest rides
    private LinearLayout liveRideRow;
    private LinearLayout ridesBody;
    private boolean wasRiding;

    /** Rides tab: the total, the ride being recorded, the date filter, then the saved rides a page at a time, newest first. */
    private void buildRides(LinearLayout root) {
        root.addView(nameTitle("Rides"));
        ridesTotal = text("", 12, MUTED, body(400));
        root.addView(ridesTotal, marginTop(-1, -2, 6));
        // The ride being recorded, on top of the list (finished rides only appear once saved).
        liveRideRow = hbox();
        liveRideRow.setGravity(Gravity.CENTER_VERTICAL);
        liveRideRow.setPadding(dp(14), dp(12), dp(14), dp(12));
        liveRideRow.setBackground(ripple(round(TILE, 18, LINK)));
        liveRideRow.setClickable(true);
        liveRideRow.setOnClickListener(v -> { RideTracker.Ride r = BikeService.currentRide; if (r != null) openRide(r); });
        liveRideRow.addView(iconTile(LineIcon.BIKE, 40, 12, ACCENT, ON_ACCENT));
        LinearLayout liveTexts = new LinearLayout(this);
        liveTexts.setOrientation(LinearLayout.VERTICAL);
        liveTexts.setPadding(dp(12), 0, 0, 0);
        liveRideTitle = text("", 14, LINK, body(600));
        liveTexts.addView(liveRideTitle);
        liveRideSum = text("", 12, MUTED, body(400));
        liveRideSum.setPadding(0, dp(2), 0, 0);
        liveTexts.addView(liveRideSum);
        liveRideRow.addView(liveTexts, new LinearLayout.LayoutParams(0, -2, 1));
        TextView end = chip("End");
        end.setContentDescription("End this ride now");
        end.setOnClickListener(v -> confirmEndRide());
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(dp(64), dp(36));
        el.setMargins(dp(10), 0, dp(8), 0);
        liveRideRow.addView(end, el);
        liveRideRow.addView(new LineIcon(this, LineIcon.CHEVRON, FAINT), new LinearLayout.LayoutParams(dp(18), dp(18)));
        liveRideRow.setVisibility(View.GONE);
        root.addView(liveRideRow, marginTop(-1, -2, 14));

        // Date filter: from and to, either can be left open.
        rideFilter = hbox();
        LinearLayout from = fieldBox(), to = fieldBox();
        rideFromText = picker(from, LineIcon.CALENDAR, () -> pickDay(rideFrom, d -> {
            setRideFilter(d, rideTo > 0 && rideTo < d ? d : rideTo);
        }));
        rideToText = picker(to, LineIcon.CALENDAR, () -> pickDay(rideTo, d -> {
            setRideFilter(rideFrom > d ? d : rideFrom, d);
        }));
        rideFromText.setTextSize(14);
        rideToText.setTextSize(14);
        rideFilter.addView(from, new LinearLayout.LayoutParams(0, dp(48), 1));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, dp(48), 1);
        tl.setMargins(dp(10), 0, 0, 0);
        rideFilter.addView(to, tl);
        root.addView(rideFilter, marginTop(-1, -2, 14));
        rideFilterInfo = hbox();
        rideFilterInfo.setGravity(Gravity.CENTER_VERTICAL);
        rideFilterSum = text("", 13, TEXT2, body(500));
        rideFilterInfo.addView(rideFilterSum, new LinearLayout.LayoutParams(0, -2, 1));
        TextView clear = text("Clear filter", 13, LINK, body(600));
        clear.setPadding(dp(10), dp(8), 0, dp(8));
        clear.setClickable(true);
        clear.setOnClickListener(v -> setRideFilter(0, 0));
        rideFilterInfo.addView(clear);
        root.addView(rideFilterInfo, marginTop(-1, -2, 4));

        ridesBody = new LinearLayout(this);
        ridesBody.setOrientation(LinearLayout.VERTICAL);
        root.addView(ridesBody, marginTop(-1, -2, 4));

        ridePager = hbox();
        ridePager.setGravity(Gravity.CENTER_VERTICAL);
        ridePrev = chip("Previous");
        ridePrev.setOnClickListener(v -> turnRidePage(-1));
        ridePager.addView(ridePrev, new LinearLayout.LayoutParams(dp(96), dp(44)));
        ridePageText = text("", 13, MUTED, body(500));
        ridePageText.setGravity(Gravity.CENTER);
        ridePager.addView(ridePageText, new LinearLayout.LayoutParams(0, -2, 1));
        rideNext = chip("Next");
        rideNext.setOnClickListener(v -> turnRidePage(1));
        ridePager.addView(rideNext, new LinearLayout.LayoutParams(dp(96), dp(44)));
        root.addView(ridePager, marginTop(-1, -2, 16));
    }

    private void setRideFilter(long from, long to) {
        rideFrom = from;
        rideTo = to;
        ridePage = 0;
        refreshRides();
    }

    private void turnRidePage(int by) {
        ridePage += by;
        refreshRides();
        View page = pages.get(TAB_RIDES);
        if (page instanceof ScrollView) page.scrollTo(0, 0);
    }

    private TextView bigTile(LinearLayout row, String label, String unit, int leftGap) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(16), dp(16), dp(16), dp(16));
        t.setBackground(round(TILE, 18, 0));
        t.addView(caps(label));
        TextView v = text("--", 24, TEXT, display(600));
        v.setIncludeFontPadding(false);
        v.setPadding(0, dp(12), 0, 0);
        t.addView(v);
        TextView u = text(unit, 12, MUTED, body(400));
        u.setPadding(0, dp(8), 0, 0);
        t.addView(u);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(leftGap, 0, 0, 0);
        row.addView(t, lp);
        return v;
    }

    /** Home's gear, mode, odometer and trip B tiles. */
    private void updateBikeTiles() {
        if (gearText == null) return;
        odoText.setText(BikeService.odoTenths > 0 ? String.format(Locale.ROOT, "%,.1f", BikeService.odoTenths / 10.0) : "--");
        tripBText.setText(BikeFrames.tripBTenths >= 0 ? BikeFrames.tenthsText(BikeFrames.tripBTenths) : "--");
        boolean eng = engineLive();
        int g = eng ? BikeFrames.gear : -1;
        gearText.setText(g < 0 ? "--" : g == 0 ? "N" : String.valueOf(g));
        gearText.setTextColor(g == 0 ? OK : g > 0 ? TEXT : MUTED);
        gearNote.setText(g < 0 ? "No data" : g == 0 ? "Neutral" : "of 5");
        int mode = eng ? BikeFrames.powerMode : -1;
        modeText.setText(mode < 0 ? "--" : mode == 1 ? "POWER" : "ECO");
        modeText.setTextColor(mode == 1 ? WARN : mode == 0 ? OK : MUTED);
        modeNote.setText(mode < 0 ? "No data" : mode == 1 ? "More pull" : "Saves fuel");
    }

    /** The End button on the ride card: save the ride now instead of waiting for the bike to go quiet. */
    private void confirmEndRide() {
        new Sheet("End this ride?", "It is saved now, ending at the last moment the bike was moving. "
                + "If you ride on, a new ride starts.")
                .button("Cancel", 0, null)
                .button("End ride", 1, () -> {
                    BikeService s = BikeService.instance;
                    if (s == null || BikeService.currentRide == null) return;
                    boolean kept = s.endRide();
                    toast(kept ? "Ride saved" : "Too short to keep (under 0.3 km)");
                    refreshRides();
                    refreshAnalytics();
                }).show();
    }

    private final Runnable rideUiTick = new Runnable() {
        @Override public void run() {
            RideTracker.Ride r = BikeService.currentRide;
            // "Riding now" only while the bike is actually sending. After the ignition goes off the
            // ride stays open for 2 minutes (in case it was just a stall) but is not shown as riding.
            boolean live = r != null && BikeService.instance != null
                    && System.currentTimeMillis() - BikeService.telemetryAt < 10_000;
            // The ride card stays while the ride is open, also in those 2 minutes after the ignition.
            liveRideRow.setVisibility(r != null ? View.VISIBLE : View.GONE);
            if (r != null) {
                String since = new java.text.SimpleDateFormat("HH:mm", Locale.ENGLISH).format(new java.util.Date(r.start));
                liveRideTitle.setText((live ? "Riding now" : "Ride in progress") + "  ·  since " + since);
                liveRideSum.setText(RideTracker.summary(r));
            }
            anRecording.setVisibility(live ? View.VISIBLE : View.GONE);
            if (wasRiding && r == null) { refreshRides(); refreshAnalytics(); } // a ride just ended
            else if (live && tab == TAB_ANALYTICS && System.currentTimeMillis() - anRefreshedAt > 15_000) refreshAnalytics();
            wasRiding = r != null;
            h.postDelayed(this, 1000);
        }
    };

    /** Rebuilds the Rides tab: the total of all rides, the filter, and the page of rides shown, newest first. */
    private void refreshRides() {
        if (ridesBody == null) return;
        ridesBody.removeAllViews();
        java.util.Calendar midnight = java.util.Calendar.getInstance();
        midnight.set(java.util.Calendar.HOUR_OF_DAY, 0);
        midnight.set(java.util.Calendar.MINUTE, 0);
        midnight.set(java.util.Calendar.SECOND, 0);
        maxTodaySaved = 0;
        long dayMs = 24 * 3600_000L;
        // From a day earlier too: a ride that started before midnight and ran past it counts today.
        for (RideTracker.Ride r : RideStore.between(this, midnight.getTimeInMillis() - dayMs, Long.MAX_VALUE))
            if (r.end >= midnight.getTimeInMillis()) maxTodaySaved = Math.max(maxTodaySaved, r.maxKmh);

        RideStore.Totals all = RideStore.totals(this, 0, Long.MAX_VALUE);
        ridesTotal.setText(ridesText(all));
        rideFilter.setVisibility(all.rides > 0 ? View.VISIBLE : View.GONE);
        java.text.SimpleDateFormat day = new java.text.SimpleDateFormat("d MMM yyyy", Locale.ENGLISH);
        showValue(rideFromText, rideFrom > 0 ? day.format(new java.util.Date(rideFrom)) : "", "From date");
        showValue(rideToText, rideTo > 0 ? day.format(new java.util.Date(rideTo)) : "", "To date");
        boolean filtered = all.rides > 0 && (rideFrom > 0 || rideTo > 0);
        long until = Long.MAX_VALUE;
        if (rideTo > 0) {   // the whole last day
            java.util.Calendar k = java.util.Calendar.getInstance();
            k.setTimeInMillis(rideTo);
            k.add(java.util.Calendar.DAY_OF_MONTH, 1);
            until = k.getTimeInMillis();
        }
        RideStore.Totals shown = filtered ? RideStore.totals(this, rideFrom, until) : all;
        rideFilterInfo.setVisibility(filtered ? View.VISIBLE : View.GONE);
        rideFilterSum.setText(ridesText(shown));

        int pageCount = Math.max(1, (shown.rides + RIDES_PER_PAGE - 1) / RIDES_PER_PAGE);
        ridePage = Math.max(0, Math.min(ridePage, pageCount - 1));   // the last page can empty after a delete
        ridePager.setVisibility(pageCount > 1 ? View.VISIBLE : View.GONE);
        ridePageText.setText("Page " + (ridePage + 1) + " of " + pageCount);
        setEnabledAll(ridePrev, ridePage > 0);
        setEnabledAll(rideNext, ridePage < pageCount - 1);
        if (all.rides == 0) {
            TextView t = text("No rides yet. Rides are recorded while the app is connected to the bike.", 13, MUTED, body(400));
            ridesBody.addView(t, marginTop(-1, -2, 10));
            return;
        }
        if (shown.rides == 0) {
            ridesBody.addView(text("No rides on these dates.", 13, MUTED, body(400)), marginTop(-1, -2, 10));
            return;
        }
        java.text.SimpleDateFormat when = new java.text.SimpleDateFormat("EEE d MMM · HH:mm", Locale.ENGLISH),
                whenYear = new java.text.SimpleDateFormat("EEE d MMM yyyy · HH:mm", Locale.ENGLISH);
        long newYear = startOf(System.currentTimeMillis(), java.util.Calendar.YEAR).getTimeInMillis();
        for (RideTracker.Ride r : RideStore.page(this, rideFrom, until, RIDES_PER_PAGE, ridePage * RIDES_PER_PAGE)) {
            LinearLayout row = hbox();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(14), dp(12), dp(14));
            row.setBackground(ripple(round(TILE, 18, 0)));
            row.setClickable(true);
            row.setOnClickListener(v -> openRide(r));
            // When, then time and speeds; the distance large on the right.
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(text((r.start < newYear ? whenYear : when).format(new java.util.Date(r.start)), 16, TEXT, body(600)));
            TextView sum = text(String.format(Locale.ROOT, "%s · avg %.0f · max %d km/h",
                    RideTracker.duration(r.durationMs()), r.avgKmh(), r.maxKmh), 13, SUB, body(400));
            sum.setPadding(0, dp(2), 0, 0);
            texts.addView(sum);
            row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
            TextView km = text("", 20, TEXT, display(600));
            km.setText(units(12, String.format(Locale.ROOT, "%.1f", r.km()), "km"));
            km.setPadding(dp(10), 0, dp(6), 0);
            row.addView(km);
            row.addView(new LineIcon(this, LineIcon.CHEVRON, MUTED), new LinearLayout.LayoutParams(dp(18), dp(18)));
            ridesBody.addView(row, marginTop(-1, -2, 8));
        }
    }

    /** "34 rides · 1,512.3 km" */
    private static String ridesText(RideStore.Totals t) {
        return String.format(Locale.ROOT, "%d ride%s · %,.1f km", t.rides, t.rides == 1 ? "" : "s", t.km);
    }

    // =====================================================================================
    // Analytics: totals for a period from the ride database, and distance per day / month / year
    // =====================================================================================

    private static final String[] PERIODS = {"Week", "Month", "Year", "All"};
    private static final int P_WEEK = 0, P_MONTH = 1, P_YEAR = 2, P_ALL = 3;
    private int period = P_WEEK;
    private final List<TextView> periodTabs = new ArrayList<>();
    private TextView anHeroLabel, anHeroKm, anTrend, anOdo, anRides, anTime, anAvg, anTop, anMileage, anPerRide, anBest;
    private LineIcon anTrendIcon;
    private LinearLayout anRecording;
    private BarChart anChart;
    private EngineCards anEngine;
    private long anRefreshedAt;
    private TextView anFuelSpend, anLitres, anFills, anPerLitre, anService, anPerKm, anCostNote;

    private void buildAnalytics(LinearLayout root) {
        root.addView(nameTitle("Analytics"));

        LinearLayout seg = hbox();
        seg.setPadding(dp(4), dp(4), dp(4), dp(4));
        seg.setBackground(round(PILL, 99, PILL_LINE));
        for (int i = 0; i < PERIODS.length; i++) {
            final int p = i;
            TextView t = text(PERIODS[i], 14, SUB, body(500));
            t.setGravity(Gravity.CENTER);
            t.setClickable(true);
            t.setOnClickListener(v -> { period = p; paintPeriods(); anChart.unpick(); anEngine.unpick(); refreshAnalytics(); });
            seg.addView(t, new LinearLayout.LayoutParams(0, dp(40), 1));
            periodTabs.add(t);
        }
        root.addView(seg, marginTop(-1, -2, 18));
        paintPeriods();

        anRecording = hbox();
        anRecording.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(round(BAD, 99, 0));
        anRecording.addView(dot, new LinearLayout.LayoutParams(dp(8), dp(8)));
        TextView rec = text("Recording this ride", 13, TEXT2, body(500));
        rec.setPadding(dp(8), 0, 0, 0);
        anRecording.addView(rec);
        anRecording.setVisibility(View.GONE);
        root.addView(anRecording, marginTop(-1, -2, 14));

        // Distance for the period, the change against the period before, and the odometer
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(20), dp(20), dp(20), dp(18));
        hero.setBackground(round(HERO, 28, HERO_LINE));
        anHeroLabel = caps("");
        hero.addView(anHeroLabel);
        anHeroKm = text("--", 56, TEXT, display(700));
        anHeroKm.setIncludeFontPadding(false);
        anHeroKm.setLetterSpacing(-0.03f);
        hero.addView(anHeroKm, marginTop(-2, -2, 12));
        LinearLayout trend = hbox();
        trend.setGravity(Gravity.CENTER_VERTICAL);
        anTrendIcon = new LineIcon(this, LineIcon.TREND_UP, OK);
        trend.addView(anTrendIcon, new LinearLayout.LayoutParams(dp(18), dp(18)));
        anTrend = text("", 13, OK, body(600));
        anTrend.setPadding(dp(8), 0, 0, 0);
        trend.addView(anTrend);
        hero.addView(trend, marginTop(-1, -2, 14));
        View line = new View(this);
        line.setBackgroundColor(HERO_LINE);
        hero.addView(line, marginTop(-1, dp(1), 16));
        LinearLayout odo = hbox();
        odo.setGravity(Gravity.CENTER_VERTICAL);
        odo.addView(text("Odometer", 13, SUB, body(400)), new LinearLayout.LayoutParams(0, -2, 1));
        anOdo = text("--", 15, TEXT, display(600));
        odo.addView(anOdo);
        hero.addView(odo, marginTop(-1, -2, 14));
        root.addView(hero, marginTop(-1, -2, 14));

        LinearLayout r1 = hbox();
        anRides = statTile(r1, "RIDES", 0);
        anTime = statTile(r1, "RIDING TIME", dp(10));
        root.addView(r1, marginTop(-1, -2, 12));
        LinearLayout r2 = hbox();
        anAvg = statTile(r2, "AVG SPEED", 0);
        anTop = statTile(r2, "TOP SPEED", dp(10));
        root.addView(r2, marginTop(-1, -2, 10));
        LinearLayout r3 = hbox();
        anMileage = statTile(r3, "MILEAGE", 0);
        anPerRide = statTile(r3, "AVG DISTANCE", dp(10));
        root.addView(r3, marginTop(-1, -2, 10));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(16), dp(14));
        card.setBackground(round(HERO, 28, HERO_LINE));
        LinearLayout ch = hbox();
        ch.setGravity(Gravity.CENTER_VERTICAL);
        ch.addView(text("Distance", 18, TEXT, display(600)), new LinearLayout.LayoutParams(0, -2, 1));
        anBest = text("", 12, MUTED, body(400));
        ch.addView(anBest);
        card.addView(ch);
        anChart = new BarChart();
        card.addView(anChart, marginTop(-1, dp(214), 0));
        root.addView(card, marginTop(-1, -2, 12));

        // Costs from Records: fuel and services in the period, and what a km cost.
        root.addView(sectionLabel("COSTS"));
        LinearLayout c1 = hbox();
        anFuelSpend = statTile(c1, "FUEL SPEND", 0);
        anLitres = statTile(c1, "FUEL", dp(10));
        root.addView(c1);
        LinearLayout c2 = hbox();
        anFills = statTile(c2, "FILL-UPS", 0);
        anPerLitre = statTile(c2, "AVG PRICE", dp(10));
        root.addView(c2, marginTop(-1, -2, 10));
        LinearLayout c3 = hbox();
        anService = statTile(c3, "SERVICE", 0);
        anPerKm = statTile(c3, "COST PER KM", dp(10));
        root.addView(c3, marginTop(-1, -2, 10));
        anCostNote = text("", 12, MUTED, body(400));
        anCostNote.setPadding(dp(4), 0, dp(4), 0);
        root.addView(anCostNote, marginTop(-1, -2, 10));

        root.addView(sectionLabel("ENGINE"));
        anEngine = new EngineCards(root);
    }

    private TextView statTile(LinearLayout row, String label, int leftGap) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(16), dp(16), dp(16), dp(16));
        t.setBackground(round(TILE, 18, 0));
        t.addView(caps(label));
        TextView v = text("--", 22, TEXT, display(600));
        v.setIncludeFontPadding(false);
        v.setPadding(0, dp(12), 0, 0);
        t.addView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(leftGap, 0, 0, 0);
        row.addView(t, lp);
        return v;
    }

    private void paintPeriods() {
        for (int i = 0; i < periodTabs.size(); i++) {
            boolean on = i == period;
            TextView t = periodTabs.get(i);
            paintOption(t, on);
        }
    }

    /** Values as they are, units smaller and grey: units("47", "km/h"), units("3", "h", "18", "min"). */
    private CharSequence units(int unitSp, String... parts) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i % 2 == 0) { if (i > 0) b.append(' '); b.append(parts[i]); continue; }
            int at = b.length();
            b.append(' ').append(parts[i]);
            b.setSpan(new AbsoluteSizeSpan(unitSp, true), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new ForegroundColorSpan(MUTED), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return b;
    }

    /** The ride being recorded right now (the bike is sending), or null. */
    private static RideTracker.Ride liveRide() {
        RideTracker.Ride r = BikeService.currentRide;
        return r != null && BikeService.instance != null
                && System.currentTimeMillis() - BikeService.telemetryAt < 10_000 ? r : null;
    }

    /** Midnight at the start of t's day, or the 1st of its month / 1 Jan of its year. */
    private static java.util.Calendar startOf(long t, int unit) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(java.util.Calendar.HOUR_OF_DAY, 0);
        c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        if (unit != java.util.Calendar.DAY_OF_MONTH) c.set(java.util.Calendar.DAY_OF_MONTH, 1);
        if (unit == java.util.Calendar.YEAR) c.set(java.util.Calendar.MONTH, 0);
        return c;
    }

    /** Recomputes the page from the database (plus the ride being recorded). */
    private void refreshAnalytics() {
        if (anChart == null) return;
        long now = System.currentTimeMillis();
        anRefreshedAt = now;
        final int DAY = java.util.Calendar.DAY_OF_MONTH, MONTH = java.util.Calendar.MONTH, YEAR = java.util.Calendar.YEAR;
        RideTracker.Ride live = liveRide();
        anRecording.setVisibility(live != null ? View.VISIBLE : View.GONE);

        // The period: `buckets` bars of one `unit` each, ending with the current day / month / year.
        int unit, buckets;
        String label, before = null;
        if (period == P_WEEK) { unit = DAY; buckets = 7; label = "LAST 7 DAYS"; before = "the previous 7 days"; }
        else if (period == P_MONTH) { unit = DAY; buckets = 30; label = "LAST 30 DAYS"; before = "the previous 30 days"; }
        else if (period == P_YEAR) { unit = MONTH; buckets = 12; label = "LAST 12 MONTHS"; before = "the previous 12 months"; }
        else {
            long first = RideStore.firstStart(this);
            if (first == 0 || (live != null && live.start < first)) first = live != null ? live.start : now;
            java.util.Calendar a = startOf(first, DAY), b = startOf(now, DAY);
            int months = (b.get(YEAR) - a.get(YEAR)) * 12 + b.get(MONTH) - a.get(MONTH);
            if (months < 24) { unit = MONTH; buckets = months + 1; }
            else { unit = YEAR; buckets = b.get(YEAR) - a.get(YEAR) + 1; }
            label = "ALL TIME";
        }
        long[] edges = new long[buckets + 1];
        java.util.Calendar c = startOf(now, unit);
        c.add(unit, 1);
        edges[buckets] = c.getTimeInMillis();
        for (int i = buckets - 1; i >= 0; i--) { c.add(unit, -1); edges[i] = c.getTimeInMillis(); }
        long from = edges[0];

        List<RideTracker.Ride> rides = RideStore.between(this, from, Long.MAX_VALUE);
        if (live != null && live.start >= from) rides.add(live);

        float[] perBucket = new float[buckets];
        double km = 0, mileageKm = 0, mileageSum = 0;
        long moving = 0;
        int top = 0;
        for (RideTracker.Ride r : rides) {
            double k = r.km();
            km += k;
            moving += r.movingMs;
            top = Math.max(top, r.maxKmh);
            int kml = r == live && BikeFrames.avgKmL > 0 ? BikeFrames.avgKmL : r.avgKmL;
            if (kml > 0) { mileageKm += k; mileageSum += k * kml; }
            for (int i = buckets - 1; i >= 0; i--) {
                if (r.start >= edges[i]) { perBucket[i] += (float) k; break; }
            }
        }
        int n = rides.size();

        anHeroLabel.setText(sentence("DISTANCE · " + label));
        anHeroKm.setText(units(22, kmText(km), "km"));

        if (before == null) {
            long first = rides.isEmpty() ? 0 : rides.get(0).start;
            showTrend(0, first == 0 ? "No rides recorded yet"
                    : "Since " + new java.text.SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(new java.util.Date(first)));
        } else {
            java.util.Calendar p = java.util.Calendar.getInstance();
            p.setTimeInMillis(from);
            p.add(unit, -buckets);
            double prev = 0;
            for (RideTracker.Ride r : RideStore.between(this, p.getTimeInMillis(), from)) prev += r.km();
            if (prev < 0.05) showTrend(0, km < 0.05 ? "No rides in this period" : "No rides in " + before);
            else {
                long pct = Math.round((km - prev) * 100 / prev);
                showTrend(pct == 0 ? 0 : pct > 0 ? 1 : -1,
                        (pct > 0 ? "+" : pct < 0 ? "−" : "") + Math.abs(pct) + "% vs " + before);
            }
        }

        int odo = BikeService.odoTenths > 0 ? BikeService.odoTenths : RideStore.lastOdo(this);
        anOdo.setText(odo > 0 ? units(12, String.format(Locale.ROOT, "%,.1f", odo / 10.0), "km") : "--");

        anRides.setText(String.valueOf(n));
        long min = Math.round(moving / 60_000.0);
        anTime.setText(n == 0 ? "--" : min >= 60 ? units(14, String.valueOf(min / 60), "h", String.valueOf(min % 60), "min")
                : units(14, String.valueOf(min), "min"));
        anAvg.setText(moving < 10_000 ? "--" : units(14, String.valueOf(Math.round(km / (moving / 3_600_000.0))), "km/h"));
        anTop.setText(top <= 0 ? "--" : units(14, String.valueOf(top), "km/h"));
        anMileage.setText(mileageKm <= 0 ? "--" : units(14, String.valueOf(Math.round(mileageSum / mileageKm)), "km/L"));
        anPerRide.setText(n == 0 ? "--" : units(14, String.format(Locale.ROOT, "%.1f", km / n), "km"));

        // Bars, their labels, and the best one
        String labelFmt = unit == YEAR ? "yyyy" : unit == MONTH ? (buckets > 12 ? "MMM yy" : "MMM")
                : buckets > 7 ? "d MMM" : "EEE";
        String bestFmt = unit == YEAR ? "yyyy" : unit == MONTH ? "MMM yyyy" : "EEE d MMM";
        java.text.SimpleDateFormat lf = new java.text.SimpleDateFormat(labelFmt, Locale.ENGLISH);
        java.text.SimpleDateFormat tf = new java.text.SimpleDateFormat(bestFmt, Locale.ENGLISH);
        String[] labels = new String[buckets], tips = new String[buckets];
        int best = -1;
        for (int i = 0; i < buckets; i++) {
            labels[i] = lf.format(new java.util.Date(edges[i]));
            tips[i] = tf.format(new java.util.Date(edges[i])) + " · " + String.format(Locale.ROOT, "%,.1f km", perBucket[i]);
            if (perBucket[i] > 0 && (best < 0 || perBucket[i] > perBucket[best])) best = i;
        }
        anBest.setText(best < 0 ? "" : "Best: " + tf.format(new java.util.Date(edges[best])) + " · " + String.format(Locale.ROOT, "%.1f km", perBucket[best]));
        anChart.set(perBucket, labels, tips);
        showCosts(from, km, before == null ? "since you started" : "in the " + label.toLowerCase(Locale.ROOT));

        // Engine: totals of the rides that have engine data, and mileage by each ride's main mode.
        RideTracker.Ride eng = new RideTracker.Ride();
        int engRides = 0;
        double[] milKm = new double[2], milSum = new double[2];
        int[] milRides = new int[2];
        for (RideTracker.Ride r : rides) {
            if (!r.hasEngine()) continue;
            eng.addEngine(r);
            engRides++;
            int kml = r == live && BikeFrames.avgKmL > 0 ? BikeFrames.avgKmL : r.avgKmL;
            if (kml <= 0 || r.modeMs() == 0) continue;
            int m = r.powerMs > r.ecoMs ? 1 : 0;
            milKm[m] += r.km(); milSum[m] += r.km() * kml; milRides[m]++;
        }
        anEngine.show(eng, engRides,
                milKm[0] > 0 ? (int) Math.round(milSum[0] / milKm[0]) : 0, milRides[0],
                milKm[1] > 0 ? (int) Math.round(milSum[1] / milKm[1]) : 0, milRides[1],
                "No engine data in this period yet. RPM, gear and ride mode are recorded for rides from this version on.");
    }

    /** Rs. in small grey before the amount: "Rs. 5,542". */
    private CharSequence rupees(double rs, boolean cents) {
        SpannableStringBuilder b = new SpannableStringBuilder("Rs. ");
        b.setSpan(new AbsoluteSizeSpan(14, true), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new ForegroundColorSpan(MUTED), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append(String.format(Locale.ROOT, cents ? "%,.2f" : "%,.0f", rs));
        return b;
    }

    /** The COSTS tiles: fill-ups and services from `from` on, and their cost per km ridden (`km`). */
    private void showCosts(long from, double km, String when) {
        double spend = 0, litres = 0, pricedLitres = 0, pricedSpend = 0, service = 0;
        int fills = 0, services = 0;
        for (Records.Fuel f : Records.fuel(this, from, Long.MAX_VALUE, false)) {
            fills++;
            spend += f.price;
            litres += f.litres;
            if (f.price > 0 && f.litres > 0) { pricedSpend += f.price; pricedLitres += f.litres; }
        }
        for (Records.Service s : Records.services(this, from, Long.MAX_VALUE)) { services++; service += s.cost; }
        anFuelSpend.setText(spend > 0 ? rupees(spend, false) : "--");
        anLitres.setText(litres > 0 ? units(14, num(Math.round(litres * 10) / 10.0), "L") : "--");
        anFills.setText(String.valueOf(fills));
        anPerLitre.setText(pricedLitres > 0 ? units(14, String.format(Locale.ROOT, "Rs. %,.0f", pricedSpend / pricedLitres), "/L") : "--");
        anService.setText(service > 0 ? rupees(service, false) : services > 0 ? "Rs. 0" : "--");
        double total = spend + service;
        anPerKm.setText(total > 0 && km >= 1 ? units(14, String.format(Locale.ROOT, "Rs. %.2f", total / km), "/km") : "--");
        anCostNote.setText(fills + services == 0 ? "No fill-ups or services " + when + ". Add them in Records."
                : "Fuel and services from Records, " + when + ". Cost per km uses the distance ridden.");
    }

    /** dir: 1 up (green), -1 down, 0 no arrow (just grey text). */
    private void showTrend(int dir, String s) {
        anTrend.setText(s);
        anTrendIcon.setVisibility(dir == 0 ? View.GONE : View.VISIBLE);
        anTrend.setPadding(dir == 0 ? 0 : dp(8), 0, 0, 0);
        int color = dir > 0 ? OK : dir < 0 ? WARN : MUTED;
        anTrend.setTextColor(color);
        anTrendIcon.setKind(dir < 0 ? LineIcon.TREND_DOWN : LineIcon.TREND_UP);
        anTrendIcon.setColor(color);
    }

    /** "155", "22.4", "1,234": whole kilometres from 100 up. */
    private static String kmText(double km) {
        return km >= 100 ? String.format(Locale.ROOT, "%,.0f", km) : String.format(Locale.ROOT, "%.1f", km);
    }

    /**
     * A bar chart that shows a bar's value in a bubble over it: tap a bar (again to hide it), or slide
     * along the chart. Anywhere in the bar's column counts, so short and empty bars can be picked too.
     */
    private abstract class PickChart extends View {
        private static final int HEAD = 24;   // dp kept free above the bars for the bubble
        private String[] tips = new String[0];
        private int picked = -1;
        float axisW, slot;                    // set by onDraw: where the bars start, and one bar's column
        private float downX, downY;
        private boolean sliding;
        private final int slop = android.view.ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
        private final Paint tipBg = new Paint(Paint.ANTI_ALIAS_FLAG), tipTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF tipRect = new android.graphics.RectF();

        PickChart() {
            super(MainActivity.this);
            tipBg.setColor(TEXT);
            tipTxt.setColor(BG);
            tipTxt.setTypeface(body(600));
            tipTxt.setTextSize(12 * getResources().getDisplayMetrics().scaledDensity);
            tipTxt.setTextAlign(Paint.Align.CENTER);
            setClickable(true);
        }

        /** The bubble texts, one per bar. A live update keeps the picked bar. */
        void setTips(String[] t) {
            tips = t;
            if (picked >= t.length) picked = -1;
        }

        void unpick() { pick(-1); }

        int pickedIndex() { return picked; }

        private void pick(int i) {
            if (i == picked) return;
            picked = i;
            invalidate();
        }

        private int barAt(float x) {
            if (slot <= 0 || tips.length == 0) return -1;
            return Math.max(0, Math.min(tips.length - 1, (int) ((x - axisW) / slot)));
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    sliding = false;
                    return true;
                case android.view.MotionEvent.ACTION_MOVE:
                    float dx = Math.abs(e.getX() - downX), dy = Math.abs(e.getY() - downY);
                    if (!sliding && dx > slop && dx > dy) {   // sideways: not the page scrolling
                        sliding = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (sliding) pick(barAt(e.getX()));
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                    if (!sliding) {
                        int i = barAt(e.getX());
                        pick(i == picked ? -1 : i);
                        performClick();
                    }
                    return true;
                default:
                    return true;
            }
        }

        /** The bar's colour, faded while another bar is picked. */
        int barColor(int i, int color) {
            return picked < 0 || picked == i ? color : withAlpha(color, (color >>> 24) * 2 / 5);
        }

        /** Draws the picked bar's bubble. Last, so it is over everything; tops: the y of each bar's top. */
        void drawTip(Canvas c, float[] tops) {
            if (picked < 0 || picked >= tips.length || picked >= tops.length) return;
            String s = tips[picked];
            float th = tipTxt.getTextSize(), w = tipTxt.measureText(s) + dp(20), hgt = th + dp(10);
            float cx = axisW + slot * (picked + 0.5f);
            cx = Math.max(w / 2, Math.min(getWidth() - w / 2, cx));
            float y = Math.max(0, tops[picked] - dp(5) - hgt);
            tipRect.set(cx - w / 2, y, cx + w / 2, y + hgt);
            c.drawRoundRect(tipRect, dp(8), dp(8), tipBg);
            c.drawText(s, cx, y + hgt / 2 + th * 0.36f, tipTxt);
        }
    }

    /** 1, 2, 2.5 or 5 times a power of ten, at least x (a chart's grid step). */
    private static float niceStep(float x) {
        if (x <= 0) return 10;
        double e = Math.pow(10, Math.floor(Math.log10(x)));
        double f = x / e;
        return (float) ((f <= 1 ? 1 : f <= 2 ? 2 : f <= 2.5 ? 2.5 : f <= 5 ? 5 : 10) * e);
    }

    /** Distance bars with a light grid and round numbers up the side. */
    private final class BarChart extends PickChart {
        private float[] values = new float[0];
        private String[] labels = new String[0];
        private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG), grid = new Paint(), txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();
        private final android.graphics.RectF rect = new android.graphics.RectF();

        BarChart() {
            grid.setColor(TILE_LINE);
            grid.setStrokeWidth(dp(1));
            txt.setColor(FAINT);
            txt.setTypeface(display(500));
            txt.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
        }

        void set(float[] v, String[] l, String[] tips) {
            values = v;
            labels = l;
            setTips(tips);
            StringBuilder d = new StringBuilder("Distance chart.");
            for (int i = 0; i < v.length; i++) if (v[i] > 0) d.append(' ').append(l[i]).append(String.format(Locale.ROOT, " %.1f km.", v[i]));
            setContentDescription(d);
            invalidate();
        }

        private String num(float v) {
            return v == Math.round(v) ? String.format(Locale.ROOT, "%,d", Math.round(v)) : String.format(Locale.ROOT, "%.1f", v);
        }

        @Override protected void onDraw(Canvas cv) {
            int n = values.length;
            if (n == 0) return;
            float max = 0;
            for (float v : values) max = Math.max(max, v);
            float step = niceStep(max / 3);
            int lines = max <= 0 ? 3 : Math.max(1, (int) Math.ceil(max / step - 1e-6));
            float topVal = lines * step;

            float th = txt.getTextSize();
            axisW = txt.measureText(num(topVal)) + dp(10);
            float top = dp(PickChart.HEAD) + th / 2 + dp(2), bottom = getHeight() - th - dp(10);
            txt.setTextAlign(Paint.Align.RIGHT);
            for (int i = 0; i <= lines; i++) {
                float y = bottom - (bottom - top) * i / lines;
                cv.drawLine(axisW, y, getWidth(), y, grid);
                cv.drawText(num(i * step), axisW - dp(8), y + th * 0.35f, txt);
            }

            slot = (getWidth() - axisW) / n;
            float bw = Math.min(slot * 0.62f, dp(26)), r = Math.min(bw / 2, dp(5));
            float[] radii = {r, r, r, r, 0, 0, 0, 0};
            float[] tops = new float[n];
            for (int i = 0; i < n; i++) {
                tops[i] = bottom;
                if (values[i] <= 0) continue;
                float cx = axisW + slot * (i + 0.5f);
                float hgt = Math.max(dp(3), (bottom - top) * values[i] / topVal);
                tops[i] = bottom - hgt;
                rect.set(cx - bw / 2, bottom - hgt, cx + bw / 2, bottom);
                path.reset();
                path.addRoundRect(rect, radii, android.graphics.Path.Direction.CW);
                bar.setColor(barColor(i, GAUGE));
                cv.drawPath(path, bar);
            }

            // As many labels as fit without touching, always including the last (current) bar.
            float widest = 0;
            for (String l : labels) widest = Math.max(widest, txt.measureText(l));
            int every = Math.max(1, (int) Math.ceil((widest + dp(6)) / slot));
            txt.setTextAlign(Paint.Align.CENTER);
            for (int i = n - 1; i >= 0; i -= every) {
                float cx = axisW + slot * (i + 0.5f);
                float half = txt.measureText(labels[i]) / 2;
                cx = Math.max(axisW + half, Math.min(getWidth() - half, cx));
                cv.drawText(labels[i], cx, getHeight() - dp(2), txt);
            }
            drawTip(cv, tops);
        }
    }

    // =====================================================================================
    // Engine cards: ride mode, mileage by mode, gears, RPM, idling, throttle. Analytics shows the
    // totals for its period, a ride's page shows that ride.
    // =====================================================================================

    private final class EngineCards {
        final TextView empty, ecoPct, powerPct, ecoTime, powerTime, ecoKm, powerKm;
        final TextView ecoMil, ecoMilSub, powerMil, powerMilSub, milNote, gearFoot;
        final TextView rpmAvg, rpmPeak, rpmAlerts, rpmFoot, idle, idleSub, throttle, throttleSub;
        final SplitBar timeBar, kmBar;
        final Columns gears, rpm;
        final LinearLayout cards;

        EngineCards(LinearLayout root) {
            empty = text("", 13, MUTED, body(400));
            empty.setLineSpacing(0, 1.2f);
            root.addView(empty);
            cards = new LinearLayout(MainActivity.this);
            cards.setOrientation(LinearLayout.VERTICAL);
            root.addView(cards);

            // Ride mode: share of riding time, and of distance
            LinearLayout mode = card(cards, "RIDE MODE", 0);
            LinearLayout pr = hbox();
            ecoPct = text("", 20, OK, display(700));
            pr.addView(ecoPct, new LinearLayout.LayoutParams(0, -2, 1));
            powerPct = text("", 20, WARN, display(700));
            pr.addView(powerPct);
            mode.addView(pr, marginTop(-1, -2, 12));
            timeBar = new SplitBar();
            mode.addView(timeBar, marginTop(-1, dp(12), 10));
            LinearLayout tr = hbox();
            ecoTime = text("", 12, MUTED, body(400));
            tr.addView(ecoTime, new LinearLayout.LayoutParams(0, -2, 1));
            powerTime = text("", 12, MUTED, body(400));
            tr.addView(powerTime);
            mode.addView(tr, marginTop(-1, -2, 8));
            View line = new View(MainActivity.this);
            line.setBackgroundColor(HERO_LINE);
            mode.addView(line, marginTop(-1, dp(1), 16));
            mode.addView(caps("DISTANCE BY MODE"), marginTop(-1, -2, 14));
            LinearLayout kr = hbox();
            ecoKm = text("", 15, TEXT, display(600));
            kr.addView(ecoKm, new LinearLayout.LayoutParams(0, -2, 1));
            powerKm = text("", 15, TEXT, display(600));
            kr.addView(powerKm);
            mode.addView(kr, marginTop(-1, -2, 10));
            kmBar = new SplitBar();
            mode.addView(kmBar, marginTop(-1, dp(12), 10));

            // Mileage by mode
            LinearLayout mr = hbox();
            ecoMil = statTile(mr, "ECO MILEAGE", 0);
            ecoMilSub = tileSub(ecoMil);
            powerMil = statTile(mr, "POWER MILEAGE", dp(10));
            powerMilSub = tileSub(powerMil);
            cards.addView(mr, marginTop(-1, -2, 10));
            milNote = text("", 12, MUTED, body(400));
            milNote.setPadding(dp(4), 0, dp(4), 0);
            cards.addView(milNote, marginTop(-1, -2, 8));

            // Time in each gear
            LinearLayout gc = card(cards, "TIME IN GEAR", 10);
            gears = new Columns();
            gc.addView(gears, marginTop(-1, dp(154), 0));
            gearFoot = text("", 12, MUTED, body(400));
            gc.addView(gearFoot, marginTop(-1, -2, 10));

            // RPM: average, peak, ECO alerts, and time in each 1000-rpm band
            LinearLayout rc = card(cards, "ENGINE RPM", 10);
            LinearLayout rs = hbox();
            rpmAvg = stat(rs, "AVERAGE", 19);
            rpmPeak = stat(rs, "PEAK", 19);
            rpmAlerts = stat(rs, "ECO ALERTS", 19);
            rc.addView(rs, marginTop(-1, -2, 12));
            rpm = new Columns();
            rc.addView(rpm, marginTop(-1, dp(134), 2));
            rpmFoot = text("", 12, MUTED, body(400));
            rc.addView(rpmFoot, marginTop(-1, -2, 10));

            // Idling and throttle
            LinearLayout it = hbox();
            idle = statTile(it, "IDLING", 0);
            idleSub = tileSub(idle);
            throttle = statTile(it, "THROTTLE", dp(10));
            throttleSub = tileSub(throttle);
            cards.addView(it, marginTop(-1, -2, 10));
        }

        private LinearLayout card(LinearLayout parent, String label, int top) {
            LinearLayout c = new LinearLayout(MainActivity.this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setPadding(dp(20), dp(18), dp(20), dp(16));
            c.setBackground(round(HERO, 28, HERO_LINE));
            c.addView(caps(label));
            parent.addView(c, marginTop(-1, -2, top));
            return c;
        }

        /** A small grey line under a stat tile's value. */
        private TextView tileSub(TextView value) {
            TextView t = text("", 12, MUTED, body(400));
            t.setPadding(0, dp(8), 0, 0);
            ((LinearLayout) value.getParent()).addView(t);
            return t;
        }

        /** Hides the charts' value bubbles. */
        void unpick() { gears.unpick(); rpm.unpick(); }

        /** e: engine totals; rides: how many rides they come from; mileage 0 = unknown. */
        void show(RideTracker.Ride e, int rides, int ecoKmL, int ecoRides, int powerKmL, int powerRides, String none) {
            boolean has = e.hasEngine();
            empty.setText(none);
            empty.setVisibility(has ? View.GONE : View.VISIBLE);
            cards.setVisibility(has ? View.VISIBLE : View.GONE);
            if (!has) return;

            long modeMs = e.modeMs();
            int eco = modeMs == 0 ? 0 : (int) Math.round(e.ecoMs * 100.0 / modeMs);
            ecoPct.setText(modeMs == 0 ? "--" : units(13, eco + "%", "ECO"));
            powerPct.setText(modeMs == 0 ? "" : units(13, (100 - eco) + "%", "POWER"));
            timeBar.set(e.ecoMs, e.powerMs);
            ecoTime.setText(modeMs == 0 ? "" : RideTracker.duration(e.ecoMs));
            powerTime.setText(modeMs == 0 ? "" : RideTracker.duration(e.powerMs));
            ecoKm.setText(units(12, String.format(Locale.ROOT, "%.1f", e.ecoKm), "km ECO"));
            powerKm.setText(units(12, String.format(Locale.ROOT, "%.1f", e.powerKm), "km POWER"));
            kmBar.set((long) (e.ecoKm * 1000), (long) (e.powerKm * 1000));

            ecoMil.setText(ecoKmL > 0 ? units(14, String.valueOf(ecoKmL), "km/L") : "--");
            ecoMilSub.setText(ecoRides == 0 ? "No ECO rides" : ecoRides + (ecoRides == 1 ? " ride" : " rides"));
            powerMil.setText(powerKmL > 0 ? units(14, String.valueOf(powerKmL), "km/L") : "--");
            powerMilSub.setText(powerRides == 0 ? "No POWER rides" : powerRides + (powerRides == 1 ? " ride" : " rides"));
            if (ecoKmL > 0 && powerKmL > 0) {
                long pct = Math.round((ecoKmL / (double) powerKmL - 1) * 100);
                milNote.setText(pct > 0 ? "POWER uses about " + pct + "% more fuel than ECO"
                        : pct < 0 ? "POWER used about " + (-pct) + "% less fuel than ECO here" : "ECO and POWER used about the same fuel");
            } else milNote.setText("A ride counts as ECO or POWER by the mode it spent most time in. Mileage is the cluster's average.");

            float[] gv = new float[6];
            String[] gl = {"N", "1", "2", "3", "4", "5"};
            int[] gc = new int[6];
            String[] gt = new String[6];
            int top = e.topGear();
            for (int i = 0; i < 6; i++) {
                gv[i] = e.gearMs[i] / 60_000f;
                gt[i] = (i == 0 ? "Neutral" : ordinal(i) + " gear") + " · " + exactTime(e.gearMs[i]);
                gc[i] = i == 0 ? FAINT : i == top ? GAUGE : withAlpha(GAUGE, 0x80);
            }
            gears.set(gv, gl, gc, "min", gt);
            StringBuilder f = new StringBuilder(top > 0 ? "Mostly in " + ordinal(top) : "No gear data");
            f.append(" · ").append(e.shifts).append(e.shifts == 1 ? " shift" : " shifts");
            if (rides > 1) f.append(" · ").append(Math.round(e.shifts / (double) rides)).append(" per ride");
            gearFoot.setText(f);

            int limit = BikeService.prefs(MainActivity.this).getInt("rpmLimit", 5000);
            rpmAvg.setText(e.avgRpm() > 0 ? String.format(Locale.ROOT, "%,d", e.avgRpm()) : "--");
            rpmPeak.setText(e.maxRpm > 0 ? String.format(Locale.ROOT, "%,d", e.maxRpm) : "--");
            rpmAlerts.setText(String.valueOf(e.rpmAlerts));
            rpmAlerts.setTextColor(e.rpmAlerts > 0 ? WARN : TEXT);
            float[] rv = new float[RideTracker.RPM_BANDS];
            String[] rl = new String[RideTracker.RPM_BANDS], rt = new String[RideTracker.RPM_BANDS];
            int[] rc = new int[RideTracker.RPM_BANDS];
            for (int i = 0; i < rv.length; i++) {
                rv[i] = e.rpmBandMs[i] / 60_000f;
                rt[i] = (i == 0 ? "Under 1,000" : i == rv.length - 1 ? i + ",000+" : i + ",000–" + i + ",999") + " rpm · "
                        + exactTime(e.rpmBandMs[i]);
                rl[i] = i == 0 ? "0" : i + "k";
                rc[i] = (i + 1) * 1000 > limit ? WARN : GAUGE;
            }
            rpm.set(rv, rl, rc, "min", rt);
            rpmFoot.setText("Time at each RPM. Amber is above your ECO alert level ("
                    + String.format(Locale.ROOT, "%,d", limit) + ").");

            idle.setText(units(14, idleText(e.idleMs)));
            idleSub.setText(e.engineMs == 0 ? "" : Math.round(e.idleMs * 100.0 / e.engineMs) + "% of engine time");
            throttle.setText(e.throttleMs < 10_000 ? "--" : units(14, String.valueOf(e.avgThrottle()), "% avg"));
            throttleSub.setText(e.throttleMs < 10_000 ? "" : "Hard " + Math.round(e.hardMs * 100.0 / e.throttleMs) + "% of the time");
        }
    }

    /** "45 s", "12 min", "1 h 5 min": the value and its unit for units(). */
    private static String[] idleText(long ms) {
        if (ms < 60_000) return new String[]{String.valueOf(Math.round(ms / 1000.0)), "s"};
        long min = Math.round(ms / 60_000.0);
        return min >= 60 ? new String[]{String.valueOf(min / 60), "h", String.valueOf(min % 60), "min"}
                : new String[]{String.valueOf(min), "min"};
    }

    /** "45 s", "12 min 5 s", "1 h 5 min" */
    private static String exactTime(long ms) {
        long s = Math.round(ms / 1000.0);
        if (s < 60) return s + " s";
        if (s < 3600) return s / 60 + " min" + (s % 60 > 0 ? " " + s % 60 + " s" : "");
        long min = Math.round(s / 60.0);
        return min / 60 + " h" + (min % 60 > 0 ? " " + min % 60 + " min" : "");
    }

    private static String ordinal(int n) {
        return n + (n == 1 ? "st" : n == 2 ? "nd" : n == 3 ? "rd" : "th");
    }

    private static int withAlpha(int color, int alpha) { return (color & 0x00FFFFFF) | (alpha << 24); }

    /** Two shares side by side in one rounded bar: ECO (teal) and POWER (amber). */
    private final class SplitBar extends View {
        private long a, b;
        private final Paint pa = new Paint(Paint.ANTI_ALIAS_FLAG), pb = new Paint(Paint.ANTI_ALIAS_FLAG),
                pe = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF rect = new android.graphics.RectF();

        SplitBar() {
            super(MainActivity.this);
            pa.setColor(OK); pb.setColor(WARN); pe.setColor(EMPTY);
        }

        void set(long a, long b) {
            this.a = a; this.b = b;
            long t = a + b;
            setContentDescription(t == 0 ? "No data" : Math.round(a * 100.0 / t) + "% ECO, " + Math.round(b * 100.0 / t) + "% POWER");
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = h / 2, gap = dp(3);
            long t = a + b;
            if (t == 0) { rect.set(0, 0, w, h); c.drawRoundRect(rect, r, r, pe); return; }
            float split = w * a / t;
            if (a > 0) { rect.set(0, 0, b > 0 ? Math.max(h, split - gap / 2) : w, h); c.drawRoundRect(rect, r, r, pa); }
            if (b > 0) { rect.set(a > 0 ? Math.min(w - h, split + gap / 2) : 0, 0, w, h); c.drawRoundRect(rect, r, r, pb); }
        }
    }

    /** Small labelled columns, each with its own colour (time in gear, time at each RPM). */
    private final class Columns extends PickChart {
        private float[] v = new float[0];
        private String[] l = new String[0];
        private int[] colors = new int[0];
        private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG), base = new Paint(Paint.ANTI_ALIAS_FLAG),
                txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();
        private final android.graphics.RectF rect = new android.graphics.RectF();

        Columns() {
            base.setColor(EMPTY);
            txt.setColor(FAINT);
            txt.setTypeface(display(500));
            txt.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
            txt.setTextAlign(Paint.Align.CENTER);
        }

        void set(float[] v, String[] l, int[] colors, String unit, String[] tips) {
            this.v = v; this.l = l; this.colors = colors;
            setTips(tips);
            StringBuilder d = new StringBuilder();
            for (int i = 0; i < v.length; i++) if (v[i] > 0)
                d.append(l[i]).append(String.format(Locale.ROOT, ": %.1f %s. ", v[i], unit));
            setContentDescription(d.length() == 0 ? "No data" : d.toString().trim());
            invalidate();
        }

        /** Axis steps in seconds: each one reads as a round number of s, min or h. */
        private final int[] STEPS = {5, 10, 15, 30, 60, 120, 300, 600, 900, 1800, 3600, 7200, 10800, 18000, 36000, 72000, 180000, 360000};

        private String axisLabel(int sec) {
            if (sec == 0) return "0";
            if (sec < 60) return sec + "s";
            if (sec < 3600 || sec % 3600 != 0) return sec / 60 + "m";
            return sec / 3600 + "h";
        }

        @Override protected void onDraw(Canvas c) {
            int n = v.length;
            if (n == 0) return;
            float max = 0;
            for (float x : v) max = Math.max(max, x);
            float maxSec = max * 60;
            // Round scale: the smallest step that covers the tallest column in at most 4 lines
            int step = STEPS[STEPS.length - 1];
            for (int st : STEPS) if (Math.ceil(maxSec / st) <= 4) { step = st; break; }
            int ticks = Math.max(1, (int) Math.ceil(maxSec / step));
            float topSec = ticks * step;

            float th = txt.getTextSize(), bottom = getHeight() - th - dp(8), top = dp(PickChart.HEAD) + th / 2 + dp(2);
            txt.setTextAlign(Paint.Align.RIGHT);
            axisW = 0;
            for (int i = 0; i <= ticks; i++) axisW = Math.max(axisW, txt.measureText(axisLabel(i * step)));
            axisW += dp(8);
            for (int i = 0; i <= ticks; i++) {
                float y = bottom - (bottom - top) * i / ticks;
                if (i > 0) c.drawRect(axisW, y, getWidth(), y + Math.max(1, dp(1) / 2), base);
                c.drawText(axisLabel(i * step), axisW - dp(6), y + th * 0.35f, txt);
            }
            txt.setTextAlign(Paint.Align.CENTER);

            slot = (getWidth() - axisW) / n;
            float bw = Math.min(slot * 0.62f, dp(30)), r = Math.min(bw / 2, dp(5));
            float[] radii = {r, r, r, r, 0, 0, 0, 0};
            float[] tops = new float[n];
            for (int i = 0; i < n; i++) {
                float cx = axisW + slot * (i + 0.5f);
                tops[i] = bottom - dp(3);
                rect.set(cx - bw / 2, bottom - dp(3), cx + bw / 2, bottom);
                c.drawRect(rect, base);
                if (v[i] > 0 && max > 0) {
                    float hgt = Math.max(dp(3), (bottom - top) * v[i] * 60 / topSec);
                    rect.set(cx - bw / 2, bottom - hgt, cx + bw / 2, bottom);
                    path.reset();
                    path.addRoundRect(rect, radii, android.graphics.Path.Direction.CW);
                    tops[i] = bottom - hgt;
                    bar.setColor(barColor(i, colors[i]));
                    c.drawPath(path, bar);
                }
                c.drawText(l[i], cx, getHeight() - dp(2), txt);
            }
            drawTip(c, tops);
        }
    }

    /**
     * A ride's speed over time: a line with a soft fill, broken where there is no data. Slide along it
     * (or tap) to read the speed and the time of day at that point.
     */
    private final class SpeedChart extends PickChart {
        private float[] v = new float[0];
        private int stepSec = 5;
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG),
                grid = new Paint(), txt = new Paint(Paint.ANTI_ALIAS_FLAG), mark = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path stroke = new android.graphics.Path(), area = new android.graphics.Path();
        /** Time axis steps in seconds, each a round number of min or h. */
        private final int[] STEPS = {60, 120, 300, 600, 900, 1200, 1800, 3600, 7200, 10800, 14400, 21600, 43200};

        SpeedChart() {
            line.setColor(GAUGE);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(dp(2));
            line.setStrokeJoin(Paint.Join.ROUND);
            line.setStrokeCap(Paint.Cap.ROUND);
            fill.setColor(withAlpha(ACCENT, 0x30));
            grid.setColor(TILE_LINE);
            grid.setStrokeWidth(dp(1));
            mark.setColor(GAUGE);
            txt.setColor(FAINT);
            txt.setTypeface(display(500));
            txt.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
        }

        void set(float[] points, int stepSec, long start) {
            v = points;
            this.stepSec = stepSec;
            java.text.SimpleDateFormat hm = new java.text.SimpleDateFormat("HH:mm", Locale.ENGLISH);
            String[] tips = new String[points.length];
            for (int i = 0; i < points.length; i++) {
                String at = hm.format(new java.util.Date(start + (long) i * stepSec * 1000));
                tips[i] = points[i] < 0 ? "No data · " + at : Math.round(points[i]) + " km/h · " + at;
            }
            setTips(tips);
            float max = 0;
            for (float x : points) max = Math.max(max, x);
            setContentDescription(String.format(Locale.ROOT, "Speed graph over %s, up to %d km/h.",
                    RideTracker.duration((long) points.length * stepSec * 1000), Math.round(max)));
            invalidate();
        }

        private String timeLabel(int sec) {
            if (sec == 0) return "0";
            if (sec < 3600 || sec % 3600 != 0) return sec / 60 + "m";
            return sec / 3600 + "h";
        }

        @Override protected void onDraw(Canvas cv) {
            int n = v.length;
            if (n == 0) return;
            float max = 0;
            for (float x : v) max = Math.max(max, x);
            float step = niceStep(Math.max(max, 10) / 3);
            int lines = Math.max(1, (int) Math.ceil(max / step - 1e-6));
            float topVal = lines * step;

            float th = txt.getTextSize();
            axisW = txt.measureText(String.valueOf(Math.round(topVal))) + dp(10);
            float top = dp(PickChart.HEAD) + th / 2 + dp(2), bottom = getHeight() - th - dp(10);
            txt.setTextAlign(Paint.Align.RIGHT);
            for (int i = 0; i <= lines; i++) {
                float y = bottom - (bottom - top) * i / lines;
                cv.drawLine(axisW, y, getWidth(), y, grid);
                cv.drawText(String.valueOf(Math.round(i * step)), axisW - dp(8), y + th * 0.35f, txt);
            }

            // Time along the bottom, from the ride's start, in as many round steps as fit.
            float w = getWidth() - axisW;
            slot = w / n;
            int totalSec = n * stepSec, tick = STEPS[STEPS.length - 1];
            float roomFor = Math.max(1, w / (txt.measureText("00m") + dp(24)));
            for (int st : STEPS) if (totalSec / (float) st <= roomFor) { tick = st; break; }
            txt.setTextAlign(Paint.Align.CENTER);
            for (int t = 0; t <= totalSec; t += tick) {
                String l = timeLabel(t);
                float half = txt.measureText(l) / 2;
                float x = Math.max(axisW + half, Math.min(getWidth() - half, axisW + w * t / totalSec));
                cv.drawText(l, x, getHeight() - dp(2), txt);
            }

            // The line, in runs between gaps; each run filled down to the axis.
            float[] tops = new float[n];
            stroke.reset();
            area.reset();
            int runStart = -1;
            float lastX = 0;
            for (int i = 0; i <= n; i++) {
                boolean has = i < n && v[i] >= 0;
                if (has) {
                    float x = axisW + slot * (i + 0.5f), y = bottom - (bottom - top) * v[i] / topVal;
                    tops[i] = y;
                    if (runStart < 0) { stroke.moveTo(x, y); area.moveTo(x, bottom); area.lineTo(x, y); runStart = i; }
                    else { stroke.lineTo(x, y); area.lineTo(x, y); }
                    lastX = x;
                } else {
                    if (i < n) tops[i] = bottom;
                    if (runStart >= 0) { area.lineTo(lastX, bottom); area.close(); runStart = -1; }
                }
            }
            cv.drawPath(area, fill);
            cv.drawPath(stroke, line);

            int p = pickedIndex();
            if (p >= 0 && p < n) {
                float x = axisW + slot * (p + 0.5f);
                cv.drawLine(x, top, x, bottom, grid);
                if (v[p] >= 0) {
                    mark.setColor(HERO);
                    cv.drawCircle(x, tops[p], dp(5), mark);
                    mark.setColor(GAUGE);
                    cv.drawCircle(x, tops[p], dp(7) / 2f, mark);
                }
            }
            drawTip(cv, tops);
        }
    }

    // ---------- one ride's page (tap a ride in Rides) ----------
    private TextView rideWhen, rideKm, rideTime, rideMoving, rideAvg, rideTop, rideMileage, rideOdo;
    private EngineCards rideEngine;
    private FrameLayout rideDelete;
    private SpeedChart rideSpeed;
    private LinearLayout rideSpeedCard;

    private void buildRidePage(LinearLayout root) {
        root.addView(backButton("Back to rides", () -> showTab(TAB_RIDES)), new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout top = hbox();
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        rideWhen = text("", 14, SUB, body(400));
        head.addView(rideWhen);
        rideKm = text("", 48, TEXT, display(600));
        rideKm.setLetterSpacing(-0.02f);
        rideKm.setPadding(0, dp(2), 0, 0);
        head.addView(rideKm);
        top.addView(head, new LinearLayout.LayoutParams(0, -2, 1));
        rideDelete = iconTile(LineIcon.TRASH, 44, 14, RED_BG, RED_TEXT);
        rideDelete.setBackground(ripple(round(RED_BG, 14, RED_LINE)));
        rideDelete.setContentDescription("Delete this ride");
        rideDelete.setVisibility(View.GONE);
        top.addView(rideDelete);
        root.addView(top, marginTop(-1, -2, 16));

        LinearLayout r1 = hbox();
        rideTime = statTile(r1, "RIDING TIME", 0);
        rideMoving = statTile(r1, "MOVING", dp(10));
        root.addView(r1, marginTop(-1, -2, 16));
        LinearLayout r2 = hbox();
        rideAvg = statTile(r2, "AVG SPEED", 0);
        rideTop = statTile(r2, "TOP SPEED", dp(10));
        root.addView(r2, marginTop(-1, -2, 10));
        LinearLayout r3 = hbox();
        rideMileage = statTile(r3, "MILEAGE", 0);
        rideOdo = statTile(r3, "ODO AT END", dp(10));
        root.addView(r3, marginTop(-1, -2, 10));

        LinearLayout sc = rideSpeedCard = new LinearLayout(this);
        sc.setOrientation(LinearLayout.VERTICAL);
        sc.setPadding(dp(20), dp(18), dp(16), dp(14));
        sc.setBackground(round(HERO, 28, HERO_LINE));
        sc.addView(text("Speed", 18, TEXT, display(600)));
        rideSpeed = new SpeedChart();
        sc.addView(rideSpeed, marginTop(-1, dp(200), 0));
        root.addView(sc, marginTop(-1, -2, 12));

        root.addView(sectionLabel("ENGINE"));
        rideEngine = new EngineCards(root);
    }

    private void openRide(RideTracker.Ride r) {
        // Not for the ride being recorded: it has no row yet.
        rideDelete.setVisibility(r.id > 0 ? View.VISIBLE : View.GONE);
        rideDelete.setOnClickListener(v -> confirmDelete("Delete this ride?",
                "It is removed from this phone, and from the totals and Analytics.", "Delete", () -> {
                    RideStore.delete(this, r.id);
                    refreshAnalytics();
                    showTab(TAB_RIDES);
                    toast("Ride deleted");
                }));
        java.text.SimpleDateFormat day = new java.text.SimpleDateFormat("EEE d MMM yyyy · HH:mm", Locale.ENGLISH),
                hm = new java.text.SimpleDateFormat("HH:mm", Locale.ENGLISH);
        rideWhen.setText(day.format(new java.util.Date(r.start)) + " – " + hm.format(new java.util.Date(r.end)));
        rideKm.setText(units(20, String.format(Locale.ROOT, "%.1f", r.km()), "km"));
        rideTime.setText(units(14, idleText(r.durationMs())));
        rideMoving.setText(units(14, idleText(r.movingMs)));
        rideAvg.setText(r.avgKmh() <= 0 ? "--" : units(14, String.valueOf(Math.round(r.avgKmh())), "km/h"));
        rideTop.setText(r.maxKmh <= 0 ? "--" : units(14, String.valueOf(r.maxKmh), "km/h"));
        rideMileage.setText(r.avgKmL <= 0 ? "--" : units(14, String.valueOf(r.avgKmL), "km/L"));
        rideOdo.setText(r.odoEnd <= 0 ? "--" : units(12, String.format(Locale.ROOT, "%,.1f", r.odoEnd / 10.0), "km"));
        SpeedTrace tr = r.trace != null ? r.trace : r.id > 0 ? RideStore.trace(this, r.id) : null;
        float[] pts = tr == null ? new float[0] : tr.points();
        rideSpeed.unpick();
        rideSpeed.set(pts, tr == null ? 5 : tr.step(), r.start);
        rideSpeedCard.setVisibility(pts.length < 2 ? View.GONE : View.VISIBLE);   // no card for rides without one
        rideEngine.unpick();
        int m = r.modeMs() == 0 || r.avgKmL <= 0 ? -1 : r.powerMs > r.ecoMs ? 1 : 0;
        rideEngine.show(r, 1, m == 0 ? r.avgKmL : 0, m == 0 ? 1 : 0, m == 1 ? r.avgKmL : 0, m == 1 ? 1 : 0,
                "No engine data for this ride. RPM, gear and ride mode are recorded for rides from this version on.");
        showTab(TAB_RIDE);
        View page = pages.get(TAB_RIDE);
        if (page instanceof ScrollView) page.scrollTo(0, 0);
    }

    // =====================================================================================
    // Records: fuel fill-ups and services, typed in by hand (fuel and service tables in rides.db). Tap one to
    // load it back into the form and change or delete it.
    // =====================================================================================

    private static final int REC_FUEL = 0, REC_SERVICE = 1;
    private int recKind = REC_FUEL;
    private final List<TextView> recTabs = new ArrayList<>();
    private FuelForm fuelForm;
    private ServiceForm serviceForm;
    private LinearLayout recList, nextCard;
    private TextView recCount, nextTitle, nextSub;
    private LineIcon nextIcon;

    static final List<String> SHEDS = java.util.Arrays.asList("CPC", "LIOC", "RM Parks (Shell)", "SINO");
    static final List<String> PAY = java.util.Arrays.asList("Cash", "Card");

    private void buildRecords(LinearLayout root) {
        root.addView(nameTitle("Records"));

        LinearLayout seg = hbox();
        seg.setPadding(dp(4), dp(4), dp(4), dp(4));
        seg.setBackground(round(PILL, 99, PILL_LINE));
        String[] names = {"Fuel fill-ups", "Service history"};
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            TextView t = text(names[i], 14, SUB, body(500));
            t.setGravity(Gravity.CENTER);
            t.setClickable(true);
            t.setOnClickListener(v -> { setRecKind(k); refreshRecords(); });
            seg.addView(t, new LinearLayout.LayoutParams(0, dp(44), 1));
            recTabs.add(t);
        }
        root.addView(seg, marginTop(-1, -2, 18));

        // Service tab only: when the next service is, from the most recent service.
        nextCard = hbox();
        nextCard.setGravity(Gravity.CENTER_VERTICAL);
        nextCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        nextIcon = new LineIcon(this, LineIcon.CALENDAR, LINK);
        FrameLayout ni = new FrameLayout(this);
        ni.setBackground(round(SELECTED, 12, 0));
        ni.addView(nextIcon, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        nextCard.addView(ni, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout nt = new LinearLayout(this);
        nt.setOrientation(LinearLayout.VERTICAL);
        nt.setPadding(dp(12), 0, 0, 0);
        nextTitle = text("", 14, TEXT, body(600));
        nt.addView(nextTitle);
        nextSub = text("", 12, MUTED, body(400));
        nextSub.setPadding(0, dp(2), 0, 0);
        nt.addView(nextSub);
        nextCard.addView(nt, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(nextCard, marginTop(-1, -2, 14));

        fuelForm = new FuelForm(root);
        serviceForm = new ServiceForm(root);

        LinearLayout lh = hbox();
        lh.setGravity(Gravity.CENTER_VERTICAL);
        lh.addView(text("History", 20, TEXT, display(600)), new LinearLayout.LayoutParams(0, -2, 1));
        recCount = text("", 13, MUTED, body(400));
        lh.addView(recCount);
        root.addView(lh, marginTop(-1, -2, 26));
        recList = new LinearLayout(this);
        recList.setOrientation(LinearLayout.VERTICAL);
        root.addView(recList);
        setRecKind(REC_FUEL);
    }

    private void setRecKind(int k) {
        recKind = k;
        for (int i = 0; i < recTabs.size(); i++) {
            boolean on = i == k;
            TextView t = recTabs.get(i);
            paintOption(t, on);
        }
        if (fuelForm == null) return;
        fuelForm.card.setVisibility(k == REC_FUEL ? View.VISIBLE : View.GONE);
        serviceForm.card.setVisibility(k == REC_SERVICE ? View.VISIBLE : View.GONE);
    }

    private void scrollRecordsTop() {
        View page = pages.get(TAB_RECORDS);
        if (page instanceof ScrollView) ((ScrollView) page).smoothScrollTo(0, 0);
    }

    /** Rebuilds the history list (and the next-service card) for the tab shown. */
    private void refreshRecords() {
        if (recList == null) return;
        recList.removeAllViews();
        java.text.SimpleDateFormat dayFmt = new java.text.SimpleDateFormat("EEE d MMM", Locale.ENGLISH),
                dayYearFmt = new java.text.SimpleDateFormat("EEE d MMM yyyy", Locale.ENGLISH),
                hm = new java.text.SimpleDateFormat("HH:mm", Locale.ENGLISH);
        int year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        java.util.Calendar k = java.util.Calendar.getInstance();

        if (recKind == REC_FUEL) {
            nextCard.setVisibility(View.GONE);
            List<Records.Fuel> all = Records.fuel(this);
            recCount.setText(all.size() + (all.size() == 1 ? " fill-up" : " fill-ups"));
            if (all.isEmpty()) emptyNote("No fill-ups yet. Add one above each time you fill the tank.");
            for (Records.Fuel f : all) {
                k.setTimeInMillis(f.timeMs);
                String title = (k.get(java.util.Calendar.YEAR) == year ? dayFmt : dayYearFmt).format(new java.util.Date(f.timeMs))
                        + (f.hasTime ? " · " + hm.format(new java.util.Date(f.timeMs)) : "");
                List<String> parts = new ArrayList<>();
                if (!f.shed.isEmpty()) parts.add(f.shed);
                if (f.litres > 0) parts.add(num(f.litres) + " L");
                if (!f.paidBy.isEmpty()) parts.add(f.paidBy);
                boolean editing = fuelForm.editing != null && fuelForm.editing.id == f.id;
                recordRow(LineIcon.FUEL, title, android.text.TextUtils.join(" · ", parts), null,
                        f.price > 0 ? money(f.price) : "--", editing, () -> showFuel(f, title));
            }
        } else {
            Records.Service latest = Records.latestService(this);
            if (latest != null && (latest.nextMs > 0 || latest.nextKm > 0)) {
                nextCard.setVisibility(View.VISIBLE);
                boolean late = false;
                List<String> when = new ArrayList<>(), subs = new ArrayList<>();
                if (latest.nextMs > 0) {
                    long today = startOf(System.currentTimeMillis(), java.util.Calendar.DAY_OF_MONTH).getTimeInMillis();
                    long days = Math.round((latest.nextMs - today) / 86_400_000.0);
                    late = days < 0;
                    when.add(dayYearFmt.format(new java.util.Date(latest.nextMs)));
                    subs.add(late ? "Was due " + (-days == 1 ? "yesterday" : -days + " days ago")
                            : days == 0 ? "Today" : days == 1 ? "Tomorrow · reminder sent at 9 AM today"
                            : "In " + days + " days · reminder at 9 AM the day before");
                }
                if (latest.nextKm > 0) {
                    when.add(String.format(Locale.ROOT, "%,d km", latest.nextKm));
                    int odoNow = odoKmNow();
                    if (odoNow > 0) {
                        int left = latest.nextKm - odoNow;
                        if (left < 0) late = true;
                        subs.add(left < 0 ? String.format(Locale.ROOT, "%,d km past", -left)
                                : String.format(Locale.ROOT, "%,d km to go", left)
                                + (left > ServiceReminder.KM_AHEAD ? " · reminder " + ServiceReminder.KM_AHEAD + " km before" : ""));
                    }
                }
                nextCard.setBackground(round(late ? WARN_BG : HERO, 20, late ? WARN : HERO_LINE));
                nextIcon.setColor(late ? WARN : LINK);
                nextTitle.setText("Next service · " + android.text.TextUtils.join(" or ", when));
                nextSub.setText(android.text.TextUtils.join("\n", subs));
                nextSub.setTextColor(late ? WARN : MUTED);
            } else nextCard.setVisibility(View.GONE);

            List<Records.Service> all = Records.services(this);
            recCount.setText(all.size() + (all.size() == 1 ? " service" : " services"));
            if (all.isEmpty()) emptyNote("No services yet. Add one above after each visit to the workshop.");
            for (Records.Service sv : all) {
                k.setTimeInMillis(sv.timeMs);
                String title = (k.get(java.util.Calendar.YEAR) == year ? dayFmt : dayYearFmt).format(new java.util.Date(sv.timeMs));
                List<String> parts = new ArrayList<>();
                if (!sv.workshop.isEmpty()) parts.add(sv.workshop);
                if (sv.odoKm > 0) parts.add(String.format(Locale.ROOT, "%,d km", sv.odoKm));
                List<String> nx = new ArrayList<>();
                if (sv.nextMs > 0) nx.add(dayYearFmt.format(new java.util.Date(sv.nextMs)));
                if (sv.nextKm > 0) nx.add(String.format(Locale.ROOT, "%,d km", sv.nextKm));
                String extra = nx.isEmpty() ? null : "Next: " + android.text.TextUtils.join(" or ", nx);
                boolean editing = serviceForm.editing != null && serviceForm.editing.id == sv.id;
                recordRow(LineIcon.WRENCH, title, android.text.TextUtils.join(" · ", parts), extra,
                        sv.cost > 0 ? money(sv.cost) : "--", editing, () -> showService(sv, title));
            }
        }
    }

    /** A fill-up's details; the pencil puts it in the form above to edit (or delete) it. */
    private void showFuel(Records.Fuel f, String when) {
        Sheet sh = new Sheet("Fill-up", when);
        sh.detail("Shed", f.shed);
        sh.detail("Amount", f.litres > 0 ? num(f.litres) + " L" : "");
        sh.detail("Price", f.price > 0 ? money(f.price) : "");
        sh.detail("Per litre", f.price > 0 && f.litres > 0 ? money(f.price / f.litres) : "");
        sh.detail("Paid by", f.paidBy);
        sh.action(LineIcon.PENCIL, "Edit this fill-up", () -> { fuelForm.load(f); scrollRecordsTop(); })
                .button("Close", 0, null).show();
    }

    /** A service's details; the pencil puts it in the form above to edit (or delete) it. */
    private void showService(Records.Service sv, String when) {
        java.text.SimpleDateFormat day = new java.text.SimpleDateFormat("EEE d MMM yyyy", Locale.ENGLISH);
        List<String> next = new ArrayList<>();
        if (sv.nextMs > 0) next.add(day.format(new java.util.Date(sv.nextMs)));
        if (sv.nextKm > 0) next.add(String.format(Locale.ROOT, "%,d km", sv.nextKm));
        Sheet sh = new Sheet("Service", when);
        sh.detail("Workshop", sv.workshop);
        sh.detail("Odometer", sv.odoKm > 0 ? String.format(Locale.ROOT, "%,d km", sv.odoKm) : "");
        sh.detail("Cost", sv.cost > 0 ? money(sv.cost) : "");
        sh.detail("Paid by", sv.paidBy);
        sh.detail("Next service", android.text.TextUtils.join(" or ", next));
        sh.detail("Notes", sv.notes);
        sh.action(LineIcon.PENCIL, "Edit this service", () -> { serviceForm.load(sv); scrollRecordsTop(); })
                .button("Close", 0, null).show();
    }

    private void emptyNote(String s) {
        recList.addView(text(s, 13, MUTED, body(400)), marginTop(-1, -2, 10));
    }

    private void recordRow(int icon, String title, String sub, String extra, String right, boolean editing, Runnable open) {
        LinearLayout row = hbox();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(16), dp(12));
        row.setBackground(ripple(round(TILE, 18, editing ? LINK : 0)));
        row.setClickable(true);
        row.setOnClickListener(v -> open.run());
        row.addView(iconTile(icon, 44, 14, SELECTED, TEXT));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(8), 0);
        texts.addView(text(title, 15, TEXT, body(600)));
        if (!sub.isEmpty()) {
            TextView st = text(sub, 12, MUTED, body(400));
            st.setPadding(0, dp(2), 0, 0);
            texts.addView(st);
        }
        if (extra != null) {
            TextView et = text(extra, 12, LINK, body(500));
            et.setPadding(0, dp(2), 0, 0);
            texts.addView(et);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(text(right, 15, TEXT, display(600)));
        recList.addView(row, marginTop(-1, -2, 10));
    }

    /** "Rs. 2,856.00" */
    private static String money(double rs) { return String.format(Locale.ROOT, "Rs. %,.2f", rs); }

    /** 8.4, 12.25, 10: up to two decimals, no trailing zeros. */
    private static String num(double v) {
        String t = String.format(Locale.ROOT, "%.2f", v);
        t = t.replaceAll("0+$", "");
        return t.endsWith(".") ? t.substring(0, t.length() - 1) : t;
    }

    /** A typed number, or -1 if empty, -2 if not a number. */
    private static double parse(EditText e) {
        String t = e.getText().toString().trim().replace(",", "");
        if (t.isEmpty()) return -1;
        try {
            double d = Double.parseDouble(t);
            return d < 0 || Double.isNaN(d) || Double.isInfinite(d) ? -2 : d;
        } catch (NumberFormatException ex) {
            return -2;
        }
    }

    // ---------- form pieces ----------

    /** Small caps label over a field, with a red star when it must be filled. */
    private TextView formLabel(String s, boolean required) {
        TextView t = caps(s);
        if (required) {
            String l = sentence(s);
            SpannableString sp = new SpannableString(l + "  *");
            sp.setSpan(new ForegroundColorSpan(BAD), l.length(), sp.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            t.setText(sp);
        }
        return t;
    }

    /** Label over a field, as one column. */
    private LinearLayout labeled(String label, boolean required, View field) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.addView(formLabel(label, required));
        c.addView(field, marginTop(-1, dp(56), 10));
        return c;
    }

    /** Two labeled fields side by side. */
    private LinearLayout pair(LinearLayout a, LinearLayout b) {
        LinearLayout row = hbox();
        row.addView(a, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(12), 0, 0, 0);
        row.addView(b, lp);
        return row;
    }

    private LinearLayout fieldBox() {
        LinearLayout box = hbox();
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(16), 0, dp(14), 0);
        box.setBackground(round(TILE, 14, PILL_LINE));
        return box;
    }

    /** A text box, optionally with a grey "Rs." before or "L" after. */
    private EditText field(LinearLayout box, String prefix, String hint, String suffix, int inputType) {
        if (prefix != null) {
            TextView pt = text(prefix, 16, SUB, body(500));
            pt.setPadding(0, 0, dp(8), 0);
            box.addView(pt);
        }
        EditText e = new EditText(this);
        e.setInputType(inputType);
        e.setSingleLine((inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0);
        e.setHint(hint);
        e.setHintTextColor(FAINT);
        e.setTextColor(TEXT);
        e.setTextSize(16);
        e.setTypeface(body(400));
        e.setBackground(null);
        e.setPadding(0, 0, 0, 0);
        box.addView(e, new LinearLayout.LayoutParams(0, -1, 1));
        box.setOnClickListener(v -> { e.requestFocus(); showKeyboard(e); });
        if (suffix != null) box.addView(text(suffix, 16, SUB, body(500)));
        return e;
    }

    private void showKeyboard(View v) {
        android.view.inputmethod.InputMethodManager im = getSystemService(android.view.inputmethod.InputMethodManager.class);
        if (im != null) im.showSoftInput(v, 0);
    }

    private void hideKeyboard() {
        View f = getCurrentFocus();
        android.view.inputmethod.InputMethodManager im = getSystemService(android.view.inputmethod.InputMethodManager.class);
        if (f != null && im != null) { im.hideSoftInputFromWindow(f.getWindowToken(), 0); f.clearFocus(); }
    }

    /** A box that opens a picker: its value (or grey placeholder) and an icon on the right. */
    private TextView picker(LinearLayout box, int icon, Runnable open) {
        TextView v = text("", 16, TEXT, body(400));
        v.setSingleLine(true);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        box.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
        if (icon >= 0) box.addView(new LineIcon(this, icon, MUTED), new LinearLayout.LayoutParams(dp(20), dp(20)));
        box.setBackground(ripple(round(TILE, 14, PILL_LINE)));
        box.setClickable(true);
        box.setOnClickListener(x -> { hideKeyboard(); open.run(); });
        return v;
    }

    private void showValue(TextView v, String value, String placeholder) {
        boolean empty = value == null || value.isEmpty();
        v.setText(empty ? placeholder : value);
        v.setTextColor(empty ? FAINT : TEXT);
    }

    private int dialogTheme() {
        return darkNow ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert;
    }

    interface OnDay { void picked(long midnight); }
    interface OnPick { void picked(String value); }

    private void pickDay(long current, OnDay done) {
        java.util.Calendar k = java.util.Calendar.getInstance();
        if (current > 0) k.setTimeInMillis(current);
        new android.app.DatePickerDialog(this, dialogTheme(), (dp, y, m, d) -> {
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.clear();
            c.set(y, m, d, 0, 0, 0);
            done.picked(c.getTimeInMillis());
        }, k.get(java.util.Calendar.YEAR), k.get(java.util.Calendar.MONTH), k.get(java.util.Calendar.DAY_OF_MONTH)).show();
    }

    /**
     * A dropdown under the field: the fixed options, then ones typed before, the chosen one ticked,
     * and "Other…" to type a new one. Tap outside to close.
     */
    private void dropdown(View anchor, String title, List<String> fixed, List<String> used, String current, OnPick done) {
        List<String> options = new ArrayList<>(fixed);
        for (String u : used) if (!options.contains(u)) options.add(u);
        if (current != null && !current.isEmpty() && !options.contains(current)) options.add(current);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(6), dp(6), dp(6), dp(6));
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(list);
        int rows = options.size() + 1;
        int height = Math.min(rows * dp(48) + dp(12), (int) (getResources().getDisplayMetrics().heightPixels * 0.45));
        final android.widget.PopupWindow pw = new android.widget.PopupWindow(sv, anchor.getWidth(), height, true);
        for (String o : options) {
            boolean on = o.equals(current);
            LinearLayout row = hbox();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), 0, dp(12), 0);
            row.setBackground(ripple(round(on ? SELECTED : 0, 12, 0)));
            row.setClickable(true);
            TextView t = text(o, 16, on ? LINK : TEXT, body(on ? 600 : 400));
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            if (on) row.addView(new LineIcon(this, LineIcon.CHECK, LINK), new LinearLayout.LayoutParams(dp(18), dp(18)));
            row.setOnClickListener(v -> { pw.dismiss(); done.picked(o); });
            list.addView(row, new LinearLayout.LayoutParams(-1, dp(48)));
        }
        LinearLayout other = hbox();
        other.setGravity(Gravity.CENTER_VERTICAL);
        other.setPadding(dp(14), 0, dp(12), 0);
        other.setBackground(ripple(round(0, 12, 0)));
        other.setClickable(true);
        other.addView(text("Other…", 16, LINK, body(500)), new LinearLayout.LayoutParams(0, -2, 1));
        other.setOnClickListener(v -> { pw.dismiss(); askText(title, "Type a name", "", done); });
        list.addView(other, new LinearLayout.LayoutParams(-1, dp(48)));
        pw.setBackgroundDrawable(round(HERO, 16, HERO_LINE));
        pw.setElevation(dp(10));
        pw.setOutsideTouchable(true);
        pw.showAsDropDown(anchor, 0, dp(6));
    }

    /** A pop-up with one text box, for "Other…". */
    private void askText(String title, String hint, String initial, OnPick done) {
        Sheet sheet = new Sheet(title, null);
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        e.setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(32) });
        e.setSingleLine(true);
        e.setText(initial);
        e.setSelection(e.getText().length());
        e.setHint(hint);
        e.setHintTextColor(FAINT);
        e.setTextColor(TEXT);
        e.setTextSize(15);
        e.setBackground(round(PILL, 14, 0));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        sheet.content.addView(e, marginTop(-1, -2, 14));
        sheet.button("Cancel", 0, null).button("OK", 1, () -> {
            String t = e.getText().toString().trim();
            if (!t.isEmpty()) done.picked(t);
        }).show();
        e.requestFocus();
        if (sheet.dialog.getWindow() != null)
            sheet.dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
    }

    /** The main button, and a red Delete under it while editing. */
    private TextView[] formButtons(LinearLayout card, Runnable save, Runnable delete) {
        TextView btn = pillButton("", true);
        btn.setOnClickListener(v -> save.run());
        card.addView(btn, marginTop(-1, dp(54), 24));
        TextView del = text("", 14, RED_TEXT, body(600));
        del.setGravity(Gravity.CENTER);
        del.setBackground(ripple(round(RED_BG, 99, RED_LINE)));
        del.setClickable(true);
        del.setOnClickListener(v -> delete.run());
        card.addView(del, marginTop(-1, dp(46), 10));
        return new TextView[]{btn, del};
    }

    /** Card top: "New fill-up" or "Editing fill-up" with a Cancel link. */
    private TextView[] formHeader(LinearLayout card, Runnable cancel) {
        LinearLayout head = hbox();
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("", 16, TEXT, display(600));
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView c = text("Cancel", 14, LINK, body(600));
        c.setPadding(dp(10), dp(6), 0, dp(6));
        c.setClickable(true);
        c.setOnClickListener(v -> cancel.run());
        head.addView(c);
        card.addView(head);
        return new TextView[]{title, c};
    }

    private LinearLayout formCard(LinearLayout root) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(20));
        card.setBackground(round(HERO, 28, HERO_LINE));
        root.addView(card, marginTop(-1, -2, 14));
        return card;
    }

    /** Odometer now, in whole km (live from the bike, else the end of the last ride), or 0. */
    private int odoKmNow() {
        int t = BikeService.odoTenths > 0 ? BikeService.odoTenths : RideStore.lastOdo(this);
        return t > 0 ? Math.round(t / 10f) : 0;
    }

    // ---------- fuel ----------

    private final class FuelForm {
        final LinearLayout card;
        final TextView title, cancel, date, time, shed, paid, save, delete;
        final EditText litres, price;
        Records.Fuel editing;        // null: adding a new one
        long day;                    // midnight of the chosen day, 0 = none
        int minute = -1;             // minutes after midnight, -1 = no time
        String shedV = "", paidV = "";

        FuelForm(LinearLayout root) {
            card = formCard(root);
            TextView[] h = formHeader(card, this::reset);
            title = h[0]; cancel = h[1];

            LinearLayout db = fieldBox(), tb = fieldBox();
            date = picker(db, LineIcon.CALENDAR, () -> pickDay(day, d -> { day = d; show(); }));
            time = picker(tb, -1, () -> {
                int m = minute >= 0 ? minute : nowMinute();
                new android.app.TimePickerDialog(MainActivity.this, dialogTheme(),
                        (tp, hh, mm) -> { minute = hh * 60 + mm; show(); }, m / 60, m % 60, true).show();
            });
            time.setOnLongClickListener(v -> { minute = -1; show(); return true; });
            card.addView(labeled("DATE", true, db), marginTop(-1, -2, 18));
            card.addView(labeled("TIME", false, tb), marginTop(-1, -2, 18));

            LinearLayout sb = fieldBox();
            shed = picker(sb, LineIcon.CHEVRON_DOWN, () -> dropdown(sb, "Shed", SHEDS,
                    Records.used(MainActivity.this, com.disha.rides.RideDb.FUEL, "shed"), shedV, v -> { shedV = v; show(); }));
            card.addView(labeled("SHED", false, sb), marginTop(-1, -2, 18));

            LinearLayout lb = fieldBox(), pb = fieldBox();
            litres = field(lb, null, "12.5", "L", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            price = field(pb, "Rs.", "1500.00", null, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            card.addView(pair(labeled("AMOUNT", false, lb), labeled("PRICE", false, pb)), marginTop(-1, -2, 18));

            LinearLayout yb = fieldBox();
            paid = picker(yb, LineIcon.CHEVRON_DOWN, () -> dropdown(yb, "Paid by", PAY,
                    Records.paidBy(MainActivity.this), paidV, v -> { paidV = v; show(); }));
            card.addView(labeled("PAID BY", false, yb), marginTop(-1, -2, 18));

            TextView[] b = formButtons(card, this::save, this::delete);
            save = b[0]; delete = b[1];
            reset();
        }

        int nowMinute() {
            java.util.Calendar k = java.util.Calendar.getInstance();
            return k.get(java.util.Calendar.HOUR_OF_DAY) * 60 + k.get(java.util.Calendar.MINUTE);
        }

        /** A new fill-up: today, now, paid the way the last one was. */
        void reset() {
            editing = null;
            day = startOf(System.currentTimeMillis(), java.util.Calendar.DAY_OF_MONTH).getTimeInMillis();
            minute = nowMinute();
            shedV = "";
            List<Records.Fuel> last = Records.fuel(MainActivity.this);
            paidV = last.isEmpty() || last.get(0).paidBy.isEmpty() ? PAY.get(0) : last.get(0).paidBy;
            litres.setText("");
            price.setText("");
            hideKeyboard();
            show();
            refreshRecords();
        }

        void load(Records.Fuel f) {
            editing = f;
            day = startOf(f.timeMs, java.util.Calendar.DAY_OF_MONTH).getTimeInMillis();
            minute = f.hasTime ? (int) ((f.timeMs - day) / 60_000) : -1;
            shedV = f.shed;
            paidV = f.paidBy;
            litres.setText(f.litres > 0 ? num(f.litres) : "");
            price.setText(f.price > 0 ? String.format(Locale.ROOT, "%.2f", f.price) : "");
            hideKeyboard();
            show();
            refreshRecords();
        }

        void show() {
            boolean ed = editing != null;
            title.setText(ed ? "Editing fill-up" : "New fill-up");
            cancel.setVisibility(ed ? View.VISIBLE : View.GONE);
            showValue(date, day > 0 ? new java.text.SimpleDateFormat("EEE d MMM yyyy", Locale.ENGLISH).format(new java.util.Date(day)) : "", "Pick a date");
            showValue(time, minute >= 0 ? String.format(Locale.ROOT, "%02d:%02d", minute / 60, minute % 60) : "", "--:--");
            showValue(shed, shedV, "Select shed");
            showValue(paid, paidV, "Select");
            save.setText(ed ? "Edit fill-up" : "Save fill-up");
            delete.setText("Delete fill-up");
            delete.setVisibility(ed ? View.VISIBLE : View.GONE);
        }

        void save() {
            double l = parse(litres), p = parse(price);
            if (day <= 0) { toast("Pick the date"); return; }
            if (l == -2) { toast("The amount is not a number"); return; }
            if (p == -2) { toast("The price is not a number"); return; }
            if (l <= 0 && p <= 0) { toast("Enter the amount or the price"); return; }
            if (l > 50) { toast("That is more than the tank holds. Check the amount in litres."); return; }
            Records.Fuel f = editing != null ? editing : new Records.Fuel();
            f.hasTime = minute >= 0;
            f.timeMs = day + (f.hasTime ? minute * 60_000L : 0);
            f.shed = shedV;
            f.litres = Math.max(0, l);
            f.price = Math.max(0, p);
            f.paidBy = paidV;
            boolean was = editing != null;
            Records.save(MainActivity.this, f);
            BikeService.log("RECORDS fill-up " + (was ? "updated" : "saved"));
            toast(was ? "Fill-up updated" : "Fill-up saved");
            reset();
            if (tab == TAB_ANALYTICS) refreshAnalytics();
        }

        void delete() {
            if (editing == null) return;
            final long id = editing.id;
            confirmDelete("Delete this fill-up?", "It is removed from your records.", "Delete", () -> {
                Records.deleteFuel(MainActivity.this, id);
                BikeService.log("RECORDS fill-up deleted");
                toast("Fill-up deleted");
                reset();
            });
        }
    }

    // ---------- service ----------

    private final class ServiceForm {
        final LinearLayout card;
        final TextView title, cancel, date, paid, next, save, delete;
        final EditText odo, workshop, cost, notes, nextKm;
        final LineIcon nextClear;
        Records.Service editing;
        long day, nextDay;
        String paidV = "";

        ServiceForm(LinearLayout root) {
            card = formCard(root);
            TextView[] h = formHeader(card, this::reset);
            title = h[0]; cancel = h[1];

            LinearLayout db = fieldBox(), ob = fieldBox();
            date = picker(db, LineIcon.CALENDAR, () -> pickDay(day, d -> { day = d; show(); }));
            odo = field(ob, null, "12500", "km", InputType.TYPE_CLASS_NUMBER);
            card.addView(labeled("DATE", true, db), marginTop(-1, -2, 18));
            card.addView(labeled("ODOMETER", false, ob), marginTop(-1, -2, 18));

            LinearLayout wb = fieldBox();
            workshop = field(wb, null, "Workshop name", null, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            card.addView(labeled("WORKSHOP", false, wb), marginTop(-1, -2, 18));

            LinearLayout cb = fieldBox(), pb = fieldBox();
            cost = field(cb, "Rs.", "4500.00", null, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            paid = picker(pb, LineIcon.CHEVRON_DOWN, () -> dropdown(pb, "Paid by", PAY,
                    Records.paidBy(MainActivity.this), paidV, v -> { paidV = v; show(); }));
            card.addView(pair(labeled("COST", false, cb), labeled("PAID BY", false, pb)), marginTop(-1, -2, 18));

            // Next service: optional date and odometer. A reminder comes at 9 AM the day before, and once
            // when the odometer is KM_AHEAD km short (ServiceReminder). The x clears the date.
            LinearLayout nb = fieldBox();
            next = picker(nb, -1, () -> pickDay(nextDay > 0 ? nextDay : day, d -> { nextDay = d; show(); }));
            nextClear = new LineIcon(MainActivity.this, LineIcon.CALENDAR, MUTED);
            FrameLayout clr = new FrameLayout(MainActivity.this);
            clr.addView(nextClear, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
            clr.setOnClickListener(v -> {
                if (nextDay > 0) { nextDay = 0; show(); }
                else pickDay(day, d -> { nextDay = d; show(); });
            });
            nb.addView(clr, new LinearLayout.LayoutParams(dp(40), dp(40)));
            LinearLayout kb = fieldBox();
            nextKm = field(kb, null, "13000", "km", InputType.TYPE_CLASS_NUMBER);
            card.addView(labeled("NEXT SERVICE DATE", false, nb), marginTop(-1, -2, 18));
            card.addView(labeled("NEXT SERVICE ODOMETER", false, kb), marginTop(-1, -2, 18));
            card.addView(text("We'll remind you at 9 AM the day before, and when the odometer is "
                    + ServiceReminder.KM_AHEAD + " km from the next service.", 12, MUTED, body(400)), marginTop(-1, -2, 8));

            LinearLayout xb = fieldBox();
            xb.setGravity(Gravity.TOP);
            xb.setPadding(dp(16), dp(14), dp(14), dp(14));
            notes = field(xb, null, "Parts changed, what to check next time…", null,
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            notes.setGravity(Gravity.TOP);
            notes.setMinLines(3);
            LinearLayout xl = new LinearLayout(MainActivity.this);
            xl.setOrientation(LinearLayout.VERTICAL);
            xl.addView(formLabel("NOTES", false));
            xl.addView(xb, marginTop(-1, -2, 10));
            card.addView(xl, marginTop(-1, -2, 18));

            TextView[] b = formButtons(card, this::save, this::delete);
            save = b[0]; delete = b[1];
            reset();
        }

        /** A new service: today, the odometer now, paid the way the last one was. */
        void reset() {
            editing = null;
            day = startOf(System.currentTimeMillis(), java.util.Calendar.DAY_OF_MONTH).getTimeInMillis();
            nextDay = 0;
            Records.Service last = Records.latestService(MainActivity.this);
            paidV = last == null || last.paidBy.isEmpty() ? PAY.get(0) : last.paidBy;
            int o = odoKmNow();
            odo.setText(o > 0 ? String.valueOf(o) : "");
            workshop.setText(last == null ? "" : last.workshop);
            cost.setText("");
            nextKm.setText("");
            notes.setText("");
            hideKeyboard();
            show();
            refreshRecords();
        }

        void load(Records.Service s) {
            editing = s;
            day = startOf(s.timeMs, java.util.Calendar.DAY_OF_MONTH).getTimeInMillis();
            nextDay = s.nextMs;
            paidV = s.paidBy;
            odo.setText(s.odoKm > 0 ? String.valueOf(s.odoKm) : "");
            workshop.setText(s.workshop);
            cost.setText(s.cost > 0 ? String.format(Locale.ROOT, "%.2f", s.cost) : "");
            nextKm.setText(s.nextKm > 0 ? String.valueOf(s.nextKm) : "");
            notes.setText(s.notes);
            hideKeyboard();
            show();
            refreshRecords();
        }

        void show() {
            boolean ed = editing != null;
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("EEE d MMM yyyy", Locale.ENGLISH);
            title.setText(ed ? "Editing service" : "New service");
            cancel.setVisibility(ed ? View.VISIBLE : View.GONE);
            showValue(date, day > 0 ? f.format(new java.util.Date(day)) : "", "Pick a date");
            showValue(paid, paidV, "Select");
            showValue(next, nextDay > 0 ? f.format(new java.util.Date(nextDay)) : "", "No reminder");
            nextClear.setKind(nextDay > 0 ? LineIcon.CLOSE : LineIcon.CALENDAR);
            ((View) nextClear.getParent()).setContentDescription(nextDay > 0 ? "Clear next service date" : "Pick next service date");
            save.setText(ed ? "Edit service" : "Save service");
            delete.setText("Delete service");
            delete.setVisibility(ed ? View.VISIBLE : View.GONE);
        }

        void save() {
            double o = parse(odo), c = parse(cost), nk = parse(nextKm);
            if (day <= 0) { toast("Pick the date"); return; }
            if (o == -2) { toast("The odometer is not a number"); return; }
            if (c == -2) { toast("The cost is not a number"); return; }
            if (nextDay > 0 && nextDay <= day) { toast("The next service must be after this one"); return; }
            if (nk == -2) { toast("The next service odometer is not a number"); return; }
            if (nk > 0 && o > 0 && nk <= o) { toast("The next service odometer must be more than this one"); return; }
            Records.Service s = editing != null ? editing : new Records.Service();
            s.timeMs = day;
            s.odoKm = o > 0 ? (int) Math.round(o) : 0;
            s.workshop = workshop.getText().toString().trim();
            s.cost = Math.max(0, c);
            s.paidBy = paidV;
            s.nextMs = nextDay;
            s.nextKm = nk > 0 ? (int) Math.round(nk) : 0;
            s.notes = notes.getText().toString().trim();
            boolean was = editing != null;
            Records.save(MainActivity.this, s);
            BikeService.log("RECORDS service " + (was ? "updated" : "saved"));
            ServiceReminder.check(MainActivity.this);
            toast(was ? "Service updated" : "Service saved");
            reset();
            if (tab == TAB_ANALYTICS) refreshAnalytics();
        }

        void delete() {
            if (editing == null) return;
            final long id = editing.id;
            confirmDelete("Delete this service?", "It is removed from your records.", "Delete", () -> {
                Records.deleteService(MainActivity.this, id);
                BikeService.log("RECORDS service deleted");
                ServiceReminder.check(MainActivity.this);
                toast("Service deleted");
                reset();
            });
        }
    }

    // =====================================================================================
    // Logs
    // =====================================================================================

    private static final String[] FILTERS = {"All", "Bike data", "Maps", "Status"};
    private int logFilter = 0;
    private final List<TextView> filterChips = new ArrayList<>();
    private TextView logView;
    private ScrollView logScroll;
    private String lastLogKey = "";
    private int logIndent = -1;

    private void buildLog(LinearLayout root) {
        // Live lines of this run only. Saving, sharing and deleting are in Settings > Developer options.
        LinearLayout head = hbox();
        head.setGravity(Gravity.BOTTOM);
        root.addView(backButton("Back to settings", () -> showTab(TAB_SETTINGS)), new LinearLayout.LayoutParams(dp(44), dp(44)));
        head.addView(pageTitle(null, "Logs"), new LinearLayout.LayoutParams(0, -2, 1));
        TextView clear = text("Clear", 13, TEXT, body(600));
        clear.setGravity(Gravity.CENTER);
        clear.setPadding(dp(16), 0, dp(16), 0);
        clear.setBackground(ripple(round(PILL, 99, PILL_LINE)));
        clear.setClickable(true);
        clear.setContentDescription("Clear the screen");
        clear.setOnClickListener(v -> { BikeService.clearScreen(); updateLog(true); });
        head.addView(clear, new LinearLayout.LayoutParams(-2, dp(36)));
        root.addView(head);
        TextView note = text("Live, from when the app started. To save or share the log, use Export logs in Settings › Developer options.",
                12, MUTED, body(400));
        root.addView(note, marginTop(-1, -2, 8));

        LinearLayout chips = hbox();
        for (int i = 0; i < FILTERS.length; i++) {
            final int f = i;
            TextView c = text(FILTERS[i], 13, SUB, body(500));
            c.setGravity(Gravity.CENTER);
            c.setPadding(dp(14), 0, dp(14), 0);
            c.setClickable(true);
            c.setOnClickListener(v -> { logFilter = f; paintChips(); updateLog(true); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(34));
            if (i > 0) lp.setMargins(dp(8), 0, 0, 0);
            chips.addView(c, lp);
            filterChips.add(c);
        }
        paintChips();
        root.addView(chips, marginTop(-1, -2, 14));

        logView = text("", 11, TEXT2, Typeface.MONOSPACE);
        logView.setTextIsSelectable(true);
        logView.setLineSpacing(dp(2), 1f);
        logScroll = new ScrollView(this);
        logScroll.setPadding(dp(14), dp(12), dp(14), dp(12));
        logScroll.setClipToPadding(false);
        logScroll.setBackground(round(LOG_BG, 22, BAR_LINE));
        logScroll.setVerticalScrollBarEnabled(false);
        logScroll.addView(logView, new ViewGroup.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1);
        lp.setMargins(0, dp(14), 0, 0);
        root.addView(logScroll, lp);
    }

    private void paintChips() {
        for (int i = 0; i < filterChips.size(); i++) {
            boolean on = i == logFilter;
            TextView c = filterChips.get(i);
            c.setBackground(ripple(on ? round(TEXT, 99, 0) : round(0, 99, PILL_LINE)));
            c.setTextColor(on ? BG : TEXT);
            c.setTypeface(body(on ? 600 : 500));
        }
    }

    /**
     * Newest lines at the top, coloured by kind, decoded bike values under their raw frame. While
     * the user has scrolled down to read older lines, hold the text still (new lines would push it
     * around); updates resume once they are back at the top.
     */
    private void updateLog(boolean force) {
        if (logView == null) return;
        if (!force && logScroll.getScrollY() > dp(8)) return;
        List<String> lines = BikeService.logLines(400);
        String key = logFilter + ":" + lines.size() + ":" + (lines.isEmpty() ? "" : lines.get(lines.size() - 1));
        if (!force && key.equals(lastLogKey)) return;
        lastLogKey = key;
        if (logIndent < 0) {
            Paint pm = new Paint();
            pm.setTypeface(Typeface.MONOSPACE);
            pm.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
            logIndent = (int) pm.measureText("00:00:00  ");
        }
        SpannableStringBuilder out = new SpannableStringBuilder();
        for (int i = lines.size() - 1; i >= 0; i--) {
            String l = lines.get(i);
            String decoded = null;
            // A decoded "   = ..." line follows its raw frame: show the frame first, the meaning under it.
            if (l.length() > 9 && l.startsWith("   = ", 9) && i > 0 && lines.get(i - 1).startsWith("FROM BIKE ", 9)) {
                decoded = l.substring(14);
                l = lines.get(--i);
            }
            appendLogLine(out, l, decoded);
        }
        if (out.length() == 0) out.append(logFilter == 0 ? "The log is empty." : "No " + FILTERS[logFilter].toLowerCase(Locale.ROOT) + " lines yet.");
        logView.setText(out);
        if (force) logScroll.scrollTo(0, 0);
    }

    private void appendLogLine(SpannableStringBuilder out, String l, String decoded) {
        if (l.startsWith("---- ")) {
            if (logFilter != 0) return;
            int s = out.length();
            out.append(l.replace("-", "").trim()).append('\n');
            out.setSpan(new ForegroundColorSpan(FAINT), s, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return;
        }
        if (l.length() < 10 || l.charAt(2) != ':' || l.charAt(8) != ' ') {
            if (logFilter == 0) out.append(l).append('\n');
            return;
        }
        String time = l.substring(0, 8), msg = l.substring(9);
        String tag; int tagColor; String rest; int restColor = TEXT2; int kind;   // kind: 1 bike, 2 maps, 3 status, 0 other
        if (msg.startsWith("FROM BIKE ")) {
            rest = msg.substring(10);
            boolean nav = rest.contains("<- bike (re)started navigation mode");
            tag = "BIKE"; tagColor = nav ? PURPLE : LINK; kind = 1;
            if (nav) rest = "Navigation mode started on the cluster";
            else restColor = MUTED;
        } else if (msg.startsWith("   = ")) {
            tag = "BIKE"; tagColor = LINK; rest = msg.substring(5); kind = 1;
        } else if (msg.startsWith("TO BIKE ")) {
            tag = "SENT"; tagColor = PURPLE; rest = msg.substring(8); restColor = MUTED; kind = 1;
        } else if (msg.startsWith("SEND ")) {
            tag = "SENT"; tagColor = PURPLE; rest = msg.substring(5); kind = 2;
        } else if (msg.startsWith("MAPS ") || msg.startsWith("ICON ") || msg.contains("Google Maps") || msg.startsWith("Parsed ")) {
            tag = "MAPS"; tagColor = BLUE; rest = msg.startsWith("MAPS ") ? msg.substring(5) : msg; kind = 2;
        } else if (msg.startsWith("STATUS ")) {
            rest = msg.substring(7);
            tag = "STATUS"; tagColor = rest.startsWith("READY") ? OK : WARN; kind = 3;
        } else if (msg.startsWith("RIDE ")) {
            tag = "RIDE"; tagColor = OK; rest = msg.substring(5); kind = 0;
        } else if (msg.startsWith("GAP ") || msg.startsWith("GATT") || msg.startsWith("MTU ") || msg.startsWith("Auto-connect")
                || msg.startsWith("Service ") || msg.startsWith("  char ") || msg.startsWith("Using ") || msg.startsWith("Notifications")
                || msg.startsWith("Scan")) {
            tag = "LINK"; tagColor = MUTED; rest = msg; kind = 3;
        } else {
            tag = "APP"; tagColor = MUTED; rest = msg; kind = 0;
        }
        if (logFilter != 0 && logFilter != kind) return;

        int start = out.length();
        out.append(time).append("  ");
        out.setSpan(new ForegroundColorSpan(FAINT), start, start + time.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int t = out.length();
        out.append(tag).append(' ');
        out.setSpan(new ForegroundColorSpan(tagColor), t, t + tag.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int r = out.length();
        out.append(rest);
        out.setSpan(new ForegroundColorSpan(restColor), r, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        out.append('\n');
        out.setSpan(new LeadingMarginSpan.Standard(0, logIndent), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (decoded != null) {
            int d = out.length();
            out.append(decoded).append('\n');
            out.setSpan(new ForegroundColorSpan(TEXT2), d, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.setSpan(new LeadingMarginSpan.Standard(logIndent), d, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        int gap = out.length();
        out.append('\n');
        out.setSpan(new AbsoluteSizeSpan(5, true), gap, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    // =====================================================================================
    // Settings
    // =====================================================================================

    private TextView bikeTitle, bikeAddr, bikeBtn, setupSummary;

    // ---------- the bike's photo (Settings, bike card) ----------
    private static final int REQ_PHOTO = 40;
    private android.widget.ImageView bikePhotoImg;
    private LineIcon bikePhotoIcon;

    /**
     * The picture in the bike card: the rider's photo if they added one, else the bike icon on cobalt.
     * A camera badge in the corner says it can be changed. Tap: add a photo, or change / remove it.
     */
    private FrameLayout bikePhotoTile() {
        // The tile sits in the top-left of a slightly bigger box, so the badge can hang off its corner.
        FrameLayout box = new FrameLayout(this);
        FrameLayout f = new FrameLayout(this);
        f.setBackground(ripple(round(ACCENT, 20, 0)));
        f.setClickable(true);
        View.OnClickListener open = v -> {
            if (!BikePhoto.exists(this)) { pickBikePhoto(); return; }
            new Sheet("Bike photo", "Kept in the app, so it stays if you delete it from your gallery.")
                    .button("Remove", 2, () -> { BikePhoto.remove(this); showBikePhoto(); toast("Photo removed"); })
                    .button("Change", 1, this::pickBikePhoto)
                    .show();
        };
        f.setOnClickListener(open);
        box.addView(f, new FrameLayout.LayoutParams(dp(64), dp(64), Gravity.TOP | Gravity.START));
        bikePhotoIcon = new LineIcon(this, LineIcon.BIKE, ON_ACCENT);
        f.addView(bikePhotoIcon, new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
        bikePhotoImg = new android.widget.ImageView(this);
        bikePhotoImg.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        bikePhotoImg.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        // Rounded like the tile: clip the photo to its own rounded outline.
        bikePhotoImg.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(20));
            }
        });
        bikePhotoImg.setClipToOutline(true);
        f.addView(bikePhotoImg, new FrameLayout.LayoutParams(-1, -1));
        // Camera badge over the tile's bottom-right corner, half outside it, ringed in the card's colour.
        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(round(HERO, 99, 0));
        badge.setPadding(dp(3), dp(3), dp(3), dp(3));
        badge.setClickable(true);
        badge.setOnClickListener(open);
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout dot = new FrameLayout(this);
        dot.setBackground(round(TEXT, 99, 0));
        dot.addView(new LineIcon(this, LineIcon.CAMERA, BG), new FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER));
        badge.addView(dot, new FrameLayout.LayoutParams(-1, -1));
        box.addView(badge, new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.BOTTOM | Gravity.END));
        showBikePhoto();
        return box;
    }

    /** Loads the saved photo into the tile (off the main thread), or shows the bike icon if there is none. */
    private void showBikePhoto() {
        if (bikePhotoImg == null) return;
        boolean has = BikePhoto.exists(this);
        ((View) bikePhotoImg.getParent()).setContentDescription(has ? "Bike photo. Tap to change or remove it" : "Add a photo of your bike");
        if (!has) {
            bikePhotoImg.setImageDrawable(null);
            bikePhotoImg.setVisibility(View.GONE);
            bikePhotoIcon.setVisibility(View.VISIBLE);
            return;
        }
        final int px = dp(64);
        new Thread(() -> {
            final android.graphics.Bitmap b = BikePhoto.thumbnail(this, px);
            h.post(() -> {
                if (b == null) return;
                bikePhotoImg.setImageBitmap(b);
                bikePhotoImg.setVisibility(View.VISIBLE);
                bikePhotoIcon.setVisibility(View.GONE);
            });
        }, "bike-photo").start();
    }

    /** The system photo picker (no storage permission needed); older phones get the file picker for images. */
    private void pickBikePhoto() {
        Intent files = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                startActivityForResult(new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES), REQ_PHOTO);
                return;
            } catch (android.content.ActivityNotFoundException e) {
                // no photo picker on this phone: the file picker below
            }
        }
        openPicker(files, REQ_PHOTO);
    }

        private void bikePhotoChosen(android.net.Uri uri) {
        new Thread(() -> {
            String err = null;
            try {
                BikePhoto.save(this, uri);
                BikeService s = BikeService.instance;
                if (s != null && s.isReady()) {
                    android.graphics.Bitmap bmp = com.disha.bike.BikePhoto.thumbnail(this, 80);
                    if (bmp != null) s.sendWelcomeImage(bmp);
                }
            } catch (Exception | OutOfMemoryError e) {
                err = e.getMessage();
                BikeService.log("Bike photo not saved: " + e);
            }
            final boolean ok = err == null;
            h.post(() -> {
                showBikePhoto();
                toast(ok ? "Photo saved" : "Couldn't use that photo. Try another one.");
            });
        }, "bike-photo-save").start();
    }

    private LineIcon setupChevron;
    private LinearLayout setupGroup;
    private boolean setupOpenedByUser;

    private void showSetup(boolean open) {
        setupGroup.setVisibility(open ? View.VISIBLE : View.GONE);
        setupChevron.setRotation(open ? 90 : 0);
    }
    private CheckRow chkPerms, chkMaps, chkBattery;

    private void buildSettings(LinearLayout root, SharedPreferences p) {
        root.addView(pageTitle("Disha", "Settings"));

        // The bike: Change scans again; a long press lets you type the address
        LinearLayout bc = hbox();
        bc.setGravity(Gravity.CENTER_VERTICAL);
        bc.setPadding(dp(16), dp(16), dp(16), dp(16));
        bc.setBackground(round(HERO, 28, HERO_LINE));
        bc.addView(bikePhotoTile(), new LinearLayout.LayoutParams(dp(72), dp(72)));
        LinearLayout bt = new LinearLayout(this);
        bt.setOrientation(LinearLayout.VERTICAL);
        bt.setPadding(dp(14), 0, dp(8), 0);
        bikeTitle = text("", 16, TEXT, body(600));
        bt.addView(bikeTitle);
        bikeTitle.setOnLongClickListener(v -> { editName(); return true; });
        bikeAddr = text("", 12, MUTED, Typeface.MONOSPACE);
        bikeAddr.setPadding(0, dp(3), 0, 0);
        bt.addView(bikeAddr);
        bc.addView(bt, new LinearLayout.LayoutParams(0, -2, 1));
        bikeBtn = text("Change", 13, TEXT, body(600));
        bikeBtn.setGravity(Gravity.CENTER);
        bikeBtn.setPadding(dp(14), 0, dp(14), 0);
        bikeBtn.setBackground(ripple(round(PILL, 99, 0)));
        bikeBtn.setClickable(true);
        bikeBtn.setOnClickListener(v -> findBike());
        bc.addView(bikeBtn, new LinearLayout.LayoutParams(-2, dp(44)));
        bc.setOnLongClickListener(v -> { editAddress(); return true; });
        root.addView(bc, marginTop(-1, -2, 16));
        buildProfileSettings(root, p);


        root.addView(sectionLabel("RIDING"));
        LinearLayout riding = group(root);
        switchRow(riding, LineIcon.SEND, "Mirror navigation", "Send Google Maps turns to the cluster", "mirrorNav", on -> {
            BikeService s = BikeService.instance;
            if (!on && s != null) s.stopNav();
            BikeService.log("Mirror navigation " + (on ? "on" : "off"));
        });
        divider(riding);
        switchRow(riding, LineIcon.BIKE, "Ride mode", "Keep connecting, even after a phone restart", "rideMode",
                on -> BikeService.log("Ride mode " + (on ? "on" : "off")));

        root.addView(sectionLabel("ALERTS"));
        LinearLayout alerts = group(root);
        switchRow(alerts, LineIcon.OVERVIEW, "Speed alert", "Vibrate the phone when you reach this speed", "speedAlert", false,
                on -> BikeService.log("Speed alert " + (on ? "on" : "off")));
        stepperRow(alerts, "Alert at", "speedLimit", 80, 30, 150, 5, " km/h");
        divider(alerts);
        switchRow(alerts, LineIcon.OVERVIEW, "RPM alert (ECO)", "Vibrate when the revs reach this in ECO mode", "rpmAlert", false,
                on -> BikeService.log("RPM alert " + (on ? "on" : "off")));
        stepperRow(alerts, "Alert at", "rpmLimit", 5000, 3000, 9000, 250, " rpm");
        divider(alerts);
        switchRow(alerts, LineIcon.PHONE, "Calls on the cluster", "Show who is calling on the bike's display", "callAlert", true,
                on -> {
                    BikeService.log("Calls on the cluster " + (on ? "on" : "off"));
                    BikeService s = BikeService.instance;
                    if (!on && s != null) s.stopCaller();
                });
                divider(alerts);
       
        switchRow(alerts, LineIcon.SEND, "WhatsApp on the cluster", "Show WhatsApp messages on the bike's display", "whatsappAlert", true,
                on -> BikeService.log("WhatsApp alerts " + (on ? "on" : "off")));
        divider(alerts);
        switchRow(alerts, LineIcon.OVERVIEW, "Music on the cluster", "Show playing track title and artist on the display", "musicAlert", true,
                on -> BikeService.log("Music info " + (on ? "on" : "off")));
        divider(alerts);
        switchRow(alerts, LineIcon.FUEL, "Low fuel warning", "Notify when the fuel gauge drops to this level", "fuelAlert", true,
                on -> BikeService.log("Low fuel warning " + (on ? "on" : "off")));
        stepperRow(alerts, "Warn at", "fuelLevel", 1, 1, 4, 1, null);

        root.addView(sectionLabel("APPEARANCE"));
        buildTheme(group(root));

        // Setup folds away: tap its heading. Closed when all is set, open when something needs fixing.
        LinearLayout sh = hbox();
        sh.setGravity(Gravity.CENTER_VERTICAL);
        sh.setPadding(dp(4), dp(22), dp(4), dp(10));
        sh.setClickable(true);
        sh.addView(caps("SETUP"), new LinearLayout.LayoutParams(0, -2, 1));
        setupSummary = text("", 12, OK, body(600));
        sh.addView(setupSummary);
        setupChevron = new LineIcon(this, LineIcon.CHEVRON, MUTED);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(16), dp(16));
        cl.setMargins(dp(6), 0, 0, 0);
        sh.addView(setupChevron, cl);
        root.addView(sh);
        LinearLayout setup = group(root);
        setupGroup = setup;
        sh.setOnClickListener(v -> { setupOpenedByUser = true; showSetup(setup.getVisibility() != View.VISIBLE); });
        chkPerms = new CheckRow(setup, "Bluetooth & notifications", "Lets the app talk to the bike", this::askPermissions);
        divider(setup);
        chkMaps = new CheckRow(setup, "Read Google Maps", "Needed to see the turn arrows",
                () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        divider(setup);
        chkBattery = new CheckRow(setup, "Run with screen off", "Stops the phone pausing navigation", this::keepRunning);
        divider(setup);
actionRow(setup, LineIcon.INFO, "Notification access",
        hasNotificationAccess() ? "Enabled" : "Tap to allow music & alerts",
        false, this::requestNotificationAccess);
        buildDeveloper(root);
        buildData(root);
        buildAbout(root);

        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1));
        buildFooter(root);
        updateSettings();
    }
        private TextView profileNameValue;

        private void buildProfileSettings(LinearLayout root, SharedPreferences p) {
        root.addView(sectionLabel("PROFILE & WELCOME"));
        LinearLayout g = group(root);

        // Rider name (auto-sent to cluster via BikeService.sendProfileName)
        LinearLayout nameRow = hbox();
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        nameRow.setPadding(dp(16), dp(13), dp(16), dp(13));
        nameRow.setBackground(ripple(round(0, 22, 0)));
        nameRow.setClickable(true);
        nameRow.addView(iconTile(LineIcon.INFO, 40, 12, SELECTED, TEXT));
        LinearLayout nt = new LinearLayout(this);
        nt.setOrientation(LinearLayout.VERTICAL);
        nt.setPadding(dp(12), 0, dp(10), 0);
        nt.addView(text("Welcome name", 14, TEXT, body(600)));
        profileNameValue = text(p.getString("profileName", "Mavitha"), 12, MUTED, body(400));
        profileNameValue.setPadding(0, dp(2), 0, 0);
        nt.addView(profileNameValue);
        nameRow.addView(nt, new LinearLayout.LayoutParams(0, -2, 1));
        nameRow.addView(new LineIcon(this, LineIcon.CHEVRON, FAINT), new LinearLayout.LayoutParams(dp(18), dp(18)));
        nameRow.setOnClickListener(v -> askText("Welcome name", "Name shown on the cluster",
                p.getString("profileName", "Mavitha"), val -> {
                    p.edit().putString("profileName", val).apply();
                    profileNameValue.setText(val);
                    BikeService.log("Welcome name set to " + val);
                    BikeService s = BikeService.instance;
                    if (s != null && s.isReady()) {
                        s.sendProfileName(val);
                        toast("Saved & sent to cluster");
                    } else {
                        toast("Saved");
                    }
                }));
        g.addView(nameRow);
        divider(g);

        // Welcome image picker (reuses your existing BikePhoto storage and auto-uploads)
        actionRow(g, LineIcon.CAMERA, "Welcome image", "Pick a photo to use for your profile", false, this::pickBikePhoto);
        
    }
    


    /**
     * Developer options: a switch, and a tap on the row unfolds the log tools under it. Both it and
     * Save logs to a file are on by default. Off greys out (and stops) everything inside; turning
     * only Save logs off just stops writing the file.
     */
    private void buildDeveloper(LinearLayout root) {
        final SharedPreferences p = BikeService.prefs(this);
        root.addView(sectionLabel("DEVELOPER"));
        LinearLayout g = group(root);

        LinearLayout head = hbox();
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(16), dp(13), dp(16), dp(13));
        head.setBackground(ripple(round(0, 22, 0)));
        head.setClickable(true);
        head.addView(iconTile(LineIcon.CODE, 40, 12, SELECTED, TEXT));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(10), 0);
        texts.addView(text("Developer options", 14, TEXT, body(600)));
        TextView st = text("Log tools for reporting problems", 12, MUTED, body(400));
        st.setPadding(0, dp(2), 0, 0);
        texts.addView(st);
        head.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        final LineIcon chev = new LineIcon(this, LineIcon.CHEVRON, MUTED);
        LinearLayout.LayoutParams chl = new LinearLayout.LayoutParams(dp(16), dp(16));
        chl.setMargins(0, 0, dp(12), 0);
        head.addView(chev, chl);
        final Toggle dev = new Toggle(p.getBoolean("devOptions", true));
        dev.setContentDescription("Developer options");
        head.addView(dev, new LinearLayout.LayoutParams(dp(50), dp(30)));
        g.addView(head);

        final LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setVisibility(View.GONE);
        g.addView(inner);
        divider(inner);
        final LinearLayout openLogs = actionRow(inner, LineIcon.LOG, "Open logs",
                "See the live log of this run", false, () -> showTab(TAB_LOG));
        divider(inner);
        final LinearLayout save = switchRow(inner, LineIcon.LOG, "Save logs to a file",
                "One file per day, the last " + BikeService.KEEP_DAYS + " days are kept", "saveLogs", this::logSavingChanged);
        divider(inner);
        final LinearLayout export = actionRow(inner, LineIcon.SHARE, "Export logs",
                "Zip the saved log files and share them", false, this::shareLog);
        divider(inner);
        final LinearLayout delete = actionRow(inner, LineIcon.TRASH, "Delete logs",
                "Remove all saved log files from this phone", true,
                () -> confirmDelete("Delete the logs?",
                        "Deletes the saved log files and clears the live log. Export them first if you still need them.",
                        "Delete", this::deleteLogs));

        final Runnable paint = () -> {
            for (View v : new View[]{openLogs, save, export, delete}) setEnabledAll(v, dev.on);
        };
        final Runnable fold = () -> {
            boolean open = inner.getVisibility() != View.VISIBLE;
            inner.setVisibility(open ? View.VISIBLE : View.GONE);
            chev.setRotation(open ? 90 : 0);
        };
        head.setOnClickListener(v -> fold.run());
        dev.setOnClickListener(v -> {
            dev.set(!dev.on);
            p.edit().putBoolean("devOptions", dev.on).apply();
            if (dev.on && inner.getVisibility() != View.VISIBLE) fold.run();
            paint.run();
            logSavingChanged(dev.on);
        });
        paint.run();
    }

    // ---------- your data: backup, restore, export, delete ----------

    private static final int REQ_BACKUP_FILE = 20, REQ_BACKUP_ON = 21, REQ_RESTORE = 22, REQ_CSV = 30;   // REQ_CSV + what
    private TextView backupStatus, backupTime, backupName, backupWhere, backupPick;
    private Toggle backupToggle;

    private void buildData(LinearLayout root) {
        final SharedPreferences p = BikeService.prefs(this);
        root.addView(sectionLabel("YOUR DATA"));
        TextView note = text("Everything stays on this phone, unless you save a backup. Auto backup writes a copy to your backup file every day.",
                13, MUTED, body(400));
        note.setLineSpacing(0, 1.2f);
        note.setPadding(dp(4), 0, dp(4), dp(12));
        root.addView(note);
        LinearLayout g = group(root);

        // Auto backup: when, and on or off
        LinearLayout auto = hbox();
        auto.setGravity(Gravity.CENTER_VERTICAL);
        auto.setPadding(dp(16), dp(13), dp(16), dp(13));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(0, 0, dp(10), 0);
        texts.addView(text("Auto backup", 14, TEXT, body(600)));
        backupStatus = text("", 12, MUTED, body(400));
        backupStatus.setPadding(0, dp(2), 0, 0);
        texts.addView(backupStatus);
        auto.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout box = fieldBox();
        box.setPadding(dp(12), 0, dp(10), 0);
        backupTime = text("", 14, TEXT, body(500));
        backupTime.setSingleLine(true);
        backupTime.setPadding(0, 0, dp(8), 0);
        box.addView(backupTime);
        box.addView(new LineIcon(this, LineIcon.CLOCK, MUTED), new LinearLayout.LayoutParams(dp(18), dp(18)));
        box.setBackground(ripple(round(TILE, 14, PILL_LINE)));
        box.setClickable(true);
        box.setOnClickListener(v -> {
            int m = p.getInt(AutoBackup.MINUTE, AutoBackup.DEFAULT_MINUTE);
            new android.app.TimePickerDialog(this, dialogTheme(), (tp, hh, mm) -> {
                // SINCE: a time already past today means tomorrow, not right now.
                p.edit().putInt(AutoBackup.MINUTE, hh * 60 + mm).putLong(AutoBackup.SINCE, System.currentTimeMillis()).apply();
                showBackup();
                checkBackup();
            }, m / 60, m % 60, android.text.format.DateFormat.is24HourFormat(this)).show();
        });
        auto.addView(box, new LinearLayout.LayoutParams(-2, dp(44)));
        backupToggle = new Toggle(p.getBoolean(AutoBackup.ON, false));
        backupToggle.setContentDescription("Auto backup");
        backupToggle.setOnClickListener(v -> {
            if (backupToggle.on) {
                p.edit().putBoolean(AutoBackup.ON, false).apply();
                BikeService.log("Auto backup off");
                checkBackup();
            } else if (p.getString(AutoBackup.URI, "").isEmpty()) {
                chooseBackupFile(REQ_BACKUP_ON);
                return;
            } else autoBackupOn();
            showBackup();
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(dp(50), dp(30));
        tl.setMargins(dp(12), 0, 0, 0);
        auto.addView(backupToggle, tl);
        g.addView(auto);
        divider(g);

        // The file
        LinearLayout file = hbox();
        file.setGravity(Gravity.CENTER_VERTICAL);
        file.setPadding(dp(16), dp(13), dp(16), dp(13));
        LinearLayout ft = new LinearLayout(this);
        ft.setOrientation(LinearLayout.VERTICAL);
        ft.setPadding(0, 0, dp(10), 0);
        backupName = text("", 14, TEXT, body(600));
        ft.addView(backupName);
        backupWhere = text("", 12, MUTED, body(400));
        backupWhere.setPadding(0, dp(2), 0, 0);
        ft.addView(backupWhere);
        file.addView(ft, new LinearLayout.LayoutParams(0, -2, 1));
        backupPick = text("", 14, LINK, body(600));
        file.addView(backupPick);
        file.setBackground(ripple(round(0, 0, 0)));
        file.setClickable(true);
        file.setOnClickListener(v -> chooseBackupFile(REQ_BACKUP_FILE));
        g.addView(file);
        divider(g);

        TextView now = text("Back up now", 14, LINK, body(600));
        now.setPadding(dp(16), dp(16), dp(16), dp(16));
        now.setBackground(ripple(round(0, 22, 0)));
        now.setClickable(true);
        now.setOnClickListener(v -> {
            if (p.getString(AutoBackup.URI, "").isEmpty()) chooseBackupFile(REQ_BACKUP_FILE);
            else backupNow();
        });
        g.addView(now, new LinearLayout.LayoutParams(-1, -2));

        TextView restore = pillButton("Restore from backup", false);
        restore.setTextSize(15);
        restore.setOnClickListener(v -> openPicker(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_RESTORE));
        root.addView(restore, marginTop(-1, dp(52), 12));
        TextView csv = pillButton("Export as CSV", false);
        csv.setTextSize(15);
        csv.setOnClickListener(v -> chooseCsv());
        root.addView(csv, marginTop(-1, dp(52), 10));
        TextView rides = outlineButton("Clear ride history", TEXT2, PILL_LINE);
        rides.setOnClickListener(v -> confirmDelete("Delete all rides?",
                "The ride history is removed from this phone.", "Delete",
                () -> { RideStore.clear(this); refreshRides(); refreshAnalytics(); toast("Rides deleted"); }));
        root.addView(rides, marginTop(-1, dp(52), 10));
        TextView all = outlineButton("Delete all data", RED_TEXT, RED_LINE);
        all.setOnClickListener(v -> deleteAllData());
        root.addView(all, marginTop(-1, dp(52), 10));
    }

    private TextView outlineButton(String s, int color, int line) {
        TextView b = text(s, 15, color, body(600));
        b.setGravity(Gravity.CENTER);
        b.setBackground(ripple(round(0, 99, line)));
        b.setClickable(true);
        return b;
    }

    private void showBackup() {
        if (backupStatus == null) return;
        SharedPreferences p = BikeService.prefs(this);
        boolean file = !p.getString(AutoBackup.URI, "").isEmpty();
        long at = p.getLong(AutoBackup.AT, 0);
        String error = p.getString(AutoBackup.ERROR, "");
        backupStatus.setText(!error.isEmpty() ? error : at > 0 ? "Last backup:\n" + whenText(at) : "No backup yet");
        backupStatus.setTextColor(error.isEmpty() ? MUTED : WARN);
        int m = p.getInt(AutoBackup.MINUTE, AutoBackup.DEFAULT_MINUTE);
        java.util.Calendar k = startOf(System.currentTimeMillis(), java.util.Calendar.DAY_OF_MONTH);
        k.set(java.util.Calendar.HOUR_OF_DAY, m / 60);
        k.set(java.util.Calendar.MINUTE, m % 60);
        backupTime.setText(clock(k.getTimeInMillis()));
        backupToggle.set(p.getBoolean(AutoBackup.ON, false) && file);
        backupName.setText(file ? p.getString(AutoBackup.NAME, "Backup file") : "No backup file");
        String where = p.getString(AutoBackup.WHERE, "");
        backupWhere.setText(!file ? "Choose where to save it" : where);
        backupWhere.setVisibility(file && where.isEmpty() ? View.GONE : View.VISIBLE);
        backupPick.setText(file ? "Change" : "Choose");
    }

    /** "11:00 PM" or "23:00", as the phone's clock is set. */
    private String clock(long ms) {
        return new java.text.SimpleDateFormat(android.text.format.DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm a",
                Locale.ENGLISH).format(new java.util.Date(ms));
    }

    /** "Today, 11:00 PM", "Yesterday, 11:00 PM", "24 Nov 2026, 11:00 PM" */
    private String whenText(long ms) {
        java.util.Calendar d = startOf(System.currentTimeMillis(), java.util.Calendar.DAY_OF_MONTH);
        long day = startOf(ms, java.util.Calendar.DAY_OF_MONTH).getTimeInMillis();
        String name = new java.text.SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(new java.util.Date(ms));
        if (day == d.getTimeInMillis()) name = "Today";
        d.add(java.util.Calendar.DAY_OF_MONTH, -1);
        if (day == d.getTimeInMillis()) name = "Yesterday";
        return name + ", " + clock(ms);
    }

    private void openPicker(Intent i, int req) {
        try {
            startActivityForResult(i, req);
        } catch (android.content.ActivityNotFoundException e) {
            toast("This phone has no file picker");
        }
    }

    private void chooseBackupFile(int req) {
        openPicker(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json").putExtra(Intent.EXTRA_TITLE, "Disha backup.json"), req);
    }

    private void autoBackupOn() {
        BikeService.prefs(this).edit().putBoolean(AutoBackup.ON, true)
                .putLong(AutoBackup.SINCE, System.currentTimeMillis()).apply();
        BikeService.log("Auto backup on");
        checkBackup();
    }

    /** Sets the daily alarm and makes a backup that was missed. */
    private void checkBackup() {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> { AutoBackup.check(app); h.post(this::showBackup); }, "backup").start();
    }

    private void backupNow() {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            String error = AutoBackup.run(app);
            h.post(() -> { showBackup(); toast(error == null ? "Backup saved" : error); });
        }, "backup").start();
    }

    /** The new backup file: keep access to it over restarts, and write the first backup. */
    private void backupFileChosen(android.net.Uri uri, boolean turnOn) {
        SharedPreferences p = BikeService.prefs(this);
        int rw = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
        try {
            getContentResolver().takePersistableUriPermission(uri, rw);
        } catch (SecurityException e) {
            toast("Disha cannot keep access to that place. Choose another.");
            return;
        }
        String old = p.getString(AutoBackup.URI, "");
        if (!old.isEmpty() && !old.equals(uri.toString())) {
            try { getContentResolver().releasePersistableUriPermission(android.net.Uri.parse(old), rw); }
            catch (SecurityException ignored) { }
        }
        String name = "Disha backup.json";
        try (android.database.Cursor k = getContentResolver().query(uri,
                new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (k != null && k.moveToFirst() && k.getString(0) != null) name = k.getString(0);
        } catch (RuntimeException ignored) { }
        // "primary:Documents/Disha/Disha backup.json" -> "Documents/Disha"; other providers have opaque ids.
        String where = "";
        if ("com.android.externalstorage.documents".equals(uri.getAuthority())) {
            String id = String.valueOf(uri.getLastPathSegment());
            int colon = id.indexOf(':'), slash = id.lastIndexOf('/');
            where = slash > colon ? id.substring(colon + 1, slash) : "Phone storage";
        }
        p.edit().putString(AutoBackup.URI, uri.toString()).putString(AutoBackup.NAME, name)
                .putString(AutoBackup.WHERE, where).remove(AutoBackup.ERROR).remove(AutoBackup.AT).apply();
        if (turnOn) autoBackupOn();
        showBackup();
        backupNow();
    }

    private void restoreChosen(android.net.Uri uri) {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            Backup.File f = null;
            String error = null;
            try (java.io.InputStream in = app.getContentResolver().openInputStream(uri)) {
                if (in == null) throw new java.io.IOException("Could not open the file");
                f = Backup.read(in);
            } catch (java.io.FileNotFoundException | RuntimeException e) {
                error = "Could not open the file";
            } catch (java.io.IOException e) {
                error = e.getMessage() == null ? "Could not read the file" : e.getMessage();
            }
            final Backup.File backup = f;
            final String problem = error;
            h.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (backup == null) { toast(problem); return; }
                new Sheet("Restore this backup?", (backup.time > 0 ? "From " + whenText(backup.time) + ": " : "It has ")
                        + backup.counts + ".\n\nIt replaces what is on this phone now: " + Backup.counts(this)
                        + ". Your settings are restored too.")
                        .button("Cancel", 0, null).button("Restore", 2, () -> restore(backup)).show();
            });
        }, "restore").start();
    }

    private void restore(Backup.File f) {
        try {
            Backup.restore(this, f);
        } catch (RuntimeException e) {
            BikeService.log("BACKUP restore failed: " + e.getClass().getSimpleName());
            toast("This backup is damaged. Nothing was changed.");
            return;
        }
        logSavingChanged(true);
        dataReplaced("Backup restored");
    }

    /** Everything on screen (lists, forms being edited, settings) is out of date: build it again. */
    private void dataReplaced(String message) {
        ServiceReminder.check(this);
        toast(message);
        ridePage = 0;
        rideFrom = rideTo = 0;
        recreate();
    }

    private void chooseCsv() {
        Backup.Counts n = Backup.counts(this);
        if (n.none()) { toast("Nothing to export yet"); return; }
        Sheet sheet = new Sheet("Export as CSV", "A table for Excel or Google Sheets. Choose what to export.");
        String[] names = {"Rides", "Fill-ups", "Services"};
        int[] counts = {n.rides, n.fuel, n.services};
        for (int i = 0; i < names.length; i++) {
            final int what = i;
            TextView b = pillButton(names[i] + " (" + counts[i] + ")", false);
            b.setTextSize(15);
            b.setOnClickListener(v -> {
                sheet.dialog.dismiss();
                openPicker(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("text/csv").putExtra(Intent.EXTRA_TITLE, CsvExport.fileName(what)), REQ_CSV + what);
            });
            setEnabledAll(b, counts[i] > 0);
            sheet.content.addView(b, marginTop(-1, dp(48), i == 0 ? 16 : 10));
        }
        sheet.button("Cancel", 0, null).show();
    }

    private void csvChosen(android.net.Uri uri, int what) {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            String done = "Exported";
            try (java.io.OutputStream o = app.getContentResolver().openOutputStream(uri, "wt")) {
                if (o == null) throw new java.io.IOException();
                o.write(CsvExport.make(app, what));
            } catch (java.io.IOException | RuntimeException e) {
                BikeService.log("CSV export failed: " + e.getClass().getSimpleName());
                done = "Could not write the file";
            }
            final String message = done;
            h.post(() -> toast(message));
        }, "csv").start();
    }

    private void deleteAllData() {
        Backup.Counts n = Backup.counts(this);
        if (n.none()) { toast("There is nothing to delete"); return; }
        boolean auto = BikeService.prefs(this).getBoolean(AutoBackup.ON, false);
        confirmDelete("Delete all data?", "Deletes " + n + " from this phone. Your bike and settings stay."
                + (auto ? " Your backup file is kept, and auto backup is turned off so it is not overwritten." : ""), "Delete", () -> {
            BikeService.prefs(this).edit().putBoolean(AutoBackup.ON, false).apply();
            Backup.deleteAll(this);
            // A ride left open by a closed app would come back as a finished one.
            if (BikeService.instance == null) RideStore.saveActive(this, null);
            dataReplaced("All data deleted");
        });
    }

    /** After either log switch: start or stop the file, logging the change into it while it is open. */
    private void logSavingChanged(boolean on) {
        SharedPreferences p = BikeService.prefs(this);
        String what = "Developer options " + (p.getBoolean("devOptions", true) ? "on" : "off")
                + ", save logs to a file " + (p.getBoolean("saveLogs", true) ? "on" : "off");
        boolean save = BikeService.saveLogsWanted(this);
        if (save) { BikeService.setSaveToFile(true); BikeService.log(what); }
        else { BikeService.log(what); BikeService.setSaveToFile(false); }
    }

    /** A settings row that does something when tapped (red for deleting). */
    private LinearLayout actionRow(LinearLayout g, int icon, String title, String sub, boolean danger, Runnable action) {
        LinearLayout row = hbox();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(13), dp(16), dp(13));
        row.setBackground(ripple(round(0, 22, 0)));
        row.setClickable(true);
        row.addView(iconTile(icon, 36, 12, danger ? RED_BG : SELECTED, danger ? RED_TEXT : TEXT));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(10), 0);
        texts.addView(text(title, 14, danger ? RED_TEXT : TEXT, body(600)));
        TextView st = text(sub, 12, MUTED, body(400));
        st.setPadding(0, dp(2), 0, 0);
        texts.addView(st);
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(new LineIcon(this, LineIcon.CHEVRON, FAINT), new LinearLayout.LayoutParams(dp(18), dp(18)));
        row.setOnClickListener(v -> action.run());
        g.addView(row);
        return row;
    }

    /** Greys out a row and everything in it, and stops it taking taps. */
    private void setEnabledAll(View v, boolean on) {
        v.setAlpha(on ? 1f : 0.4f);
        enable(v, on);
    }

    private static void enable(View v, boolean on) {
        v.setEnabled(on);
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) enable(vg.getChildAt(i), on);
        }
    }

    /** System | Light | Dark | Auto as cards with a small picture of the app in each, and a line on what it does. */
    private void buildTheme(LinearLayout g) {
        final SharedPreferences p = BikeService.prefs(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(12), dp(12), dp(14));
        LinearLayout cards = hbox();
        final TextView note = text("", 13, SUB, body(400));
        // Shown in this order; each is THEMES[at[i]].
        final int[] at = {2, 1, 0, 3};
        final String[] names = {"System", "Light", "Dark", "Auto"};
        final String[] notes = {
                "Follows your phone's dark mode setting.",
                "Always light.",
                "Always dark, like the cluster at night.",
                "Light from 6 AM to 6 PM, dark at night, like the cluster."};
        final List<LinearLayout> opts = new ArrayList<>();
        final List<TextView> labels = new ArrayList<>();
        final Runnable paint = () -> {
            String cur = p.getString("theme", "dark");
            for (int i = 0; i < opts.size(); i++) {
                boolean on = THEMES[at[i]].equals(cur);
                // Chosen: a thick cobalt ring; the others a hairline.
                GradientDrawable ring = round(TILE, 18, 0);
                ring.setStroke(dp(on ? 2 : 1), on ? GAUGE : PILL_LINE);
                opts.get(i).setBackground(ripple(ring));
                opts.get(i).setSelected(on);
                labels.get(i).setTextColor(on ? TEXT : SUB);
                labels.get(i).setTypeface(body(on ? 600 : 500));
                if (on) note.setText(notes[i]);
            }
        };
        for (int i = 0; i < names.length; i++) {
            final int idx = at[i];
            LinearLayout o = new LinearLayout(this);
            o.setOrientation(LinearLayout.VERTICAL);
            o.setGravity(Gravity.CENTER_HORIZONTAL);
            o.setPadding(dp(6), dp(6), dp(6), dp(8));
            o.setClickable(true);
            o.setContentDescription(names[i] + " theme");
            o.addView(new ThemePreview(idx), new LinearLayout.LayoutParams(-1, dp(56)));
            TextView l = text(names[i], 13, SUB, body(500));
            l.setPadding(0, dp(8), 0, 0);
            l.setGravity(Gravity.CENTER_HORIZONTAL);
            l.setSingleLine(true);
            o.addView(l, new LinearLayout.LayoutParams(-1, -2));
            o.setOnClickListener(v -> {
                p.edit().putString("theme", THEMES[idx]).apply();
                BikeService.log("Theme set to " + THEMES[idx]);
                if (wantDark() != darkNow) recreate();
                else paint.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) lp.setMargins(dp(8), 0, 0, 0);
            cards.addView(o, lp);
            opts.add(o);
            labels.add(l);
        }
        paint.run();
        box.addView(cards);
        note.setPadding(dp(4), dp(12), 0, 0);
        box.addView(note);
        g.addView(box);
    }

    /**
     * A tiny picture of the app in one theme: a page with two cards of grey lines and a cobalt dot.
     * System is split left (light) and right (dark); Auto top (day, light) and bottom (night, dark).
     */
    private final class ThemePreview extends View {
        private final int theme;   // index into THEMES
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF r = new android.graphics.RectF();
        private final android.graphics.Path clip = new android.graphics.Path();

        ThemePreview(int theme) {
            super(MainActivity.this);
            this.theme = theme;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), rad = dp(10);
            clip.reset();
            r.set(0, 0, w, h);
            clip.addRoundRect(r, rad, rad, android.graphics.Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            String t = THEMES[theme];
            if ("system".equals(t)) {
                page(c, true, 0, 0, w / 2, h, w, h);
                page(c, false, w / 2, 0, w, h, w, h);
            } else if ("auto".equals(t)) {
                page(c, true, 0, 0, w, h / 2, w, h);
                page(c, false, 0, h / 2, w, h, w, h);
            } else page(c, "light".equals(t), 0, 0, w, h, w, h);
            c.restore();
        }

        /** The whole picture in one theme, shown only inside (l, t, rr, b). */
        private void page(Canvas c, boolean light, float l, float t, float rr, float b, float w, float h) {
            int bg = light ? 0xFFF2F1EE : 0xFF131416, card = light ? 0xFFFFFFFF : 0xFF1D1F23,
                    line = light ? 0xFFD0CCC5 : 0xFF34383E, strong = light ? 0xFF9A9EA6 : 0xFF4E535B;
            c.save();
            c.clipRect(l, t, rr, b);
            c.drawColor(bg);
            float pad = dp(6), gap = dp(5), cw = (w - 2 * pad - gap) / 2, ch = h - 2 * pad, cr = dp(5);
            for (int k = 0; k < 2; k++) {
                float x = pad + k * (cw + gap);
                paint.setColor(card);
                r.set(x, pad, x + cw, pad + ch);
                c.drawRoundRect(r, cr, cr, paint);
                float lx = x + dp(5), ly = pad + dp(7), lh = dp(4);
                paint.setColor(strong);
                r.set(lx, ly, lx + cw * 0.55f, ly + lh);
                c.drawRoundRect(r, lh / 2, lh / 2, paint);
                paint.setColor(line);
                r.set(lx, ly + dp(8), lx + cw * 0.75f, ly + dp(8) + lh);
                c.drawRoundRect(r, lh / 2, lh / 2, paint);
                r.set(lx, ly + dp(16), lx + cw * 0.4f, ly + dp(16) + lh);
                c.drawRoundRect(r, lh / 2, lh / 2, paint);
            }
            paint.setColor(light ? 0xFF2F55D4 : 0xFF7C9CFF);
            c.drawCircle(pad + cw - dp(7), pad + ch - dp(7), dp(7) / 2f, paint);
            c.restore();
        }
    }

    private void updateSettings() {
        if (bikeTitle == null) return;
        String mac = BikeService.prefs(this).getString("mac", "");
        bikeTitle.setText(mac.isEmpty() ? "No bike yet" : bikeName());
        bikeAddr.setText(mac.isEmpty() ? "Find it with Bluetooth" : mac);
        bikeBtn.setText(mac.isEmpty() ? "Find" : "Change");
        showBackup();
    }

    /** The name the rider gave the bike, or the model name. */
    private String bikeName() {
        String n = BikeService.prefs(this).getString("bikeLabel", "").trim();
        return n.isEmpty() ? BIKE_MODEL : n;
    }

    /** Small headings over page titles that show the bike's name; renaming updates them. */
    private final java.util.ArrayList<TextView> nameLabels = new java.util.ArrayList<>();

    private LinearLayout nameTitle(String title) {
        LinearLayout c = pageTitle(bikeName(), title);
        nameLabels.add((TextView) c.getChildAt(0));
        return c;
    }

    /** Give the bike its own name (long press on the name in the bike card). */
    private void editName() {
        final SharedPreferences p = BikeService.prefs(this);
        Sheet sheet = new Sheet("Bike name", "Shown in Settings, Rides, Analytics and Records. Leave it empty for " + BIKE_MODEL + ".");
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        e.setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(24) });
        e.setSingleLine(true);
        e.setText(p.getString("bikeLabel", ""));
        e.setSelection(e.getText().length());
        e.setHint(BIKE_MODEL);
        e.setHintTextColor(FAINT);
        e.setTextColor(TEXT);
        e.setTextSize(15);
        e.setBackground(round(PILL, 14, 0));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        sheet.content.addView(e, marginTop(-1, -2, 14));
        sheet.button("Cancel", 0, null).button("Save", 1, () -> {
            p.edit().putString("bikeLabel", e.getText().toString().trim()).apply();
            String n = bikeName();
            for (TextView t : nameLabels) t.setText(n);
            updateSettings();
            BikeService.log("Bike name set to " + n);
            toast("Saved");
        }).show();
    }

    /** Type the bike's Bluetooth address by hand (long press on the bike card). */
    private void editAddress() {
        final SharedPreferences p = BikeService.prefs(this);
        Sheet sheet = new Sheet("Bike address", "Only if Find does not show your bike.");
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        e.setText(p.getString("mac", ""));
        e.setHint("AA:BB:CC:DD:EE:FF");
        e.setHintTextColor(FAINT);
        e.setTextColor(TEXT);
        e.setTextSize(15);
        e.setTypeface(Typeface.MONOSPACE);
        e.setBackground(round(PILL, 14, 0));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        sheet.content.addView(e, marginTop(-1, -2, 14));
        sheet.button("Cancel", 0, null).button("Save", 1, () -> {
            p.edit().putString("mac", e.getText().toString().trim().toUpperCase(Locale.ROOT)).apply();
            updateSettings();
            toast("Saved");
        }).show();
    }

    /** Developer credit at the bottom; the name opens the app's GitHub repo. Version under it. */
    /** About: the installed version (from the apk, so it is always the one build.sh gave it) and a link to the newest. */
    private void buildAbout(LinearLayout root) {
        root.addView(sectionLabel("ABOUT"));
        LinearLayout g = group(root);
        String version;
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            version = "?";
        }
        aboutRow(g, LineIcon.INFO, "Disha version", version, null);
        divider(g);
        aboutRow(g, LineIcon.EXTERNAL, "Newest version", "On GitHub, in your browser", () -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(REPO_URL + "/releases/latest")));
            } catch (Exception e) {
                toast("No browser found");
            }
        });
    }

    /** A plain About row: icon, title and a line under it. Tappable only with an action. */
    private void aboutRow(LinearLayout g, int icon, String title, String sub, Runnable action) {
        LinearLayout row = hbox();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(13), dp(16), dp(13));
        row.addView(iconTile(icon, 40, 12, SELECTED, TEXT));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(10), 0);
        texts.addView(text(title, 14, TEXT, body(600)));
        TextView st = text(sub, 12, MUTED, body(400));
        st.setPadding(0, dp(2), 0, 0);
        texts.addView(st);
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        if (action != null) {
            row.setBackground(ripple(round(0, 22, 0)));
            row.setClickable(true);
            row.setOnClickListener(v -> action.run());
        }
        g.addView(row);
    }

    private void buildFooter(LinearLayout root) {
        TextView by = text("Developed by ", 12, MUTED, body(400));
        TextView name = text("Sameera Madushan", 12, LINK, body(500));
        name.setPaintFlags(name.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        name.setPadding(0, dp(8), 0, dp(4));   // bigger tap target
        name.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(REPO_URL)));
            } catch (Exception e) {
                toast("No browser found");
            }
        });
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.addView(by);
        row.addView(name);
        root.addView(row, marginTop(-1, -2, 24));
    }

    private void updateChecklist() {
        boolean perms = true;
        if (Build.VERSION.SDK_INT >= 31) perms = checkSelfPermission("android.permission.BLUETOOTH_CONNECT") == PackageManager.PERMISSION_GRANTED;
        String listener = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        boolean maps = listener != null && listener.contains(getPackageName());
        boolean battery = getSystemService(android.os.PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        chkPerms.set(perms);
        chkMaps.set(maps);
        chkBattery.set(battery);
        int missing = (perms ? 0 : 1) + (maps ? 0 : 1) + (battery ? 0 : 1);
        setupSummary.setText(missing == 0 ? "All set" : missing + " to fix");
        setupSummary.setTextColor(missing == 0 ? OK : WARN);
        // Open by itself while something needs fixing, unless the user has folded it themselves.
        if (!setupOpenedByUser) showSetup(missing > 0);
        int todo = (perms ? 0 : 1) + (maps ? 0 : 1) + (battery ? 0 : 1);
        setupCard.setVisibility(todo == 0 ? View.GONE : View.VISIBLE);
        setupNote.setText(todo == 1 ? "1 thing to fix in Settings" : todo + " things to fix in Settings");
    }

    // =====================================================================================
    // Live refresh
    // =====================================================================================

       private final Runnable refresh = new Runnable() {
        @Override public void run() {
            if (wantDark() != darkNow) { recreate(); return; }
            updateStatus();
            updateHero();
            updateHomeTiles();
            updateMediaCard(); // <-- add this line
            updateChecklist();
            if (tab == TAB_LOG) updateLog(false);
            updateBikeTiles();
            h.postDelayed(this, 500);
        }
    };


    // =====================================================================================
    // Actions
    // =====================================================================================

    private void connect() {
        if (!bluetoothOn()) { askBluetooth(this::connect); return; }
        SharedPreferences p = BikeService.prefs(this);
        if (p.getString("mac", "").isEmpty()) { findBike(); return; }
        startForegroundService(new Intent(this, BikeService.class).setAction(BikeService.ACTION_CONNECT));
    }

    // ---------- Google Maps ----------
    static final String MAPS_PACKAGE = "com.google.android.apps.maps";

    /** The navigation card: back to the trip in progress, or just open Google Maps. */
    private void openMaps() {
        android.app.PendingIntent trip = MapsListener.tripIntent;
        if (trip != null && MapsListener.current != null) {
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    trip.send(this, 0, null, null, null, null, android.app.ActivityOptions.makeBasic()
                            .setPendingIntentBackgroundActivityStartMode(
                                    android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle());
                } else {
                    trip.send();
                }
                return;
            } catch (Exception e) {
                BikeService.log("Could not reopen the Maps trip: " + e);
            }
        }
        Intent i = getPackageManager().getLaunchIntentForPackage(MAPS_PACKAGE);
        if (i == null) i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:0,0?q="));
        try {
            startActivity(i);
        } catch (Exception e) {
            toast("Google Maps is not installed");
        }
    }

    // ---------- Bluetooth off ----------
    private static final int REQ_BLUETOOTH = 7;
    private Runnable afterBluetooth;
    private android.app.Dialog btSheet;

    private boolean bluetoothOn() {
        android.bluetooth.BluetoothAdapter ad = getSystemService(android.bluetooth.BluetoothManager.class).getAdapter();
        return ad != null && ad.isEnabled();
    }

    /** "Bluetooth is off" pop-up; Turn on asks Android to switch it on, then runs then. */
    private void askBluetooth(Runnable then) {
        if (btSheet != null && btSheet.isShowing()) return;
        Sheet sh = new Sheet("Bluetooth is off", "Disha needs Bluetooth to reach your bike. Turn it on to continue.");
        sh.button("Not now", 0, null).button("Turn on", 1, () -> requestBluetooth(then)).show();
        btSheet = sh.dialog;
    }

    /** Android's own "Allow Disha to turn on Bluetooth?" prompt; Bluetooth settings if that is missing. */
    private void requestBluetooth(Runnable then) {
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission("android.permission.BLUETOOTH_CONNECT")
                != PackageManager.PERMISSION_GRANTED) {
            askPermissions();
            toast("Allow 'Nearby devices' first");
            return;
        }
        afterBluetooth = then;
        try {
            startActivityForResult(new Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE), REQ_BLUETOOTH);
        } catch (Exception e) {
            afterBluetooth = null;
            startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
        }
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        android.net.Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        if (uri != null && (req == REQ_BACKUP_FILE || req == REQ_BACKUP_ON)) backupFileChosen(uri, req == REQ_BACKUP_ON);
        if (uri != null && req == REQ_RESTORE) restoreChosen(uri);
        if (uri != null && req == REQ_PHOTO) bikePhotoChosen(uri);
        if (uri != null && req >= REQ_CSV && req <= REQ_CSV + CsvExport.SERVICES) csvChosen(uri, req - REQ_CSV);
        if (req != REQ_BLUETOOTH) return;
        Runnable then = afterBluetooth;
        afterBluetooth = null;
        // The adapter takes a moment to come up after the user says yes.
        if (result == RESULT_OK && then != null) h.postDelayed(then, 800);
    }

    private void disconnect() {
        startService(new Intent(this, BikeService.class).setAction(BikeService.ACTION_DISCONNECT));
    }

    // ---------- finding the bike ----------
    private boolean scanning;

    /**
     * Scans for Bluetooth LE devices and shows every one in a live list: likely bikes first (TVS
     * service or a TVS-like name, marked with a star), then named devices, then unnamed ones, each
     * by signal strength. Tapping one connects to it and remembers it as "the bike".
     */
    @android.annotation.SuppressLint("MissingPermission")
    private void findBike() {
        if (scanning) return;
        android.bluetooth.BluetoothAdapter ad =
                getSystemService(android.bluetooth.BluetoothManager.class).getAdapter();
        if (ad == null) { toast("This phone has no Bluetooth"); return; }
        if (!ad.isEnabled()) { askBluetooth(this::findBike); return; }
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission("android.permission.BLUETOOTH_SCAN")
                != PackageManager.PERMISSION_GRANTED) { askPermissions(); toast("Allow 'Nearby devices', then try again"); return; }
        final android.bluetooth.le.BluetoothLeScanner sc = ad.getBluetoothLeScanner();
        if (sc == null) { toast("Bluetooth scanner not available"); return; }

        final java.util.LinkedHashMap<String, android.bluetooth.le.ScanResult> found = new java.util.LinkedHashMap<>();
        final List<android.bluetooth.le.ScanResult> shown = new ArrayList<>();
        final Sheet sheet = new Sheet("Finding your bike", "Ignition ON, and TVS Connect closed.");
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        final ScrollView listScroll = new ScrollView(this);
        listScroll.setVerticalScrollBarEnabled(true);
        listScroll.addView(list);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, dp(1));
        sl.setMargins(0, dp(12), 0, 0);
        sheet.content.addView(listScroll, sl);
        final Runnable[] stopRef = new Runnable[1];

        final Runnable relist = () -> {
            shown.clear();
            shown.addAll(found.values());
            shown.sort((x, y) -> {
                int gx = rank(x), gy = rank(y);
                return gx != gy ? gx - gy : y.getRssi() - x.getRssi();
            });
            list.removeAllViews();
            for (final android.bluetooth.le.ScanResult r : shown) {
                View row = deviceRow(r);
                row.setOnClickListener(v -> {
                    sheet.dialog.dismiss();
                    if (stopRef[0] != null) stopRef[0].run();
                    useBike(r);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, 0, 0, dp(8));
                list.addView(row, lp);
            }
            // Grow with the list, up to about five rows, then scroll.
            listScroll.getLayoutParams().height = shown.isEmpty() ? dp(1) : Math.min(shown.size() * dp(66), dp(330));
            listScroll.requestLayout();
        };
        final android.bluetooth.le.ScanCallback cb = new android.bluetooth.le.ScanCallback() {
            @Override public void onScanResult(int type, android.bluetooth.le.ScanResult r) {
                h.post(() -> {
                    boolean isNew = !found.containsKey(r.getDevice().getAddress());
                    found.put(r.getDevice().getAddress(), r);
                    if (isNew) relist.run();
                });
            }
        };
        final Runnable stop = () -> {
            if (!scanning) return;
            scanning = false;
            try { sc.stopScan(cb); } catch (Exception ignored) { }
            BikeService.log("Scan: " + found.size() + " devices");
            for (android.bluetooth.le.ScanResult r : found.values())
                if (looksLikeBike(r)) BikeService.log("  bike? " + describe(r));
            relist.run(); // refresh signal strengths
            sheet.spinner.setVisibility(View.GONE);
            sheet.title.setText(found.isEmpty() ? "Nothing found" : "Tap your bike");
            sheet.message.setText(found.isEmpty() ? "Is the ignition on and TVS Connect closed? Then try again."
                    : "\u2605 = looks like a TVS bike. Nearest first.");
        };
        stopRef[0] = stop;

        android.bluetooth.le.ScanSettings set = new android.bluetooth.le.ScanSettings.Builder()
                .setScanMode(android.bluetooth.le.ScanSettings.SCAN_MODE_LOW_LATENCY).build();
        // The bike only advertises while nothing is connected to it: drop our own link first.
        disconnect();
        scanning = true;
        BikeService.log("Scanning for the bike ...");
        sc.startScan(null, set, cb);
        h.postDelayed(stop, 15000);

        sheet.spinner.setVisibility(View.VISIBLE);
        sheet.button("Cancel", 0, null);
        sheet.dialog.setOnDismissListener(d -> { h.removeCallbacks(stop); stop.run(); });
        sheet.show();
    }

    /** One device in the picker: name (with a star badge if it looks like a bike), address, signal. */
    private View deviceRow(android.bluetooth.le.ScanResult r) {
        boolean bike = looksLikeBike(r);
        String name = nameOf(r);
        LinearLayout row = hbox();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(10), dp(14), dp(10));
        row.setBackground(ripple(round(bike ? ACCENT_DARK : SURFACE2, 14, bike ? LINK : 0)));
        row.setClickable(true);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(label((bike ? "\u2605  " : "") + (name == null ? "Unnamed device" : name), 15,
                name == null ? MUTED : TEXT, "sans-serif-medium"));
        TextView addr = label(r.getDevice().getAddress(), 12, MUTED, "monospace");
        addr.setTypeface(Typeface.MONOSPACE);
        texts.addView(addr);
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));

        int rssi = r.getRssi();
        String sig = rssi >= -60 ? "Very close" : rssi >= -75 ? "Near" : "Far";
        TextView signal = label(sig, 12, rssi >= -60 ? LINK : MUTED, "sans-serif-medium");
        row.addView(signal);
        return row;
    }

    /** List order: likely bikes, then named devices, then unnamed ones. */
    private static int rank(android.bluetooth.le.ScanResult r) {
        return looksLikeBike(r) ? 0 : nameOf(r) != null ? 1 : 2;
    }

    @android.annotation.SuppressLint("MissingPermission")
    private static String nameOf(android.bluetooth.le.ScanResult r) {
        String name = r.getDevice().getName();
        if (name == null && r.getScanRecord() != null) name = r.getScanRecord().getDeviceName();
        return name;
    }

    private static boolean looksLikeBike(android.bluetooth.le.ScanResult r) {
        android.bluetooth.le.ScanRecord rec = r.getScanRecord();
        if (rec != null && rec.getServiceUuids() != null) {
            for (android.os.ParcelUuid u : rec.getServiceUuids())
                if (u.getUuid().equals(BikeService.SERVICE)) return true;
        }
        String name = nameOf(r);
        if (name == null) return false;
        String n = name.toUpperCase(Locale.ROOT);
        return n.contains("TVS") || n.contains("RAIDER") || n.contains("SMARTX") || n.contains("NTORQ")
                || n.contains("APACHE") || n.contains("RONIN") || n.contains("JUPITER");
    }

    private static String describe(android.bluetooth.le.ScanResult r) {
        String name = nameOf(r);
        return (name == null ? "(no name)" : name) + "  " + r.getDevice().getAddress() + "  " + r.getRssi() + " dBm";
    }

    private void useBike(android.bluetooth.le.ScanResult r) {
        String mac = r.getDevice().getAddress(), name = nameOf(r);
        SharedPreferences.Editor e = BikeService.prefs(this).edit().putString("mac", mac);
        if (name != null) e.putString("bikeName", name);
        e.apply();
        updateSettings();
        BikeService.log("Bike address set to " + mac + (name == null ? "" : " (" + name + ")"));
        toast("Found " + (name == null ? mac : name) + ". Connecting...");
        startForegroundService(new Intent(this, BikeService.class).setAction(BikeService.ACTION_CONNECT));
    }

    /** Asks Android not to pause us with the screen off (some phones pause background apps hard). */
    private void keepRunning() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    android.net.Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
        toast("Also: Settings > Apps > Disha > Battery > Manage manually, turn all ON");
    }

    private String header() {
        SharedPreferences p = BikeService.prefs(this);
        return "Disha log  " + new java.util.Date() + "\nPhone: " + Build.MANUFACTURER + " " + Build.MODEL
                + " Android " + Build.VERSION.RELEASE + "\nBike: " + p.getString("bikeName", "?") + " "
                + p.getString("mac", "") + "  status: " + BikeService.status + "\nscreenOffAllowed="
                + getSystemService(android.os.PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())
                + "\nLast Maps: " + MapsListener.lastRaw + "\n\n";
    }

    /**
     * Developer options > Export logs: zips the saved day files (dd-MM-yyyy.txt, up to 7) with a
     * device.txt about the phone and bike, and shares the zip. Road and place names are hidden in
     * the zipped copies; the files on the phone keep them. With saving off (or no files yet), this
     * run's live log goes in as well. Only the newest export is kept: older ones are deleted first.
     */
    private void shareLog() {
        java.io.File dir = LogFileProvider.dir(this);
        deleteLogFiles();
        if (!dir.isDirectory() && !dir.mkdirs()) { toast("Could not create the export file"); return; }
        String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new java.util.Date());
        List<java.io.File> days = BikeService.logFiles();
        java.io.File zip = new java.io.File(dir, "Disha-logs-" + stamp + ".zip");
        try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(zip))) {
            zipText(z, "device.txt", header());
            for (java.io.File f : days) zipText(z, f.getName(), readText(f));
            if (days.isEmpty() || !BikeService.saveLogsWanted(this)) zipText(z, "live-" + stamp + ".txt", BikeService.liveLog());
        } catch (java.io.IOException e) {
            toast("Could not write the export file: " + e.getMessage());
            return;
        }
        android.net.Uri uri = LogFileProvider.uriFor(zip);
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("application/zip")
                .putExtra(Intent.EXTRA_SUBJECT, "Disha logs " + stamp)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(android.content.ClipData.newRawUri(zip.getName(), uri)); // carries the read grant
        startActivity(Intent.createChooser(send, "Share Disha logs"));
    }

    private static void zipText(java.util.zip.ZipOutputStream z, String name, String text) throws java.io.IOException {
        z.putNextEntry(new java.util.zip.ZipEntry(name));
        z.write(LogRedactor.redact(text).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        z.closeEntry();
    }

    private static String readText(java.io.File f) throws java.io.IOException {
        return new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8);
    }

    private void deleteLogFiles() {
        java.io.File[] old = LogFileProvider.dir(this).listFiles();
        if (old != null) for (java.io.File o : old) //noinspection ResultOfMethodCallIgnored
            o.delete();
    }

    /** Developer options > Delete logs: the saved files, shared copies and the live lines. */
    private void deleteLogs() {
        BikeService.clearLog();
        deleteLogFiles();
        updateLog(true);
        toast("Logs deleted");
    }

    private void askPermissions() {
        List<String> need = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 31) {
            need.add("android.permission.BLUETOOTH_CONNECT");
            need.add("android.permission.BLUETOOTH_SCAN");
        } else {
            need.add("android.permission.ACCESS_FINE_LOCATION");
        }
        if (Build.VERSION.SDK_INT >= 33) need.add("android.permission.POST_NOTIFICATIONS");
        List<String> missing = new ArrayList<>();
        for (String s : need) if (checkSelfPermission(s) != PackageManager.PERMISSION_GRANTED) missing.add(s);
        if (!missing.isEmpty()) requestPermissions(missing.toArray(new String[0]), 1);
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_LONG).show();
    }

    // =====================================================================================
    // Small UI kit
    // =====================================================================================

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private LinearLayout hbox() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    private TextView text(String s, int sp, int color, Typeface tf) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(tf);
        return t;
    }

    /** Older call sites name a system family; map those onto the app's fonts. */
    private TextView label(String s, int sp, int color, String family) {
        Typeface tf = "monospace".equals(family) ? Typeface.MONOSPACE
                : family.contains("medium") ? body(600) : body(400);
        return text(s, sp, color, tf);
    }

    /** Small grey label above a value, in sentence case: caps("TIME LEFT") shows "Time left". */
    private TextView caps(String s) {
        return text(sentence(s), 13, MUTED, body(600));
    }

    /** Words that stay in capitals when a label is put in sentence case. */
    private static final java.util.Set<String> KEEP_CAPS = new java.util.HashSet<>(java.util.Arrays.asList(
            "RPM", "ECO", "CSV", "TVS", "GPS", "ID", "B"));

    /** "DISTANCE · LAST 7 DAYS" to "Distance · last 7 days"; text with small letters is left as it is. */
    static String sentence(String s) {
        if (s == null || !s.equals(s.toUpperCase(Locale.ROOT))) return s;
        StringBuilder b = new StringBuilder();
        for (String w : s.split("(?<= )|(?= )")) b.append(KEEP_CAPS.contains(w) ? w : w.toLowerCase(Locale.ROOT));
        for (int i = 0; i < b.length(); i++) {
            if (Character.isLetter(b.charAt(i))) { b.setCharAt(i, Character.toUpperCase(b.charAt(i))); break; }
        }
        return b.toString();
    }

    /** Grey line above a big title, as at the top of each tab. */
    private LinearLayout pageTitle(String over, String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        if (over != null) c.addView(text(over, 14, SUB, body(400)));
        TextView t = text(title, 34, TEXT, display(700));
        t.setPadding(0, dp(2), 0, 0);
        c.addView(t);
        return c;
    }

    private TextView sectionLabel(String s) {
        TextView t = caps(s);
        t.setPadding(dp(4), dp(22), dp(4), dp(10));
        return t;
    }

    /** A rounded box holding a list of rows split by thin lines. */
    private LinearLayout group(LinearLayout root) {
        LinearLayout g = new LinearLayout(this);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setBackground(round(HERO, 24, HERO_LINE));
        root.addView(g, new LinearLayout.LayoutParams(-1, -2));
        return g;
    }

    private void divider(LinearLayout g) {
        View d = new View(this);
        d.setBackgroundColor(HERO_LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(1));
        lp.setMargins(dp(16), 0, dp(16), 0);
        g.addView(d, lp);
    }

    /** An icon centred in a rounded square. */
    private FrameLayout iconTile(int kind, int sizeDp, int radiusDp, int bg, int fg) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(round(bg, radiusDp, 0));
        int icon = Math.round(sizeDp * 0.52f);
        f.addView(new LineIcon(this, kind, fg), new FrameLayout.LayoutParams(dp(icon), dp(icon), Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return f;
    }

    private LinearLayout.LayoutParams marginTop(int w, int hgt, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, hgt);
        lp.setMargins(0, dp(topDp), 0, 0);
        return lp;
    }

    private GradientDrawable round(int color, int radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) g.setStroke(dp(1), strokeColor);
        return g;
    }

    private Drawable ripple(Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE), content, null);
    }

    private TextView pillButton(String s, boolean primary) {
        TextView b = text(s, 16, primary ? ON_ACCENT : TEXT, body(600));
        b.setGravity(Gravity.CENTER);
        b.setBackground(ripple(primary ? round(ACCENT, 99, 0) : round(PILL, 99, PILL_LINE)));
        b.setClickable(true);
        return b;
    }

    /** One option of a segmented control: the chosen one in ink (text colour) on the track, the rest grey. */
    private void paintOption(TextView t, boolean on) {
        t.setBackground(on ? round(TEXT, 99, 0) : null);
        t.setTextColor(on ? BG : SUB);
        t.setTypeface(body(on ? 600 : 500));
    }

    /** A round button with a left chevron, at the top of pages opened from a tab. */
    private FrameLayout backButton(String description, Runnable back) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(ripple(round(TILE, 99, 0)));
        f.setClickable(true);
        f.setContentDescription(description);
        f.setOnClickListener(v -> back.run());
        f.addView(new LineIcon(this, LineIcon.CHEVRON_LEFT, TEXT), new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        return f;
    }

    private TextView chip(String s) {
        TextView b = text(s, 13, TEXT, body(600));
        b.setGravity(Gravity.CENTER);
        b.setBackground(ripple(round(PILL, 99, 0)));
        b.setClickable(true);
        return b;
    }

    interface OnToggle { void changed(boolean on); }

    /** Icon, title and line of help, with a switch saved under key (default on). */
    private LinearLayout switchRow(LinearLayout g, int icon, String title, String sub, final String key, final OnToggle cb) {
        return switchRow(g, icon, title, sub, key, true, cb);
    }

    private LinearLayout switchRow(LinearLayout g, int icon, String title, String sub, final String key, final boolean def, final OnToggle cb) {
        final SharedPreferences p = BikeService.prefs(this);
        LinearLayout row = hbox();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(13), dp(16), dp(13));
        row.addView(iconTile(icon, 40, 12, SELECTED, TEXT));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(10), 0);
        texts.addView(text(title, 14, TEXT, body(600)));
        TextView st = text(sub, 12, MUTED, body(400));
        st.setPadding(0, dp(2), 0, 0);
        texts.addView(st);
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        final Toggle t = new Toggle(p.getBoolean(key, def));
        t.setContentDescription(title);
        View.OnClickListener flip = v -> {
            t.set(!t.on);
            p.edit().putBoolean(key, t.on).apply();
            if (cb != null) cb.changed(t.on);
        };
        t.setOnClickListener(flip);
        row.setOnClickListener(flip);
        row.addView(t, new LinearLayout.LayoutParams(dp(52), dp(32)));
        g.addView(row);
        return row;
    }

    /**
     * "Alert at   [-]  80 km/h  [+]": a number saved under key, changed in steps. unit null means
     * fuel bars ("1 bar", "2 bars").
     */
    private void stepperRow(LinearLayout g, String title, final String key, int def, final int min, final int max,
                            final int step, final String unit) {
        final SharedPreferences p = BikeService.prefs(this);
        LinearLayout row = hbox();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(64), 0, dp(16), dp(13));
        row.addView(text(title, 13, SUB, body(500)), new LinearLayout.LayoutParams(0, -2, 1));
        final TextView value = text("", 15, TEXT, display(600));
        value.setGravity(Gravity.CENTER);
        final int[] v = {Math.max(min, Math.min(max, p.getInt(key, def)))};
        final Runnable show = () -> value.setText(unit != null ? v[0] + unit : v[0] + (v[0] == 1 ? " bar" : " bars"));
        show.run();
        TextView minus = stepButton("−"), plus = stepButton("+");
        minus.setContentDescription("Lower " + title.toLowerCase(Locale.ROOT));
        plus.setContentDescription("Raise " + title.toLowerCase(Locale.ROOT));
        View.OnClickListener change = btn -> {
            int nv = Math.max(min, Math.min(max, v[0] + (btn == plus ? step : -step)));
            if (nv == v[0]) return;
            v[0] = nv;
            p.edit().putInt(key, nv).apply();
            show.run();
            BikeService.log(title + " set to " + value.getText());
        };
        minus.setOnClickListener(change);
        plus.setOnClickListener(change);
        row.addView(minus, new LinearLayout.LayoutParams(dp(44), dp(44)));
        row.addView(value, new LinearLayout.LayoutParams(dp(92), -2));
        row.addView(plus, new LinearLayout.LayoutParams(dp(44), dp(44)));
        g.addView(row);
    }

    private TextView stepButton(String s) {
        TextView b = text(s, 18, TEXT, body(500));
        b.setGravity(Gravity.CENTER);
        b.setBackground(ripple(round(0, 99, PILL_LINE)));
        b.setClickable(true);
        return b;
    }

    /** The design's switch: cobalt track with a light knob when on, an outlined track with a grey knob when off. */
    private final class Toggle extends View {
        boolean on;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF r = new android.graphics.RectF();

        Toggle(boolean on) {
            super(MainActivity.this);
            this.on = on;
            setClickable(true);
            setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName("android.widget.Switch");
                    info.setCheckable(true);
                    info.setChecked(Toggle.this.on);
                }
            });
        }

        void set(boolean v) { on = v; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), hh = getHeight(), pad = dp(4), knob = hh - 2 * pad, sw = dp(2);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(on ? ACCENT : TOGGLE_OFF);
            r.set(0, 0, w, hh);
            c.drawRoundRect(r, hh / 2, hh / 2, paint);
            if (!on) {   // outline, so the off track shows on any card
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(sw);
                paint.setColor(KNOB_OFF);
                r.inset(sw / 2, sw / 2);
                c.drawRoundRect(r, r.height() / 2, r.height() / 2, paint);
                paint.setStyle(Paint.Style.FILL);
                knob -= dp(4);
            }
            paint.setColor(on ? ON_ACCENT : KNOB_OFF);
            float cx = on ? w - pad - knob / 2 : pad + dp(2) + knob / 2;
            c.drawCircle(cx, hh / 2, knob / 2, paint);
        }
    }

    /** One line of the setup list: green tick or amber "!", text, and a Fix button when needed. */
    private final class CheckRow {
        final FrameLayout badge;
        final LineIcon tick;
        final TextView bang, fix;

        CheckRow(LinearLayout parent, String title, String sub, Runnable action) {
            LinearLayout row = hbox();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(13), dp(16), dp(13));
            badge = new FrameLayout(MainActivity.this);
            tick = new LineIcon(MainActivity.this, LineIcon.CHECK, ON_ACCENT);
            badge.addView(tick, new FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER));
            bang = text("!", 14, ON_WARN, body(700));
            bang.setGravity(Gravity.CENTER);
            badge.addView(bang, new FrameLayout.LayoutParams(-1, -1));
            row.addView(badge, new LinearLayout.LayoutParams(dp(26), dp(26)));
            LinearLayout texts = new LinearLayout(MainActivity.this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(12), 0, dp(8), 0);
            texts.addView(text(title, 14, TEXT, body(600)));
            TextView st = text(sub, 12, MUTED, body(400));
            st.setPadding(0, dp(2), 0, 0);
            texts.addView(st);
            row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
            fix = text("Fix", 13, WARN, body(600));
            fix.setGravity(Gravity.CENTER);
            fix.setBackground(ripple(round(WARN_BG, 99, 0)));
            fix.setClickable(true);
            fix.setOnClickListener(v -> action.run());
            row.addView(fix, new LinearLayout.LayoutParams(dp(60), dp(34)));
            parent.addView(row);
        }

        void set(boolean ok) {
            badge.setBackground(round(ok ? OK : WARN, 99, 0));
            tick.setVisibility(ok ? View.VISIBLE : View.GONE);
            bang.setVisibility(ok ? View.GONE : View.VISIBLE);
            fix.setVisibility(ok ? View.GONE : View.VISIBLE);
        }
    }

    /** A pop-up in the app's own style (dark card, app fonts, pill buttons) instead of the grey system one. */
    private final class Sheet {
        final android.app.Dialog dialog;
        final TextView title, message;
        final LinearLayout content, buttons;
        final android.widget.ProgressBar spinner;

        Sheet(String titleText, String messageText) {
            dialog = new android.app.Dialog(MainActivity.this);
            dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
            LinearLayout box = new LinearLayout(MainActivity.this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(22), dp(20), dp(22), dp(18));
            box.setBackground(round(HERO, 24, HERO_LINE));

            LinearLayout head = hbox();
            head.setGravity(Gravity.CENTER_VERTICAL);
            title = text(titleText, 20, TEXT, display(600));
            head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
            spinner = new android.widget.ProgressBar(MainActivity.this);
            spinner.setIndeterminateTintList(ColorStateList.valueOf(LINK));
            spinner.setVisibility(View.GONE);
            head.addView(spinner, new LinearLayout.LayoutParams(dp(22), dp(22)));
            box.addView(head);

            message = text(messageText == null ? "" : messageText, 14, MUTED, body(400));
            message.setPadding(0, dp(8), 0, 0);
            message.setVisibility(messageText == null ? View.GONE : View.VISIBLE);
            box.addView(message);

            content = new LinearLayout(MainActivity.this);
            content.setOrientation(LinearLayout.VERTICAL);
            box.addView(content);

            buttons = hbox();
            buttons.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            buttons.setPadding(0, dp(18), 0, 0);
            box.addView(buttons);

            dialog.setContentView(box);
            android.view.Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
                w.setLayout(getResources().getDisplayMetrics().widthPixels - dp(32), ViewGroup.LayoutParams.WRAP_CONTENT);
                w.setDimAmount(0.65f);
            }
        }

        /** kind: 0 = plain, 1 = main action (teal), 2 = deletes something (red). Closes the pop-up first. */
        Sheet button(String text, int kind, Runnable action) {
            TextView b = MainActivity.this.text(text, 14, kind == 0 ? TEXT : kind == 2 ? RED_TEXT : ON_ACCENT, body(600));
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(20), 0, dp(20), 0);
            b.setBackground(ripple(kind == 1 ? round(ACCENT, 99, 0) : kind == 2 ? round(RED_BG, 99, RED_LINE)
                    : round(PILL, 99, PILL_LINE)));
            b.setClickable(true);
            b.setOnClickListener(v -> {
                dialog.dismiss();
                if (action != null) action.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(42));
            if (buttons.getChildCount() > 0) lp.setMargins(dp(10), 0, 0, 0);
            buttons.addView(b, lp);
            return this;
        }

        /** A round icon button at the top right, next to the title. Closes the pop-up first. */
        Sheet action(int icon, String description, Runnable action) {
            FrameLayout b = new FrameLayout(MainActivity.this);
            b.setBackground(ripple(round(PILL, 99, 0)));
            b.setClickable(true);
            b.setContentDescription(description);
            b.addView(new LineIcon(MainActivity.this, icon, TEXT), new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
            b.setOnClickListener(v -> { dialog.dismiss(); action.run(); });
            LinearLayout head = (LinearLayout) title.getParent();
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
            lp.setMargins(dp(10), 0, 0, 0);
            head.addView(b, head.indexOfChild(spinner), lp);
            return this;
        }

        /** One line of details: the name on the left, the value on the right. Left out when the value is empty. */
        Sheet detail(String name, CharSequence value) {
            if (value == null || value.length() == 0) return this;
            LinearLayout row = hbox();
            row.setPadding(0, dp(12), 0, dp(12));
            if (content.getChildCount() == 0) row.setPadding(0, dp(16), 0, dp(12));
            else {
                View line = new View(MainActivity.this);
                line.setBackgroundColor(HERO_LINE);
                content.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
            }
            row.addView(MainActivity.this.text(name, 14, SUB, body(400)), new LinearLayout.LayoutParams(dp(110), -2));
            TextView v = MainActivity.this.text("", 15, TEXT, body(600));
            v.setText(value);
            v.setGravity(Gravity.END);
            row.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
            content.addView(row);
            return this;
        }

        Sheet show() { dialog.show(); return this; }
    }

    /** "Are you sure?" with Cancel and a red delete button. */
    private void confirmDelete(String title, String message, String yes, Runnable action) {
        new Sheet(title, message).button("Cancel", 0, null).button(yes, 2, action).show();
    }

        private boolean hasNotificationAccess() {
        String enabled = android.provider.Settings.Secure.getString(
                getContentResolver(), "enabled_notification_listeners");
        return enabled != null && enabled.contains(getPackageName());
    }

    private void requestNotificationAccess() {
        try {
            startActivity(new android.content.Intent(
                    android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } catch (Exception e) {
            toast("Open Settings → Notification access → Disha");
        }
    }

}
