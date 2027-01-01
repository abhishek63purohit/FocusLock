package com.study.focuslock;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Full-screen avatar builder: close and Save on top, a large preview, tabs, and a grid of choices. */
final class AvatarEditor {
    private static final int DARK = 0xFF1C1C1E, PANEL = 0xFF2A2A2D, TILE = 0xFF454549, GREEN = 0xFF2FCB5A,
            WHITE = 0xFFFFFFFF, GREY = 0xFF9A9AA0;

    private final Activity a;
    private final int[] parts;
    private final LinearLayout tabs, grid;
    private final AvatarView preview;
    private int layer;

    static void show(Activity a, int code, Ui.Pick save) { new AvatarEditor(a, code, save); }

    private AvatarEditor(Activity activity, int code, Ui.Pick save) {
        a = activity;
        parts = AvatarView.decode(code);
        final Dialog page = new Dialog(a, android.R.style.Theme_Material_NoActionBar);
        page.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout all = Ui.column(a);
        all.setBackgroundColor(PANEL);
        LinearLayout top = Ui.line(a);
        top.setBackgroundColor(DARK);
        top.setPadding(Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 16), Ui.dp(a, 10));
        TextView close = Ui.centered(Ui.text(a, "✕", 22, WHITE));
        close.setContentDescription("Close");
        close.setOnClickListener(v -> page.dismiss());
        top.addView(close, Ui.fixed(a, 44, 44));
        top.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        TextView done = Ui.centered(Ui.bold(a, "Save", 15, 0xFF111111));
        done.setPadding(Ui.dp(a, 26), Ui.dp(a, 11), Ui.dp(a, 26), Ui.dp(a, 11));
        done.setBackground(Ui.round(a, WHITE, 24));
        done.setOnClickListener(v -> {
            page.dismiss();
            save.pick(AvatarView.encode(parts));
        });
        top.addView(done);
        all.addView(top, new LinearLayout.LayoutParams(
    LinearLayout.LayoutParams.MATCH_PARENT,
    LinearLayout.LayoutParams.WRAP_CONTENT
));

        preview = AvatarView.preview(a, code);
        int height = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.34f);
        all.addView(preview, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height));

        tabs = new LinearLayout(a);
        HorizontalScrollView across = new HorizontalScrollView(a);
        across.setHorizontalScrollBarEnabled(false);
        across.addView(tabs);
        all.addView(across);

        grid = Ui.column(a);
        grid.setPadding(Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 24));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(grid);
        all.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        Ui.clearOfBars(all);
        page.setContentView(all);
        fill();
        page.show();
        if (page.getWindow() != null) {
    page.getWindow().setLayout(
        android.view.WindowManager.LayoutParams.MATCH_PARENT,
        android.view.WindowManager.LayoutParams.MATCH_PARENT
    );
}
    }

    private void fill() {
        tabs.removeAllViews();
        for (int i = 0; i < AvatarView.LAYERS.length; i++) {
            final int which = i;
            LinearLayout tab = Ui.column(a);
            TextView name = Ui.centered(Ui.bold(a, AvatarView.LAYERS[i], 15, i == layer ? WHITE : GREY));
            name.setPadding(Ui.dp(a, 18), Ui.dp(a, 14), Ui.dp(a, 18), Ui.dp(a, 12));
            tab.addView(name);
            View line = new View(a);
            line.setBackgroundColor(i == layer ? WHITE : 0);
            tab.addView(line, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 2)));
            tab.setOnClickListener(v -> {
                layer = which;
                fill();
            });
            tabs.addView(tab);
        }

        grid.removeAllViews();
        final boolean locked = Shop.locked(a, layer);
        if (locked) {
            Ui.add(grid, Ui.primary(a, Shop.offer(layer), GREEN, () -> Shop.show(a, this::fill)), 0);
        }
        final View[] tiles = new View[AvatarView.SIZES[layer]];
        int side = (a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 16)) / 3;
        LinearLayout row = null;
        for (int i = 0; i < tiles.length; i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(a);
                grid.addView(row);
            }
            final int which = i;
            int[] trial = parts.clone();
            trial[layer] = i;
            FrameLayout tile = new FrameLayout(a);
            int edge = Ui.dp(a, 3);
            tile.setPadding(edge, edge, edge, edge);
            tile.addView(AvatarView.choice(a, trial, layer), new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            tile.setClipToOutline(true);
            mark(tile, i == parts[layer]);
            if (locked && i != parts[layer]) tile.setAlpha(0.35f);
            tile.setOnClickListener(v -> {
                if (locked && which != parts[layer]) {   // what you already wear stays yours
                    Toast.makeText(a, "Locked. " + Shop.offer(layer) + " in the Shop.", Toast.LENGTH_SHORT).show();
                    return;
                }
                parts[layer] = which;
                for (int j = 0; j < tiles.length; j++) mark(tiles[j], j == which);
                preview.show(AvatarView.encode(parts));
            });
            tiles[i] = tile;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(side - Ui.dp(a, 10), side - Ui.dp(a, 10));
            lp.setMargins(Ui.dp(a, 5), Ui.dp(a, 5), Ui.dp(a, 5), Ui.dp(a, 5));
            row.addView(tile, lp);
        }
    }

    private void mark(View tile, boolean chosen) {
        GradientDrawable back = Ui.round(a, TILE, 18);
        if (chosen) back.setStroke(Ui.dp(a, 3), GREEN);
        tile.setBackground(back);
    }
}
