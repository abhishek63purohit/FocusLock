package com.study.focuslock;

import android.view.WindowInsets;
import android.os.Build;
import android.widget.Switch;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.InsetDrawable;
import java.util.List;
import java.util.ArrayList;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.view.WindowManager;
import android.view.Window;
import android.graphics.drawable.ColorDrawable;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Set;

/** The design system: colours, type, cards, controls and small animations. */
final class Ui {
    static final int LINE = 0x14FFFFFF, TEXT = 0xFFF3F1EA, MUTED = 0xFF9AA0BF, GOOD = 0xFF5AD8B5,
            BAD = 0xFFFF6B6B, WARN = 0xFFFF9457, PURPLE = 0xFFA58BFF, INK = 0xFF14182B;

    static final String[] THEMES = {"Ocean", "Forest", "Violet", "Rose", "Graphite"};
    private static final int[][] LOOKS = {     // background, card, raised, accent
            {0xFF0C1220, 0xFF151E31, 0xFF222E47, 0xFF5B8CFF},
            {0xFF0B1513, 0xFF132220, 0xFF1F3431, 0xFF3FD6A0},
            {0xFF110E1F, 0xFF1C1731, 0xFF2A2347, 0xFF9B7BFF},
            {0xFF170E16, 0xFF241823, 0xFF362536, 0xFFFF6F9F},
            {0xFF0F1115, 0xFF1A1D23, 0xFF292D36, 0xFFE6E9F2}};
    static int BACKGROUND = LOOKS[0][0], CARD = LOOKS[0][1], RAISED = LOOKS[0][2], ACCENT = LOOKS[0][3];

    static int chosenTheme(Context c) {
        return Math.max(0, Math.min(Store.prefs(c).getInt("theme", 0), LOOKS.length - 1));
    }

    static int accentOf(int theme) { return LOOKS[theme][3]; }

    /** Takes effect on everything drawn afterwards. */
    static void theme(Context c) {
        int[] look = LOOKS[chosenTheme(c)];
        BACKGROUND = look[0];
        CARD = look[1];
        RAISED = look[2];
        ACCENT = look[3];
    }

    /** Chart colours, checked to stay apart for colour-blind eyes. */
    static final int PRODUCTIVE = 0xFF3987E5, DISTRACTING = 0xFFE76624, NEUTRAL = 0xFF64748B;

    interface AppTap { void tap(String pkg); }
    interface Pick { void pick(int value); }

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    // ---------------- colours ----------------

    static int stateColor(Session s) {
        if (s.emergency) return WARN;
        if (s.inBreak) return GOOD;
        if (s.paused) return NEUTRAL;
        return s.strict ? PURPLE : ACCENT;
    }

    static int alpha(int color, int alpha) { return (color & 0x00FFFFFF) | (alpha << 24); }

