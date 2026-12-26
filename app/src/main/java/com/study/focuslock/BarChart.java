package com.study.focuslock;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Seven days of screen time with focus time beside it. Bars grow in. */
final class BarChart extends View {
    private final long[] screen, focus;
    private final String[] labels;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bar = new RectF();
    private float grow = 0;

    BarChart(Context c, long[] screen, long[] focus, String[] labels) {
        super(c);
        this.screen = screen;
        this.focus = focus;
        this.labels = labels;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(700);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator v) {
                grow = (Float) v.getAnimatedValue();
                invalidate();
            }
        });
        a.start();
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
        float radius = Ui.dp(getContext(), 4);
        paint.setTextSize(Ui.dp(getContext(), 12));
        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < screen.length; i++) {
            float x = slot * i;
            paint.setColor(0xFF51607A);
            bar.set(x + slot * 0.18f, base - base * grow * screen[i] / max, x + slot * 0.48f, base);
            canvas.drawRoundRect(bar, radius, radius, paint);
            paint.setColor(Ui.MUTED);
            canvas.drawText(labels[i], x + slot / 2, getHeight() - Ui.dp(getContext(), 6), paint);
            paint.setColor(Ui.ACCENT);
            bar.set(x + slot * 0.52f, base - base * grow * focus[i] / max, x + slot * 0.82f, base);
            canvas.drawRoundRect(bar, radius, radius, paint);
        }
    }
}
