package com.study.focuslock;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** The animated countdown ring. Its colour follows what is happening. */
final class RingView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float shown = 0, goal = 1;
    private int color = Ui.ACCENT;
    private String time = "", label = "";
    private ValueAnimator animator;

    RingView(Context c) { super(c); }

    /** Today's focused time against the daily goal. */
    void goal(long done, long target) {
        color = done >= target ? Ui.GOOD : Ui.ACCENT;
        time = StatsMath.duration(done);
        label = "of " + StatsMath.duration(target) + " goal";
        moveTo(Math.min(1f, done / (float) target));
    }

    void set(Session s) {
        color = Ui.stateColor(s);
        time = Engine.clock(s.emergency ? s.emergencyLeftMs : s.remainingMs);
        label = s.emergency ? "Emergency" : s.inBreak ? "Break" : s.paused ? "Paused" : "Focus";
        moveTo(s.totalMs > 0 ? Math.min(1f, s.remainingMs / (float) s.totalMs) : 0);
    }

    private void moveTo(float target) {
        goal = target;
        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(shown, goal);
        animator.setDuration(600);
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                shown = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        shown = goal;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), Ui.dp(getContext(), 272));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Context c = getContext();
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float outer = Ui.dp(c, 130), inner = outer - Ui.dp(c, 18);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.alpha(color, 0x14));
        canvas.drawCircle(cx, cy, inner - Ui.dp(c, 12), paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Ui.dp(c, 4));
        int ticks = 60, lit = Math.round(shown * ticks);
        for (int i = 0; i < ticks; i++) {
            double angle = Math.PI * 2 * i / ticks - Math.PI / 2;
            float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
            float from = i % 5 == 0 ? inner - Ui.dp(c, 5) : inner;
            paint.setColor(i < lit ? Ui.mix(Ui.lighten(color), color, i / (float) ticks) : Ui.RAISED);
            canvas.drawLine(cx + cos * from, cy + sin * from, cx + cos * outer, cy + sin * outer, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(Ui.TEXT);
        paint.setTextSize(Ui.dp(c, time.length() > 5 ? 42 : 58));
        paint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        canvas.drawText(time, cx, cy + Ui.dp(c, 14), paint);
        paint.setColor(color);
        paint.setTextSize(Ui.dp(c, 15));
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        canvas.drawText(label, cx, cy + Ui.dp(c, 46), paint);
    }
}