    /** An opaque blend: "share" of the colour over the background. */
    static int mix(int color, int under, float share) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int v = (int) (((color >> shift) & 255) * share + ((under >> shift) & 255) * (1 - share));
            out |= v << shift;
        }
        return out;
    }

    static int lighten(int color) {
        int r = Math.min(255, ((color >> 16) & 255) + 60);
        int g = Math.min(255, ((color >> 8) & 255) + 60);
        int b = Math.min(255, (color & 255) + 60);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Ink background with lamplight of the current colour from the top. */
    static GradientDrawable backdrop(int color) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{mix(color, BACKGROUND, 0.16f), BACKGROUND, BACKGROUND});
    }

    /** Dark text on light colours, light text on dark ones. */
    static int on(int color) {
        int light = (((color >> 16) & 255) * 3 + ((color >> 8) & 255) * 6 + (color & 255)) / 10;
        return light > 135 ? INK : TEXT;
    }

    /** A switch in the app's own shape. */
    static Switch toggle(Context c) {
        Switch s = new Switch(c);
        StateListDrawable thumb = new StateListDrawable(), track = new StateListDrawable();
        for (boolean checked : new boolean[]{true, false}) {
            int[] state = checked ? new int[]{android.R.attr.state_checked} : new int[]{};
            GradientDrawable knob = round(c, checked ? on(ACCENT) : MUTED, 12);
            knob.setSize(dp(c, 22), dp(c, 22));
            thumb.addState(state, new InsetDrawable(knob, dp(c, 4)));
            GradientDrawable rail = round(c, checked ? ACCENT : RAISED, 15);
            rail.setSize(dp(c, 54), dp(c, 30));
            track.addState(state, rail);
        }
        s.setThumbDrawable(thumb);
        s.setTrackDrawable(track);
        s.setBackground(null);
        s.setSwitchMinWidth(dp(c, 54));
        return s;
    }

    static GradientDrawable round(Context c, int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    static GradientDrawable outline(Context c, int fill, int stroke, int radius) {
        GradientDrawable d = round(c, fill, radius);
        d.setStroke(dp(c, 1), stroke);
        return d;
    }

    /** A dashed border, for "add something here" boxes. */
    static GradientDrawable dashed(Context c, int fill, int line, int radius) {
        GradientDrawable d = round(c, fill, radius);
        d.setStroke(dp(c, 2), line, dp(c, 7), dp(c, 5));
        return d;
    }

    static GradientDrawable pill(Context c, int color) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{color, lighten(color)});
        d.setCornerRadius(dp(c, 14));
        return d;
    }

    private static Drawable ripple(Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), content, null);
    }

    // ---------------- layout ----------------

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout line(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setPadding(dp(c, 18), dp(c, 16), dp(c, 18), dp(c, 18));
        l.setBackground(round(c, CARD, 14));
        return l;
    }

    static void add(LinearLayout parent, View child) { add(parent, child, 12); }

    /** Adds a full-width view with a gap above it. */
    static void add(LinearLayout parent, View child, int gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(parent.getContext(), gap);
        parent.addView(child, lp);
    }

    static LinearLayout.LayoutParams fixed(Context c, int width, int height) {
        return new LinearLayout.LayoutParams(dp(c, width), dp(c, height));
    }

    static LinearLayout.LayoutParams grow() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
    }

    static LinearLayout.LayoutParams weight(Context c) {
        LinearLayout.LayoutParams lp = grow();
        lp.leftMargin = lp.rightMargin = dp(c, 4);
        return lp;
    }

    static LinearLayout row(Context c, View... children) {
        LinearLayout l = new LinearLayout(c);
        for (View v : children) l.addView(v, weight(c));
        return l;
    }

    // ---------------- text ----------------

    static Typeface REGULAR, BOLD;

    /** Android 15 and later draw under the status and navigation bars, so pad the content clear. */
    static void clearOfBars(View view) {
        if (Build.VERSION.SDK_INT < 35) return;
        final int left = view.getPaddingLeft(), top = view.getPaddingTop(), right = view.getPaddingRight(),
                bottom = view.getPaddingBottom();
        view.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            v.setPadding(left + bars.left, top + bars.top, right + bars.right, bottom + bars.bottom);
            return WindowInsets.CONSUMED;
        });
    }

    static void fonts(Context c) {
        REGULAR = font(c, 500);
        BOLD = font(c, 750);
    }

    private static Typeface font(Context c, int weight) {
        return new Typeface.Builder(c.getAssets(), "manrope.ttf")
                .setFontVariationSettings("'wght' " + weight).build();
    }

    static TextView text(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTypeface(REGULAR);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setPadding(0, dp(c, 2), 0, dp(c, 2));
        return t;
    }

    static TextView bold(Context c, String s, int sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(BOLD);
        return t;
    }

    static TextView heading(Context c, String s) { return bold(c, s, 16, TEXT); }

    static TextView centered(TextView t) {
        t.setGravity(Gravity.CENTER);
        return t;
    }

    // ---------------- controls ----------------

    /** Buttons shrink a little while pressed. */
    static void springy(View v) {
        v.setOnTouchListener((view, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80).start();
            else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            }
            return false;
        });
    }

    private static TextView clickable(Context c, String s, int sp, int color, Drawable back, Runnable action) {
        TextView b = centered(bold(c, s, sp, color));
        b.setPadding(dp(c, 14), dp(c, 13), dp(c, 14), dp(c, 13));
        b.setBackground(ripple(back));
        b.setOnClickListener(v -> action.run());
        springy(b);
        return b;
    }

    /** The one main action on a screen. */
    static TextView primary(Context c, String s, int color, Runnable action) {
        TextView b = clickable(c, s, 17, on(color), pill(c, color), action);
        b.setPadding(dp(c, 16), dp(c, 17), dp(c, 16), dp(c, 17));
        return b;
    }

    static TextView button(Context c, String s, int color, Runnable action) {
        return clickable(c, s, 14, on(color), round(c, color, 11), action);
    }

    /** A quiet, outlined button for secondary and destructive actions. */
    static TextView ghost(Context c, String s, int color, Runnable action) {
        return clickable(c, s, 14, color, outline(c, 0x00000000, alpha(color, 0x66), 11), action);
    }

    static TextView chip(Context c, String s, boolean selected, int color, Runnable action) {
        TextView b = clickable(c, s, 13, selected ? TEXT : MUTED,
                selected ? outline(c, alpha(color, 0x40), color, 10) : outline(c, BACKGROUND, LINE, 10), action);
        b.setPadding(dp(c, 6), dp(c, 11), dp(c, 6), dp(c, 11));
        return b;
    }

    /** A row of joined options; one is selected. */
    static LinearLayout segmented(Context c, String[] names, int selected, int color, Pick pick) {
        LinearLayout bar = new LinearLayout(c);
        bar.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
        bar.setBackground(round(c, BACKGROUND, 12));
        final TextView[] parts = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            parts[i] = centered(bold(c, names[i], 13, i == selected ? on(color) : MUTED));
            parts[i].setPadding(dp(c, 4), dp(c, 10), dp(c, 4), dp(c, 10));
            parts[i].setBackground(round(c, i == selected ? color : 0x00000000, 9));
            parts[i].setOnClickListener(v -> {
                for (int j = 0; j < parts.length; j++) {
                    parts[j].setTextColor(j == index ? on(color) : MUTED);
                    parts[j].setBackground(round(c, j == index ? color : 0x00000000, 9));
                }
                pick.pick(index);
            });
            bar.addView(parts[i], grow());
        }
        return bar;
    }

    /** Label on the left, minus / value / plus on the right. Tap the value to type it. */
    static LinearLayout stepper(Context c, String label, String unit, int value, int min, int max, int step,
                                Pick pick) {
        LinearLayout row = line(c);
        row.addView(text(c, label, 15, TEXT), grow());
        TextView minus = round(c, "−", () -> pick.pick(Math.max(min, value - step)));
        TextView plus = round(c, "+", () -> pick.pick(Math.min(max, value + step)));
        TextView number = centered(bold(c, amount(value, unit), 16, TEXT));
        number.setBackground(round(c, BACKGROUND, 10));
        number.setPadding(0, dp(c, 8), 0, dp(c, 8));
        number.setOnClickListener(v -> type(c, label, unit, value, min, max, pick));
        row.addView(minus, fixed(c, 40, 40));
        row.addView(number, new LinearLayout.LayoutParams(dp(c, 100), LinearLayout.LayoutParams.WRAP_CONTENT));
        row.addView(plus, fixed(c, 40, 40));
        row.setPadding(0, dp(c, 6), 0, dp(c, 6));
        return row;
    }

    private static TextView round(Context c, String s, Runnable action) {
        TextView b = clickable(c, s, 20, TEXT, round(c, RAISED, 20), action);
        b.setPadding(0, 0, 0, 0);
        return b;
    }

    /** "25 min", "2 h", "2 h 30 min", "1 day", "4". */
    static String amount(int value, String unit) {
        if (unit.equals(" min") && value >= 60) {
            return value / 60 + " h" + (value % 60 == 0 ? "" : " " + value % 60 + " min");
        }
        if (value == 1 && unit.endsWith("s")) return value + unit.substring(0, unit.length() - 1);
        return value + unit;
    }

    /** A panel that slides up from the bottom of the screen. */
    static Dialog sheet(Context c, LinearLayout box) {
        Dialog sheet = new Dialog(c);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll = new ScrollView(c);
        box.setPadding(dp(c, 18), dp(c, 12), dp(c, 18), dp(c, 24));
        View handle = new View(c);
        handle.setBackground(round(c, RAISED, 3));
        LinearLayout column = column(c);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams lp = fixed(c, 44, 5);
        lp.topMargin = dp(c, 10);
        column.addView(handle, lp);
        add(column, box, 0);
        scroll.addView(column);
        GradientDrawable back = round(c, BACKGROUND, 0);
        float r = dp(c, 18);
        back.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        scroll.setBackground(back);
        clearOfBars(scroll);
        sheet.setContentView(scroll);
        Window w = sheet.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setGravity(Gravity.BOTTOM);
        w.setWindowAnimations(android.R.style.Animation_InputMethod);
        sheet.show();
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        return sheet;
    }

    /** The one picker for every number and time: slider, fine steps and quick choices. */
    static void type(Context c, String label, String unit, int value, int min, int max, Pick pick) {
        final boolean time = unit.equals(" min");
        final int snap = time && max > 120 ? 5 : 1;
        final int[] chosen = {value};
        LinearLayout box = column(c);
        Dialog dialog = sheet(c, box);
        box.addView(centered(bold(c, label, 17, MUTED)));
        TextView number = centered(bold(c, "", 42, TEXT));
        add(box, number, 10);
        SeekBar bar = new SeekBar(c);
        bar.setMax(max - min);
        bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(lighten(ACCENT)));

        int[] offers = time ? (max <= 60 ? new int[]{5, 10, 15, 30} : new int[]{25, 60, 120, 180})
                : max > 24 ? new int[]{1, 3, 7, 30} : min == 0 ? new int[]{0, 1, 3, 5} : new int[]{1, 2, 4, 8};
        LinearLayout quick = new LinearLayout(c);
        List<TextView> chips = new ArrayList<>();
        List<Integer> values = new ArrayList<>();

        Runnable show = () -> {
            number.setText(amount(chosen[0], unit));
            for (int i = 0; i < chips.size(); i++) {
                boolean on = values.get(i) == chosen[0];
                chips.get(i).setTextColor(on ? TEXT : MUTED);
                chips.get(i).setBackground(on ? outline(c, alpha(ACCENT, 0x40), ACCENT, 10)
                        : outline(c, CARD, LINE, 10));
            }
        };
        Pick set = v -> {
            chosen[0] = Math.max(min, Math.min(max, v));
            bar.setProgress(chosen[0] - min);
            show.run();
        };
        for (int offer : offers) {
            if (offer < min || offer > max) continue;
            TextView chip = chip(c, amount(offer, unit), false, ACCENT, () -> set.pick(offer));
            chips.add(chip);
            values.add(offer);
            quick.addView(chip, weight(c));
        }
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int progress, boolean byHand) {
                if (!byHand) return;
                chosen[0] = Math.max(min, Math.min(max, Math.round((min + progress) / (float) snap) * snap));
                show.run();
            }

            public void onStartTrackingTouch(SeekBar s) { }

            public void onStopTrackingTouch(SeekBar s) { }
        });
        LinearLayout slide = line(c);
        slide.addView(round(c, "−", () -> set.pick(chosen[0] - 1)), fixed(c, 44, 44));
        slide.addView(bar, grow());
        slide.addView(round(c, "+", () -> set.pick(chosen[0] + 1)), fixed(c, 44, 44));
        add(box, slide, 14);
        add(box, quick, 14);
        add(box, primary(c, "Save", ACCENT, () -> {
            dialog.dismiss();
            pick.pick(chosen[0]);
        }), 18);
        add(box, ghost(c, "Cancel", MUTED, dialog::dismiss), 10);
        set.pick(value);
    }

    /** A short coloured label, e.g. STRICT. */
    static TextView tag(Context c, String s, int color) {
        TextView t = bold(c, s, 11, lighten(color));
        t.setPadding(dp(c, 9), dp(c, 3), dp(c, 9), dp(c, 3));
        t.setBackground(round(c, alpha(color, 0x33), 7));
        return t;
    }

    /** An icon on a soft coloured square. */
    static IconView badge(Context c, int shape, int color) {
        IconView icon = new IconView(c, shape, lighten(color));
        icon.setBackground(round(c, alpha(color, 0x33), 11));
        return icon;
    }

    // ---------------- apps ----------------

    static ImageView icon(Context c, String pkg) {
        ImageView image = new ImageView(c);
        try {
            image.setImageDrawable(c.getPackageManager().getApplicationIcon(pkg));
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            image.setImageResource(R.drawable.ic_lock);
        }
        return image;
    }

    /** App icons, four to a row. */
    static LinearLayout appGrid(Context c, Set<String> packages, AppTap tap) {
        LinearLayout grid = column(c);
        LinearLayout row = null;
        int count = 0;
        for (final String pkg : Apps.selectable(c)) {
            if (!packages.contains(pkg)) continue;
            if (count % 4 == 0) {
                row = new LinearLayout(c);
                grid.addView(row);
            }
            LinearLayout cell = column(c);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(c, 2), dp(c, 10), dp(c, 2), dp(c, 6));
            cell.addView(icon(c, pkg), fixed(c, 52, 52));
            TextView name = centered(text(c, Apps.label(c, pkg), 11, MUTED));
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            cell.addView(name);
            cell.setOnClickListener(v -> tap.tap(pkg));
            springy(cell);
            row.addView(cell, grow());
            count++;
        }
        while (row != null && count % 4 != 0) {
            row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
            count++;
        }
        if (count == 0) grid.addView(text(c, "No apps selected. Choose them on the Apps tab before a session.", 13, MUTED));
        return grid;
    }

    // ---------------- motion and formatting ----------------

    /** Cards slide up one after another. */
    static void enter(LinearLayout page) {
        for (int i = 0; i < page.getChildCount(); i++) {
            View v = page.getChildAt(i);
            v.setAlpha(0f);
            v.setTranslationY(dp(page.getContext(), 20));
            v.animate().alpha(1f).translationY(0).setStartDelay(Math.min(i, 8) * 35L).setDuration(260).start();
        }
    }

    static String left(long ms) {
        long minutes = Math.max(0, (ms + 59_999) / 60_000);
        if (minutes >= 1440) return (minutes / 1440) + " d " + (minutes % 1440 / 60) + " h";
        return minutes >= 60 ? (minutes / 60) + " h " + (minutes % 60) + " min" : minutes + " min";
    }
}
