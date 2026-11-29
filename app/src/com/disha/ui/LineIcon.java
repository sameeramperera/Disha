package com.disha.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** The app's icons, drawn as 2 px lines on a 24x24 grid (like the design mockups), so no image files. */
public final class LineIcon extends View {
    public static final int HOME = 0, OVERVIEW = 1, LOG = 2, SETTINGS = 3, SEARCH = 4, SHARE = 5, BIKE = 6,
            FUEL = 7, SEND = 8, CHEVRON = 9, CHECK = 10, TREND_UP = 11, TREND_DOWN = 12,
            CODE = 13, TRASH = 14, POWER = 15, PHONE = 16, RECORDS = 17, WRENCH = 18, CALENDAR = 19,
            CHEVRON_DOWN = 20, CLOSE = 21, CLOCK = 22, INFO = 23, EXTERNAL = 24;

    private int kind;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path p = new Path();
    private final RectF r = new RectF();

    public LineIcon(Context c, int kind, int color) {
        super(c);
        this.kind = kind;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
        setColor(color);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setKind(int k) {
        if (k != kind) { kind = k; invalidate(); }
    }

    public void setColor(int color) {
        stroke.setColor(color);
        fill.setColor(color);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight()) / 24f;
        c.save();
        c.translate((getWidth() - 24 * s) / 2, (getHeight() - 24 * s) / 2);
        c.scale(s, s);
        stroke.setStrokeWidth(2f);
        p.reset();
        switch (kind) {
            case HOME:
                p.moveTo(3, 11); p.lineTo(12, 3.5f); p.lineTo(21, 11); p.lineTo(19, 11); p.lineTo(19, 20);
                p.lineTo(14.5f, 20); p.lineTo(14.5f, 14.5f); p.lineTo(9.5f, 14.5f); p.lineTo(9.5f, 20);
                p.lineTo(5, 20); p.lineTo(5, 11); p.close();
                c.drawPath(p, fill);
                break;
            case OVERVIEW:   // gauge
                r.set(3, 4, 21, 22);
                c.drawArc(r, 150, 240, false, stroke);
                c.drawLine(12, 13, 16.5f, 8.5f, stroke);
                c.drawCircle(12, 13, 1.4f, fill);
                break;
            case LOG:        // page with lines
                r.set(5, 3, 19, 21);
                c.drawRoundRect(r, 2.5f, 2.5f, stroke);
                c.drawLine(9, 8, 15, 8, stroke);
                c.drawLine(9, 12, 15, 12, stroke);
                c.drawLine(9, 16, 12.5f, 16, stroke);
                break;
            case SETTINGS:   // cog: 8 teeth round a ring
                for (int i = 0; i < 8; i++) {
                    c.save();
                    c.rotate(45 * i, 12, 12);
                    r.set(10.4f, 2.6f, 13.6f, 6.6f);
                    c.drawRoundRect(r, 1f, 1f, fill);
                    c.restore();
                }
                stroke.setStrokeWidth(2.2f);
                c.drawCircle(12, 12, 6.4f, stroke);
                stroke.setStrokeWidth(2f);
                c.drawCircle(12, 12, 2.6f, stroke);
                break;
            case SEARCH:
                c.drawCircle(11, 11, 7, stroke);
                c.drawLine(16.5f, 16.5f, 20, 20, stroke);
                break;
            case SHARE:
                c.drawLine(12, 15, 12, 3, stroke);
                p.moveTo(7, 8); p.lineTo(12, 3); p.lineTo(17, 8);
                p.moveTo(5, 13); p.lineTo(5, 19); p.quadTo(5, 21, 7, 21); p.lineTo(17, 21);
                p.quadTo(19, 21, 19, 19); p.lineTo(19, 13);
                c.drawPath(p, stroke);
                break;
            case BIKE:       // motorbike: wheels, fork and bars, seat and tank, frame
                c.drawCircle(5.5f, 16.5f, 3, stroke);
                c.drawCircle(18.5f, 16.5f, 3, stroke);
                p.moveTo(18.5f, 16.5f); p.lineTo(14.5f, 7.5f);
                p.moveTo(13, 7.5f); p.lineTo(15.5f, 7.5f);
                p.moveTo(5, 11); p.lineTo(11.5f, 11); p.lineTo(13, 9.5f); p.lineTo(15.2f, 9.5f);
                p.moveTo(5.5f, 16.5f); p.lineTo(9, 11);
                p.moveTo(9, 14.5f); p.lineTo(13.5f, 14.5f); p.lineTo(16.3f, 11.5f);
                c.drawPath(p, stroke);
                break;
            case POWER:      // power symbol: open ring with a bar through the gap
                r.set(4.5f, 5, 19.5f, 20);
                c.drawArc(r, -55, 290, false, stroke);
                c.drawLine(12, 3, 12, 11.5f, stroke);
                break;
            case FUEL:       // pump
                p.moveTo(4, 21); p.lineTo(4, 5); p.quadTo(4, 3, 6, 3); p.lineTo(12, 3); p.quadTo(14, 3, 14, 5);
                p.lineTo(14, 21);
                p.moveTo(3, 21); p.lineTo(15, 21);
                p.moveTo(14, 9); p.lineTo(16, 9); p.quadTo(18, 9, 18, 11); p.lineTo(18, 16);
                p.quadTo(18, 17.5f, 19.5f, 17.5f); p.quadTo(21, 17.5f, 21, 16); p.lineTo(21, 8); p.lineTo(18, 5);
                p.moveTo(7, 8); p.lineTo(11, 8);
                c.drawPath(p, stroke);
                break;
            case SEND:       // navigation arrow
                p.moveTo(3, 11); p.lineTo(21, 3); p.lineTo(13, 21); p.lineTo(11, 13); p.close();
                c.drawPath(p, stroke);
                break;
            case CHEVRON:
                p.moveTo(9, 6); p.lineTo(15, 12); p.lineTo(9, 18);
                c.drawPath(p, stroke);
                break;
            case TREND_UP:   // zig-zag line rising to the right, with an arrow head
                p.moveTo(3, 17); p.lineTo(9, 11); p.lineTo(13, 15); p.lineTo(21, 7);
                p.moveTo(15, 7); p.lineTo(21, 7); p.lineTo(21, 13);
                c.drawPath(p, stroke);
                break;
            case TREND_DOWN:
                p.moveTo(3, 7); p.lineTo(9, 13); p.lineTo(13, 9); p.lineTo(21, 17);
                p.moveTo(15, 17); p.lineTo(21, 17); p.lineTo(21, 11);
                c.drawPath(p, stroke);
                break;
            case CODE:       // </>
                p.moveTo(8, 7); p.lineTo(3, 12); p.lineTo(8, 17);
                p.moveTo(16, 7); p.lineTo(21, 12); p.lineTo(16, 17);
                p.moveTo(14, 4); p.lineTo(10, 20);
                c.drawPath(p, stroke);
                break;
            case TRASH:      // bin with a lid
                p.moveTo(4, 7); p.lineTo(20, 7);
                p.moveTo(9, 7); p.lineTo(9, 4); p.lineTo(15, 4); p.lineTo(15, 7);
                p.moveTo(6, 7); p.lineTo(7, 20); p.lineTo(17, 20); p.lineTo(18, 7);
                p.moveTo(10, 11); p.lineTo(10, 16);
                p.moveTo(14, 11); p.lineTo(14, 16);
                c.drawPath(p, stroke);
                break;
            case PHONE:      // handset
                p.moveTo(5, 3.5f); p.lineTo(8.5f, 3.5f); p.lineTo(10.5f, 8.5f); p.lineTo(8.3f, 10.2f);
                p.quadTo(10, 13.8f, 13.8f, 15.7f); p.lineTo(15.5f, 13.5f); p.lineTo(20.5f, 15.5f);
                p.lineTo(20.5f, 19); p.quadTo(20.5f, 21, 18.5f, 21); p.quadTo(4, 20, 3, 5.5f);
                p.quadTo(3, 3.5f, 5, 3.5f); p.close();
                c.drawPath(p, stroke);
                break;
            case RECORDS:    // clipboard with a list
                r.set(5, 4.5f, 19, 21);
                c.drawRoundRect(r, 2.5f, 2.5f, stroke);
                r.set(9, 2.5f, 15, 6.5f);
                c.drawRoundRect(r, 1.2f, 1.2f, stroke);
                c.drawCircle(8.8f, 11, 0.9f, fill);
                c.drawCircle(8.8f, 15, 0.9f, fill);
                c.drawLine(11.5f, 11, 15.5f, 11, stroke);
                c.drawLine(11.5f, 15, 15.5f, 15, stroke);
                break;
            case WRENCH:     // open-ended spanner, handle down to the left
                p.moveTo(14.7f, 6.3f); p.quadTo(13.5f, 9.2f, 15.6f, 11.3f);
                p.lineTo(5.6f, 21.3f); p.quadTo(4.2f, 22.4f, 2.9f, 21.1f); p.quadTo(1.6f, 19.8f, 2.7f, 18.4f);
                p.lineTo(12.7f, 8.4f); p.quadTo(10.8f, 6.3f, 13.7f, 3.3f); p.quadTo(16.6f, 0.9f, 19.8f, 2.3f);
                p.lineTo(16.3f, 5.8f); p.lineTo(18.2f, 7.7f); p.lineTo(21.7f, 4.2f);
                p.quadTo(23.1f, 7.4f, 20.7f, 10.3f); p.quadTo(17.8f, 13.2f, 15.6f, 11.3f);
                c.drawPath(p, stroke);
                break;
            case CALENDAR:
                r.set(3.5f, 5, 20.5f, 21);
                c.drawRoundRect(r, 2.5f, 2.5f, stroke);
                c.drawLine(3.5f, 10, 20.5f, 10, stroke);
                c.drawLine(8, 3, 8, 7, stroke);
                c.drawLine(16, 3, 16, 7, stroke);
                break;
            case CLOCK:
                c.drawCircle(12, 12, 8.5f, stroke);
                p.moveTo(12, 7); p.lineTo(12, 12); p.lineTo(15.5f, 14);
                c.drawPath(p, stroke);
                break;
            case INFO:       // "i" in a circle
                c.drawCircle(12, 12, 8.5f, stroke);
                c.drawLine(12, 11, 12, 16.5f, stroke);
                c.drawCircle(12, 7.8f, 1.2f, fill);
                break;
            case EXTERNAL:   // box with an arrow leaving it at the top right (open in browser)
                p.moveTo(11, 5); p.lineTo(5, 5); p.lineTo(5, 19); p.lineTo(19, 19); p.lineTo(19, 13);
                p.moveTo(14, 4); p.lineTo(20, 4); p.lineTo(20, 10);
                c.drawPath(p, stroke);
                c.drawLine(20, 4, 11, 13, stroke);
                break;
            case CLOSE:
                c.drawLine(6, 6, 18, 18, stroke);
                c.drawLine(18, 6, 6, 18, stroke);
                break;
            case CHEVRON_DOWN:
                p.moveTo(6, 9); p.lineTo(12, 15); p.lineTo(18, 9);
                c.drawPath(p, stroke);
                break;
            case CHECK:
                stroke.setStrokeWidth(3.2f);
                p.moveTo(5, 12); p.lineTo(10, 17); p.lineTo(20, 7);
                c.drawPath(p, stroke);
                break;
        }
        c.restore();
    }
}
