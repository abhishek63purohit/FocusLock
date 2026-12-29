package com.study.focuslock;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Line icons drawn in code, so they stay sharp and can take any colour. */
final class IconView extends View {
    static final int CLOCK = 0, GRID = 1, HOURGLASS = 2, BARS = 3, SLIDERS = 4, CHECK = 5, ALERT = 6,
            PLAY = 7, LOCK = 8, GEAR = 9, PEOPLE = 10, GAUGE = 11;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final int shape;
    private int color;

    IconView(Context c, int shape, int color) {
        super(c);
        this.shape = shape;
        this.color = color;
    }

    void color(int value) {
        color = value;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float size = Math.min(Math.min(getWidth(), getHeight()), Ui.dp(getContext(), 24));
        float u = size / 24f, x = (getWidth() - size) / 2f, y = (getHeight() - size) / 2f;
        paint.setColor(color);
        paint.setStrokeWidth(2 * u);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        if (shape == CLOCK) {
            canvas.drawCircle(x + 12 * u, y + 12 * u, 9 * u, paint);
            line(canvas, x, y, u, 12, 7, 12, 12);
            line(canvas, x, y, u, 12, 12, 16, 14);
        } else if (shape == GRID) {
            for (int i = 0; i < 4; i++) {
                float left = x + (i % 2 == 0 ? 3.5f : 13.5f) * u, top = y + (i < 2 ? 3.5f : 13.5f) * u;
                box.set(left, top, left + 7 * u, top + 7 * u);
                canvas.drawRoundRect(box, 2 * u, 2 * u, paint);
            }
        } else if (shape == HOURGLASS) {
            line(canvas, x, y, u, 6, 3, 18, 3);
            line(canvas, x, y, u, 6, 21, 18, 21);
            line(canvas, x, y, u, 7.5f, 4, 16.5f, 20);
            line(canvas, x, y, u, 16.5f, 4, 7.5f, 20);
        } else if (shape == BARS) {
            paint.setStrokeWidth(3.4f * u);
            line(canvas, x, y, u, 5, 19, 5, 13);
            line(canvas, x, y, u, 12, 19, 12, 5);
            line(canvas, x, y, u, 19, 19, 19, 10);
        } else if (shape == SLIDERS) {
            line(canvas, x, y, u, 4, 7, 20, 7);
            line(canvas, x, y, u, 4, 17, 20, 17);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(x + 15 * u, y + 7 * u, 3.2f * u, paint);
            canvas.drawCircle(x + 9 * u, y + 17 * u, 3.2f * u, paint);
        } else if (shape == CHECK) {
            line(canvas, x, y, u, 5, 12.5f, 10, 17);
            line(canvas, x, y, u, 10, 17, 19, 7);
        } else if (shape == ALERT) {
            line(canvas, x, y, u, 12, 5, 12, 14);
            line(canvas, x, y, u, 12, 19, 12, 19);
        } else if (shape == PLAY) {
            line(canvas, x, y, u, 8, 6, 8, 18);
            line(canvas, x, y, u, 8, 6, 18, 12);
            line(canvas, x, y, u, 8, 18, 18, 12);
        } else if (shape == GAUGE) {
            box.set(x + 3 * u, y + 5 * u, x + 21 * u, y + 23 * u);
            canvas.drawArc(box, 150, 240, false, paint);
            line(canvas, x, y, u, 12, 14, 16, 10);
            canvas.drawCircle(x + 12 * u, y + 14 * u, 1.3f * u, paint);
        } else if (shape == PEOPLE) {
            canvas.drawCircle(x + 9 * u, y + 8.5f * u, 3.2f * u, paint);
            canvas.drawCircle(x + 17 * u, y + 9.5f * u, 2.4f * u, paint);
            box.set(x + 3 * u, y + 14 * u, x + 15 * u, y + 24 * u);
            canvas.drawArc(box, 180, 180, false, paint);
            box.set(x + 13 * u, y + 15 * u, x + 21.5f * u, y + 23 * u);
            canvas.drawArc(box, 250, 110, false, paint);
        } else if (shape == GEAR) {
            android.graphics.Path cog = new android.graphics.Path();
            cog.setFillType(android.graphics.Path.FillType.EVEN_ODD);
            float[] turns = {-17, -10, 10, 17}, reach = {7.4f, 10, 10, 7.4f};
            for (int i = 0; i < 32; i++) {
                double angle = Math.toRadians(i / 4 * 45 + turns[i % 4]);
                float px = x + (12 + reach[i % 4] * (float) Math.cos(angle)) * u;
                float py = y + (12 + reach[i % 4] * (float) Math.sin(angle)) * u;
                if (i == 0) cog.moveTo(px, py);
                else cog.lineTo(px, py);
            }
            cog.close();
            cog.addCircle(x + 12 * u, y + 12 * u, 3.4f * u, android.graphics.Path.Direction.CW);
            Paint.Style before = paint.getStyle();
            paint.setStyle(Paint.Style.FILL);
            paint.setPathEffect(new android.graphics.CornerPathEffect(u));
            canvas.drawPath(cog, paint);
            paint.setPathEffect(null);
            paint.setStyle(before);
        } else {
            box.set(x + 5 * u, y + 10 * u, x + 19 * u, y + 21 * u);
            canvas.drawRoundRect(box, 3 * u, 3 * u, paint);
            box.set(x + 8 * u, y + 3 * u, x + 16 * u, y + 13 * u);
            canvas.drawArc(box, 180, 180, false, paint);
        }
    }

    private void line(Canvas c, float x, float y, float u, float x1, float y1, float x2, float y2) {
        c.drawLine(x + x1 * u, y + y1 * u, x + x2 * u, y + y2 * u, paint);
    }
}
