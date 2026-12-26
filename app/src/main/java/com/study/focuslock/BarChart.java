package com.study.focuslock;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Seven days of screen time with focus time beside it. */
final class BarChart extends View {
    private final long[] screen, focus;
    private final String[] labels;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    BarChart(Context c, long[] screen, long[] focus, String[] labels) {
        super(c);
        this.screen = screen;
        this.focus = focus;
        this.labels = labels;
        setMinimumHeight(Ui.dp(c, 160));
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), Ui.dp(getContext(), 160));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long max = 1;
        for (int i = 0; i < screen.length; i++) max = Math.max(max, Math.max(screen[i], focus[i]));
        float slot = getWidth() / (float) screen.length;
        float base = getHeight() - Ui.dp(getContext(), 24);
        paint.setTextSize(Ui.dp(getContext(), 12));
        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < screen.length; i++) {
            float x = slot * i;
            paint.setColor(Ui.MUTED);
            canvas.drawRect(x + slot * 0.18f, base - base * screen[i] / max, x + slot * 0.48f, base, paint);
            canvas.drawText(labels[i], x + slot / 2, getHeight() - Ui.dp(getContext(), 6), paint);
            paint.setColor(Ui.ACCENT);
            canvas.drawRect(x + slot * 0.52f, base - base * focus[i] / max, x + slot * 0.82f, base, paint);
        }
    }
}
