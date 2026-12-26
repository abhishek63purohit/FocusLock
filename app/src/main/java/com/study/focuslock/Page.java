package com.study.focuslock;

import android.widget.LinearLayout;

/** One tab. */
abstract class Page {
    final MainActivity a;

    Page(MainActivity activity) { a = activity; }

    /** The glow colour of this tab. */
    abstract int color(Session s);

    abstract void build(LinearLayout page);

    void arrive() { }

    void leave() { }

    void tick(Session s) { }

    final void header(LinearLayout page, String title, String subtitle) {
        page.addView(Ui.bold(a, title, 28, Ui.TEXT));
        page.addView(Ui.text(a, subtitle, 14, Ui.MUTED));
    }
}
