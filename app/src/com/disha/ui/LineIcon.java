package com.disha.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * The app's icons: Tabler Icons (outline, MIT, res/drawable/tb_*.xml), tinted with one colour.
 * The build makes no R class, so each is found by its file name.
 */
public final class LineIcon extends View {
    public static final int HOME = 0, OVERVIEW = 1, LOG = 2, SETTINGS = 3, SEARCH = 4, SHARE = 5, BIKE = 6,
            FUEL = 7, SEND = 8, CHEVRON = 9, CHECK = 10, TREND_UP = 11, TREND_DOWN = 12,
            CODE = 13, TRASH = 14, POWER = 15, PHONE = 16, RECORDS = 17, WRENCH = 18, CALENDAR = 19,
            CHEVRON_DOWN = 20, CLOSE = 21, CLOCK = 22, INFO = 23, EXTERNAL = 24, CHART = 25, CHEVRON_LEFT = 26, CAMERA = 27, PENCIL = 28, MAIL = 29, MICROPHONE = 30,
            PLAY = 31, SKIP_NEXT = 32, SKIP_BACK = 33, REPEAT_ONE = 34, CALL = 35, BAN = 36;

    /** Tabler's name for each kind, in the order of the numbers above. */
    private static final String[] FILES = {
            "home", "gauge", "file_text", "settings", "search", "upload", "motorbike",
            "gas_station", "navigation", "chevron_right", "check", "trending_up", "trending_down",
            "code", "trash", "power", "phone", "clipboard_list", "tool", "calendar",
            "chevron_down", "x", "clock", "info_circle", "external_link", "chart_line", "chevron_left", "camera", "pencil", "mail", "microphone",
            "player_play", "player_skip_forward", "player_skip_back", "repeat_once", "phone_call", "ban"};

    private int kind, color;
    private Drawable d;

    public LineIcon(Context c, int kind, int color) {
        super(c);
        this.color = color;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        load(kind);
    }

    private void load(int k) {
        kind = k;
        int id = getResources().getIdentifier("tb_" + FILES[k], "drawable", getContext().getPackageName());
        d = id == 0 ? null : getContext().getDrawable(id);
        if (d != null) {
            d = d.mutate();
            d.setTint(color);
        }
        invalidate();
    }

    public void setKind(int k) {
        if (k != kind) load(k);
    }

    public void setColor(int c) {
        color = c;
        if (d != null) d.setTint(c);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        if (d == null) return;
        int s = Math.min(getWidth(), getHeight()), x = (getWidth() - s) / 2, y = (getHeight() - s) / 2;
        d.setBounds(x, y, x + s, y + s);
        d.draw(c);
    }
}
