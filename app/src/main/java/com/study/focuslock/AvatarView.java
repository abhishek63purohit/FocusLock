package com.study.focuslock;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import java.util.List;

/** A hand-drawn character. All its choices fit in one number, so no picture is ever uploaded. */
final class AvatarView extends View {
    static final int HAIR = 0, BODY = 1, FACE = 2, EXTRA = 3, BACK = 4, SKIN = 5;
    static final String[] LAYERS = {"Hair Style", "Body", "Face", "Accessories", "Background", "Skin"};
    static final int[] SIZES = {14, 14, 9, 7, 8, 5};   // 493,920 looks: below the database limit

    private static final int[] BACKS = {0xFFC83C7F, 0xFF0F9D9A, 0xFFF5B700, 0xFF1E6B47, 0xFF2F6FEB, 0xFFF26B3A,
            0xFF6D4BD8, 0xFF3A3A46};
    private static final int[] SKINS = {0xFFFFDBB4, 0xFFEDB98A, 0xFFD08B5B, 0xFFAE5D29, 0xFF7A4A30};

    /** Parts of the drawing to show: left, top, width, height. */
    private static final float[] ROUND = {80, -20, 800, 800}, BUST = {0, -60, 950, 1270},
            HEAD = {100, -60, 760, 760}, TORSO = {20, 350, 940, 940};

    private int[] part;
    private final float[] view;
    private final boolean circle, background;
    private final int only;   // for a choice card: which layer is on offer, or -1 for the whole person
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();

    private AvatarView(Context c, int code, float[] view, boolean circle, boolean background, int only) {
        super(c);
        part = decode(code);
        this.view = view;
        this.circle = circle;
        this.background = background;
        this.only = only;
    }

    /** The round picture used in rankings. */
    AvatarView(Context c, int code) { this(c, code, ROUND, true, true, -1); }

    /** The large picture in the editor. */
    static AvatarView preview(Context c, int code) { return new AvatarView(c, code, BUST, false, true, -1); }

    /** One choice in the editor's grid. */
    static AvatarView choice(Context c, int[] parts, int layer) {
        return new AvatarView(c, encode(parts), layer == BODY ? TORSO : HEAD, false, layer == BACK, layer);
    }

    void show(int code) {
        part = decode(code);
        invalidate();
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
        float w = getWidth(), h = getHeight(), scale = Math.min(w / view[2], h / view[3]);
        canvas.save();
        if (circle) {
            clip.reset();
            clip.addCircle(w / 2, h / 2, Math.min(w, h) / 2, Path.Direction.CW);
            canvas.clipPath(clip);
        }
        if (background) canvas.drawColor(BACKS[part[BACK]]);
        canvas.translate((w - view[2] * scale) / 2 - view[0] * scale, (h - view[3] * scale) / 2 - view[1] * scale);
        canvas.scale(scale, scale);
        if (only == BODY) {
            draw(canvas, "body", part[BODY]);
        } else {
            if (only < 0) draw(canvas, "body", part[BODY]);
            draw(canvas, "hair", part[HAIR]);
            draw(canvas, "face", part[FACE]);
            if (part[EXTRA] > 0) draw(canvas, "accessory", part[EXTRA] - 1);
        }
        canvas.restore();
    }

    private void draw(Canvas canvas, String layer, int option) {
        List<List<Peeps.Shape>> options = Peeps.layer(getContext(), layer);
        if (option >= options.size()) return;
        for (Peeps.Shape s : options.get(option)) {
            paint.setColor(s.color == 0 ? SKINS[part[SKIN]] : s.color);
            canvas.drawPath(s.path, paint);
        }
    }
}
