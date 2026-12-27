package com.study.focuslock;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.SweepGradient;
import android.graphics.Matrix;
import android.view.View;

/** The animated countdown ring. Its colour follows what is happening. */
final class RingView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private float shown = 0, goal = 1, pulse = 0;
    private int color = Ui.ACCENT;
    private String time = "", label = "";
    private ValueAnimator animator;

    RingView(Context c) { super(c); }

    /** Today's focused time against the daily goal. */
    void goal(long done, long target) {
        color = done >= target ? Ui.GOOD : Ui.ACCENT;
        time = StatsMath.duration(done);
        label = "GOAL " + StatsMath.duration(target);
        goal = Math.min(1f, done / (float) target);
        invalidate();
    }

    void set(Session s) {
        color = Ui.stateColor(s);
        time = Engine.clock(s.emergency ? s.emergencyLeftMs : s.remainingMs);
        label = s.emergency ? "EMERGENCY" : s.inBreak ? "BREAK" : s.paused ? "PAUSED" : "FOCUS";
        goal = s.totalMs > 0 ? Math.min(1f, s.remainingMs / (float) s.totalMs) : 0;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(2400);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                pulse = (Float) a.getAnimatedValue();
                shown += (goal - shown) * 0.08f;
                invalidate();
            }
        });
        animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), Ui.dp(getContext(), 260));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, radius = Ui.dp(getContext(), 108);
        float stroke = Ui.dp(getContext(), 14);
        box.set(cx - radius, cy - radius, cx + radius, cy + radius);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor((color & 0x00FFFFFF) | (((int) (18 + 22 * pulse)) << 24));
        canvas.drawCircle(cx, cy, radius + stroke + Ui.dp(getContext(), 6) * pulse, paint);
        paint.setColor(Ui.BACKGROUND);
        canvas.drawCircle(cx, cy, radius, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(Ui.CARD);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setStrokeCap(Paint.Cap.ROUND);
        SweepGradient sweep = new SweepGradient(cx, cy, new int[]{color, Ui.lighten(color), color}, null);
        Matrix turn = new Matrix();
        turn.setRotate(-90, cx, cy);
        sweep.setLocalMatrix(turn);
        paint.setShader(sweep);
        paint.setColor(color);
        canvas.drawArc(box, -90, 360 * shown, false, paint);
        paint.setShader(null);
        paint.setStrokeCap(Paint.Cap.BUTT);

        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(Ui.TEXT);
        paint.setTextSize(Ui.dp(getContext(), time.length() > 5 ? 40 : 52));
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        canvas.drawText(time, cx, cy + Ui.dp(getContext(), 14), paint);
        paint.setColor(color);
        paint.setTextSize(Ui.dp(getContext(), 13));
        canvas.drawText(label, cx, cy + Ui.dp(getContext(), 46), paint);
    }
}
