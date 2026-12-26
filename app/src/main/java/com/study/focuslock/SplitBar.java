package com.study.focuslock;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** A horizontal bar split into parts, with a small gap between them. Also used as a progress line. */
final class SplitBar extends View {
    private final long[] parts;
    private final int[] colors;
    private final long total;
    private final int height;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    SplitBar(Context c, long[] parts, int[] colors, long total, int height) {
        super(c);
        this.parts = parts;
        this.colors = colors;
        this.total = total;
        this.height = height;
    }

    static SplitBar progress(Context c, long value, long total, int color) {
        return new SplitBar(c, new long[]{value}, new int[]{color}, total, 8);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), Ui.dp(getContext(), height));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float radius = getHeight() / 2f, gap = Ui.dp(getContext(), 2), x = 0;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.RAISED);
        box.set(0, 0, getWidth(), getHeight());
        canvas.drawRoundRect(box, radius, radius, paint);
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] <= 0 || total <= 0) continue;
            float width = Math.min(getWidth() - x, getWidth() * (parts[i] / (float) total));
            if (width <= gap) continue;
            paint.setColor(colors[i]);
            box.set(x, 0, x + width - (parts.length > 1 ? gap : 0), getHeight());
            canvas.drawRoundRect(box, radius, radius, paint);
            x += width;
        }
    }
}
