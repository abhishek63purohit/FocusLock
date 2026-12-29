package com.study.focuslock;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** A small drawn character. All its choices fit in one number, so no picture is ever uploaded. */
final class AvatarView extends View {
    static final String[] LAYERS = {"Background", "Skin", "Hair", "Hair colour", "Outfit", "Extras"};
    static final int[] SIZES = {6, 4, 6, 4, 6, 5};

    private static final int[] BACK = {0xFF4ADE80, 0xFF60A5FA, 0xFFF472B6, 0xFFFBBF24, 0xFFA78BFA, 0xFF2DD4BF};
    private static final int[] SKIN = {0xFFF6D0B1, 0xFFE0A87E, 0xFFC0815A, 0xFF8A5A3C};
    private static final int[] HAIR = {0xFF17171A, 0xFF4A2C1D, 0xFF9A5B2E, 0xFF6B7280};
    private static final int[] OUTFIT = {0xFF1F2430, 0xFFFFFFFF, 0xFFE5484D, 0xFF2563EB, 0xFF7C3AED, 0xFF0F766E};

    private final int[] part;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Path path = new Path();
    private float u;

    AvatarView(Context c, int code) {
        super(c);
        part = decode(code);
    }

    static int[] decode(int code) {
        int[] parts = new int[SIZES.length];
        for (int i = 0; i < SIZES.length; i++) {
            parts[i] = code % SIZES[i];
            code /= SIZES[i];
        }
        return parts;
    }

    static int encode(int[] parts) {
        int code = 0;
        for (int i = SIZES.length - 1; i >= 0; i--) code = code * SIZES[i] + parts[i];
        return code;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        u = Math.min(getWidth(), getHeight()) / 100f;
        path.reset();
        path.addCircle(50 * u, 50 * u, 50 * u, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(path);
        canvas.drawColor(BACK[part[0]]);
        int style = part[2], hair = HAIR[part[3]], extra = part[5];
        if (style == 1) round(canvas, 24, 26, 76, 82, 22, hair);
        round(canvas, 17, 74, 83, 125, 28, OUTFIT[part[4]]);
        round(canvas, 42, 60, 58, 80, 7, Ui.mix(SKIN[part[1]], 0xFF000000, 0.88f));
        circle(canvas, 50, 45, 23, SKIN[part[1]]);
        if (style < 3) segment(canvas, 26, 20, 74, 68, 188, 164, hair);
        if (style == 2) circle(canvas, 50, 18, 10, hair);
        if (style == 3) {
            for (int a = 185; a <= 355; a += 34) {
                circle(canvas, 50 + 21 * (float) Math.cos(Math.toRadians(a)),
                        45 + 21 * (float) Math.sin(Math.toRadians(a)), 9, hair);
            }
        }
        if (style == 4) {
            paint.setColor(hair);
            path.reset();
            path.moveTo(27 * u, 40 * u);
            float[] tips = {27, 20, 38, 27, 44, 12, 52, 24, 63, 13, 65, 27, 76, 22, 73, 40};
            for (int i = 0; i < tips.length; i += 2) path.lineTo(tips[i] * u, tips[i + 1] * u);
            path.quadTo(50 * u, 26 * u, 27 * u, 40 * u);
            canvas.drawPath(path, paint);
        }
        circle(canvas, 41, 47, 2.8f, 0xFF17171A);
        circle(canvas, 59, 47, 2.8f, 0xFF17171A);
        arc(canvas, 42, 46, 58, 61, 35, 110, 2.6f, 0xFF17171A);
        if (extra == 1) {
            arc(canvas, 34, 40, 48, 54, 0, 360, 2.2f, 0xFF17171A);
            arc(canvas, 52, 40, 66, 54, 0, 360, 2.2f, 0xFF17171A);
            arc(canvas, 46, 43, 54, 49, 200, 140, 2.2f, 0xFF17171A);
        } else if (extra == 4) {
            frame(canvas, 33, 41, 48, 53);
            frame(canvas, 52, 41, 67, 53);
            frame(canvas, 48, 45, 52, 45.5f);
        } else if (extra == 2) {
            arc(canvas, 23, 17, 77, 73, 180, 180, 5, 0xFF17171A);
            round(canvas, 20, 39, 30, 58, 4, 0xFF334155);
            round(canvas, 70, 39, 80, 58, 4, 0xFF334155);
        } else if (extra == 3) {
            segment(canvas, 26, 17, 74, 59, 180, 180, 0xFFE5484D);
            round(canvas, 50, 34, 87, 40, 3, 0xFFB91C1C);
        }
        canvas.restore();
    }

    private void circle(Canvas c, float x, float y, float r, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawCircle(x * u, y * u, r * u, paint);
    }

    private void round(Canvas c, float l, float t, float r, float b, float corner, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        box.set(l * u, t * u, r * u, b * u);
        c.drawRoundRect(box, corner * u, corner * u, paint);
    }

    private void segment(Canvas c, float l, float t, float r, float b, float from, float sweep, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        box.set(l * u, t * u, r * u, b * u);
        c.drawArc(box, from, sweep, false, paint);
    }

    private void arc(Canvas c, float l, float t, float r, float b, float from, float sweep, float width, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(width * u);
        paint.setColor(color);
        box.set(l * u, t * u, r * u, b * u);
        c.drawArc(box, from, sweep, false, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void frame(Canvas c, float l, float t, float r, float b) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.2f * u);
        paint.setColor(0xFF17171A);
        box.set(l * u, t * u, r * u, b * u);
        c.drawRoundRect(box, 3 * u, 3 * u, paint);
        paint.setStyle(Paint.Style.FILL);
    }
}
