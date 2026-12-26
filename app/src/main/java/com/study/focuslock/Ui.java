package com.study.focuslock;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Set;

/** The look of the app: colours, cards, buttons and small animations. */
final class Ui {
    static final int BACKGROUND = 0xFF0B0F17, CARD = 0xFF182131, TEXT = 0xFFF4F7FB, MUTED = 0xFF93A1B8,
            ACCENT = 0xFF4F7CFF, GOOD = 0xFF22C58B, BAD = 0xFFE5534B, WARN = 0xFFE08A1E, PURPLE = 0xFF8B5CF6;

    interface AppTap { void tap(String pkg); }

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static int stateColor(Session s) {
        if (s.emergency) return WARN;
        if (s.inBreak) return GOOD;
        if (s.paused) return 0xFF64748B;
        return s.strict ? PURPLE : ACCENT;
    }

    static int lighten(int color) {
        int r = Math.min(255, ((color >> 16) & 255) + 70);
        int g = Math.min(255, ((color >> 8) & 255) + 70);
        int b = Math.min(255, (color & 255) + 70);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Dark background with a soft glow of the current colour at the top. */
    static GradientDrawable backdrop(int color) {
        int top = 0xFF000000 | ((((color >> 16) & 255) / 4) << 16) | ((((color >> 8) & 255) / 4) << 8)
                | ((color & 255) / 4 + 10);
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, BACKGROUND, BACKGROUND});
    }

    private static GradientDrawable round(Context c, int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    static Drawable pill(Context c, int color) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{color, lighten(color)});
        d.setCornerRadius(dp(c, 40));
        return d;
    }

    private static Drawable touch(Context c, int color) {
        return new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), round(c, color, 16), null);
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout page(Context c) {
        LinearLayout l = column(c);
        l.setPadding(dp(c, 18), dp(c, 40), dp(c, 18), dp(c, 28));
        return l;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 16));
        l.setBackground(round(c, CARD, 22));
        return l;
    }

    /** Adds a view with a gap above it. */
    static void add(LinearLayout parent, View child) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(parent.getContext(), 12);
        parent.addView(child, lp);
    }

    static LinearLayout.LayoutParams weight(Context c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        lp.leftMargin = lp.rightMargin = dp(c, 3);
        return lp;
    }

    static LinearLayout row(Context c, View... children) {
        LinearLayout l = new LinearLayout(c);
        for (View v : children) l.addView(v, weight(c));
        return l;
    }

    static TextView text(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setPadding(0, dp(c, 4), 0, dp(c, 4));
        return t;
    }

    static TextView heading(Context c, String s) {
        TextView t = text(c, s, 18, TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static TextView button(Context c, String s, int color, final Runnable action) {
        TextView b = text(c, s, 15, TEXT);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 10), dp(c, 14), dp(c, 10), dp(c, 14));
        b.setBackground(touch(c, color));
        b.setClickable(true);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { action.run(); }
        });
        return b;
    }

    static void paint(TextView button, int color) { button.setBackground(touch(button.getContext(), color)); }

    static EditText number(Context c, String value) {
        EditText e = new EditText(c);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(value);
        e.setTextColor(TEXT);
        e.setTextSize(22);
        e.setGravity(Gravity.CENTER);
        return e;
    }

    /** A labelled number box, for putting several side by side. */
    static LinearLayout field(Context c, String label, EditText box) {
        LinearLayout l = column(c);
        TextView t = text(c, label, 12, MUTED);
        t.setGravity(Gravity.CENTER);
        l.addView(t);
        l.addView(box);
        return l;
    }

    /** App icons, four to a row. */
    static LinearLayout appGrid(Context c, Set<String> packages, final AppTap tap) {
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
            cell.setPadding(0, dp(c, 10), 0, dp(c, 6));
            cell.addView(icon(c, pkg), new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
            TextView name = text(c, Apps.label(c, pkg), 11, MUTED);
            name.setSingleLine(true);
            name.setGravity(Gravity.CENTER);
            cell.addView(name);
            cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { tap.tap(pkg); }
            });
            row.addView(cell, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            count++;
        }
        while (row != null && count % 4 != 0) {
            row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
            count++;
        }
        if (count == 0) grid.addView(text(c, "No apps selected. Choose them before the next session.", 13, MUTED));
        return grid;
    }

    static ImageView icon(Context c, String pkg) {
        ImageView image = new ImageView(c);
        try {
            image.setImageDrawable(c.getPackageManager().getApplicationIcon(pkg));
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            image.setImageResource(R.drawable.ic_lock);
        }
        return image;
    }

    /** Cards slide up one after another. */
    static void enter(LinearLayout page) {
        for (int i = 0; i < page.getChildCount(); i++) {
            View v = page.getChildAt(i);
            v.setAlpha(0f);
            v.setTranslationY(dp(page.getContext(), 24));
            v.animate().alpha(1f).translationY(0).setStartDelay(i * 40L).setDuration(260).start();
        }
    }

    static String left(long ms) {
        long minutes = Math.max(0, (ms + 59_999) / 60_000);
        if (minutes >= 1440) return (minutes / 1440) + " d " + (minutes % 1440 / 60) + " h";
        return minutes >= 60 ? (minutes / 60) + " h " + (minutes % 60) + " min" : minutes + " min";
    }
}
