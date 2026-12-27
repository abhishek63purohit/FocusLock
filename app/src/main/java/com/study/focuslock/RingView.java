package com.study.focuslock;

import android.graphics.SweepGradient;
import android.graphics.Shader;
import android.graphics.RectF;
import android.graphics.RadialGradient;
import android.graphics.Matrix;
import android.graphics.BlurMaskFilter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** The animated countdown ring. Its colour follows what is happening. */
final class RingView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private float shown = 0, goal = 1;
    private int color = Ui.ACCENT;
    private String time = "", label = "";
    private ValueAnimator animator;

    RingView(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_SOFTWARE, null);   // blur is only drawn this way on all phones
    }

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
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), Ui.dp(getContext(), 290));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Context c = getContext();
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float radius = Ui.dp(c, 104), width = Ui.dp(c, 16);
        box.set(cx - radius, cy - radius, cx + radius, cy + radius);

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy, radius,
                new int[]{Ui.alpha(color, 0x38), Ui.alpha(color, 0)}, null, Shader.TileMode.CLAMP));
        paint.setColor(0xFF000000);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(width);
        paint.setColor(Ui.alpha(Ui.RAISED, 0xAA));
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setMaskFilter(new BlurMaskFilter(Ui.dp(c, 16), BlurMaskFilter.Blur.NORMAL));
        paint.setColor(Ui.alpha(color, 0x3C));
        canvas.drawCircle(cx, cy, radius, paint);
        if (shown > 0.001f) {
            paint.setStrokeWidth(width * 1.3f);
            paint.setColor(Ui.alpha(color, 0xD0));
            canvas.drawArc(box, -90, 360 * shown, false, paint);
        }
        paint.setMaskFilter(null);

        if (shown > 0.001f) {
            SweepGradient sweep = new SweepGradient(cx, cy, new int[]{color, Ui.lighten(color), color}, null);
            Matrix turn = new Matrix();
            turn.setRotate(-90, cx, cy);
            sweep.setLocalMatrix(turn);
            paint.setShader(sweep);
            paint.setColor(0xFF000000);
            paint.setStrokeWidth(width * 0.8f);
            canvas.drawArc(box, -90, 360 * shown, false, paint);
            paint.setShader(null);

            double angle = Math.PI * 2 * shown - Math.PI / 2;
            float x = cx + radius * (float) Math.cos(angle), y = cy + radius * (float) Math.sin(angle);
            paint.setStyle(Paint.Style.FILL);
            paint.setMaskFilter(new BlurMaskFilter(Ui.dp(c, 7), BlurMaskFilter.Blur.NORMAL));
            paint.setColor(0xCCFFFFFF);
            canvas.drawCircle(x, y, Ui.dp(c, 8), paint);
            paint.setMaskFilter(null);
            paint.setColor(0xFFFFFFFF);
            canvas.drawCircle(x, y, Ui.dp(c, 4), paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(Ui.TEXT);
        paint.setTextSize(Ui.dp(c, time.length() > 5 ? 40 : 54));
        paint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        canvas.drawText(time, cx, cy + Ui.dp(c, 14), paint);
        paint.setColor(color);
        paint.setTextSize(Ui.dp(c, 15));
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        canvas.drawText(label, cx, cy + Ui.dp(c, 46), paint);
    }
}
