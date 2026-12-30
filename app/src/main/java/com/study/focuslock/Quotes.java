package com.study.focuslock;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A short line of encouragement on a small card that slides in, then leaves by itself. */
final class Quotes {
    private static final String[] LINES = {
            "Start with one page. The rest gets easier.",
            "Your future self is built in quiet hours like this one.",
            "You don’t need to feel ready. You only need to begin.",
            "One chapter today beats ten planned for tomorrow.",
            "The phone can wait. Your goal is counting on you.",
            "Small sessions, repeated, become big results.",
            "A hard topic is just one you haven’t met enough times.",
            "Study now, so that rest feels earned.",
            "Slow progress is still progress. Keep your seat.",
            "Every time you stay, focusing gets a little easier.",
            "Mistakes in practice are marks saved in the exam.",
            "Today’s effort is quiet. Your result won’t be."};

    private static View showing;

    /** A new line each time, in turn. */
    static String next(android.content.Context c) {
        int i = Store.prefs(c).getInt("quote", 0) % LINES.length;
        Store.prefs(c).edit().putInt("quote", i + 1).apply();
        return LINES[i];
    }

    /** Only where the screen reaches under the status bar. */
    private static int statusBar(Activity a) {
        int id = a.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return android.os.Build.VERSION.SDK_INT >= 35 && id > 0 ? a.getResources().getDimensionPixelSize(id) : 0;
    }

    static void show(Activity a) {
        final FrameLayout host = a.findViewById(android.R.id.content);
        if (showing != null && showing.getParent() == host) return;

        final LinearLayout card = Ui.line(a);
        card.setPadding(Ui.dp(a, 18), Ui.dp(a, 16), Ui.dp(a, 20), Ui.dp(a, 18));
        GradientDrawable back = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Ui.mix(Ui.ACCENT, Ui.CARD, 0.22f), Ui.mix(Ui.PURPLE, Ui.CARD, 0.14f)});
        back.setCornerRadius(Ui.dp(a, 14));
        back.setStroke(Ui.dp(a, 1), Ui.alpha(Ui.ACCENT, 0x55));
        card.setBackground(back);
        TextView mark = Ui.bold(a, "“", 46, Ui.ACCENT);
        mark.setGravity(Gravity.TOP);
        card.addView(mark);
        TextView text = Ui.text(a, next(a), 16, Ui.TEXT);
        text.setLineSpacing(0, 1.2f);
        text.setPadding(Ui.dp(a, 14), 0, 0, 0);
        card.addView(text, Ui.grow());
        card.setElevation(Ui.dp(a, 14));

        FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        place.setMargins(Ui.dp(a, 14), Ui.dp(a, 76) + statusBar(a), Ui.dp(a, 14), 0);
        host.addView(card, place);
        showing = card;

        card.setAlpha(0f);
        card.setTranslationY(-Ui.dp(a, 48));
        card.animate().alpha(1f).translationY(0).setStartDelay(300).setDuration(500).start();
        final Runnable close = () -> card.animate().alpha(0f).translationY(-Ui.dp(a, 48)).setStartDelay(0)
                .setDuration(300).withEndAction(() -> host.removeView(card)).start();
        card.setOnClickListener(v -> close.run());
        card.postDelayed(close, 6000);
    }
}
