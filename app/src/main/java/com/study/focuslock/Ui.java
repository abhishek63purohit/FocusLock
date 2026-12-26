package com.study.focuslock;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small helpers so the screens stay short. */
final class Ui {
    static final int BACKGROUND = 0xFF101418, CARD = 0xFF1D242C, TEXT = 0xFFF2F5F8,
            MUTED = 0xFF9AA8B5, ACCENT = 0xFF2F81F7, GOOD = 0xFF3FB950, BAD = 0xFFF85149;

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c, View... children) {
        LinearLayout l = new LinearLayout(c);
        for (View v : children) {
            l.addView(v, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        }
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
        t.setPadding(0, dp(c, 20), 0, dp(c, 8));
        return t;
    }

    static Button button(Context c, String s, final Runnable action) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(TEXT);
        b.setBackgroundTintList(ColorStateList.valueOf(CARD));
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { action.run(); }
        });
        return b;
    }

    static CheckBox check(Context c, String s, boolean checked, boolean enabled,
                          CompoundButton.OnCheckedChangeListener listener) {
        CheckBox box = new CheckBox(c);
        box.setText(s);
        box.setTextColor(TEXT);
        box.setTextSize(16);
        box.setChecked(checked);
        box.setEnabled(enabled);
        box.setPadding(dp(c, 8), dp(c, 10), 0, dp(c, 10));
        box.setOnCheckedChangeListener(listener);
        return box;
    }

    static EditText number(Context c, String value) {
        EditText e = new EditText(c);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(value);
        e.setTextColor(TEXT);
        e.setTextSize(20);
        return e;
    }
}
