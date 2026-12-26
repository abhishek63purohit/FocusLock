package com.study.focuslock;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** One series of bars. Tap a bar to select it. An optional dashed line marks the average. */
final class BarChart extends View {
    private final long[] values;
    private final String[] labels;   // null entries are not drawn
    private final int color, height;
    private final long average;
    private final Ui.Pick pick;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bar = new RectF();
    private int selected;
    private float grow = 1;
    private long born;

    BarChart(Context c, long[] values, String[] labels, int selected, int color, long average, int height,
             Ui.Pick pick) {
        super(c);
        this.values = values;
        this.labels = labels;
        this.selected = selected;
        this.color = color;
        this.average = average;
        this.height = height;
        this.pick = pick;
    }

    /** Bars rise from the baseline the next time the chart is drawn. */
    void animateIn() {
        born = android.os.SystemClock.uptimeMillis();
        grow = 0;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), Ui.dp(getContext(), height));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (born > 0) {
            float t = Math.min(1f, (android.os.SystemClock.uptimeMillis() - born) / 500f);
            grow = 1 - (1 - t) * (1 - t);
            if (t < 1) invalidate();
            else born = 0;
        }
        long max = Math.max(1, average);
        for (long v : values) max = Math.max(max, v);
        float slot = getWidth() / (float) values.length;
        float base = getHeight() - Ui.dp(getContext(), 22);
        float room = base - Ui.dp(getContext(), 6);
        float width = Math.min(Ui.dp(getContext(), 24), slot - Ui.dp(getContext(), 3));
        float radius = Math.min(Ui.dp(getContext(), 4), width / 2);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(Ui.dp(getContext(), 11));
        paint.setTextAlign(Paint.Align.CENTER);

        paint.setColor(Ui.LINE);
        canvas.drawRect(0, base, getWidth(), base + Ui.dp(getContext(), 1), paint);

        for (int i = 0; i < values.length; i++) {
            float middle = slot * i + slot / 2;
            float top = base - Math.max(Ui.dp(getContext(), 2), room * grow * values[i] / max);
            paint.setColor(i == selected ? Ui.lighten(color) : Ui.mix(color, Ui.CARD, 0.7f));
            if (values[i] > 0) {
                // rounded at the top, square on the baseline
                bar.set(middle - width / 2, top, middle + width / 2, base);
                canvas.drawRoundRect(bar, radius, radius, paint);
                canvas.drawRect(middle - width / 2, Math.min(base, top + radius), middle + width / 2, base, paint);
            }
            if (labels[i] != null) {
                paint.setColor(i == selected ? Ui.TEXT : Ui.MUTED);
                canvas.drawText(labels[i], middle, getHeight() - Ui.dp(getContext(), 5), paint);
            }
        }
        if (average > 0) {
            float y = base - room * grow * average / max;
            paint.setColor(Ui.alpha(Ui.TEXT, 0x80));
            for (float x = 0; x < getWidth(); x += Ui.dp(getContext(), 9)) {
                canvas.drawRect(x, y, x + Ui.dp(getContext(), 4), y + Ui.dp(getContext(), 1), paint);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (pick == null) return false;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            int i = (int) (e.getX() / (getWidth() / (float) values.length));
            selected = Math.max(0, Math.min(values.length - 1, i));
            invalidate();
            pick.pick(selected);
        }
        return true;
    }
}
