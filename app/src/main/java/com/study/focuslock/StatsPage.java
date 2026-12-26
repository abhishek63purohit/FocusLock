package com.study.focuslock;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

final class StatsPage extends Page {
    private static final int TOP_APPS = 6;

    private StatsData data;
    private boolean loading, stale = true, failed, allApps, animate = true;
    private int day = StatsData.DAYS - 1;
    private int metric;          // 0 screen time, 1 focus time

    StatsPage(MainActivity a) { super(a); }

    @Override
    int color(Session s) { return Ui.ACCENT; }

    @Override
    void arrive() {
        stale = true;
        failed = false;
        animate = true;
        day = StatsData.DAYS - 1;
    }

    private void load() {
        if (loading) return;
        loading = true;
        stale = false;
        final Context app = a.getApplicationContext();
        new Thread(() -> {
            StatsData result = null;
            try {
                result = StatsData.load(app);
            } catch (RuntimeException e) {
                android.util.Log.e("FocusLock", "stats", e);
            }
            final StatsData loaded = result;
            a.handler.post(() -> {
                loading = false;
                failed = loaded == null;
                if (loaded != null) data = loaded;
                if (a.tab == MainActivity.STATS) a.render();
            });
        }).start();
    }

    @Override
    void build(LinearLayout page) {
        header(page, "Stats", "How your phone time is going.");
        if (!a.usageAccess()) {
            LinearLayout card = Ui.card(a);
            card.addView(Ui.heading(a, "Allow usage access"));
            card.addView(Ui.text(a, "Android needs your permission to show screen time and unlocks.", 14, Ui.MUTED));
            Ui.add(card, Ui.primary(a, "Open settings", Ui.ACCENT,
                    () -> a.open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))));
            Ui.add(page, card, 16);
            return;
        }
        if (stale) load();
        if (data == null) {
            LinearLayout card = Ui.card(a);
            card.addView(Ui.centered(Ui.text(a, failed ? "Could not read usage data." : "Adding up your week…",
                    15, Ui.MUTED)));
            Ui.add(page, card, 16);
            return;
        }
        final LinearLayout body = Ui.column(a);
        page.addView(body);
        fill(body);
    }

    /** Redraws everything under the header, e.g. after picking another day. */
    private void fill(final LinearLayout body) {
        body.removeAllViews();
        Ui.add(body, week(body), 14);
        UsageMath.Day d = data.days[day];
        Ui.add(body, split(d));
        Ui.add(body, tiles(d));
        if (StatsMath.busiest(d.hours) >= 0) Ui.add(body, hours(d));
        if (!d.perApp.isEmpty()) Ui.add(body, apps(body, d));
        Ui.add(body, Ui.centered(Ui.text(a, "Android keeps app-by-app detail for only a few days.", 12, Ui.MUTED)));
    }

    private View week(final LinearLayout body) {
        LinearLayout card = Ui.card(a);
        card.addView(Ui.segmented(a, new String[]{"Screen time", "Focus time"}, metric, Ui.ACCENT, i -> {
            metric = i;
            animate = true;
            fill(body);
        }));
        long[] values = metric == 0 ? data.screen : data.focus;
        Ui.add(card, Ui.text(a, data.longNames[day], 13, Ui.MUTED), 14);
        Ui.add(card, Ui.bold(a, StatsMath.duration(values[day]), 40, Ui.TEXT), 0);
        if (day > 0 && values[day - 1] > 0) {
            long change = values[day] - values[day - 1];
            // Less screen time is good; more focus time is good.
            boolean good = metric == 0 ? change <= 0 : change >= 0;
            String words = (change >= 0 ? "▲ " : "▼ ") + StatsMath.duration(Math.abs(change))
                    + (change >= 0 ? " more" : " less") + " than the day before"
                    + (day == StatsData.DAYS - 1 ? " so far" : "");
            Ui.add(card, Ui.text(a, words, 13, good ? Ui.GOOD : Ui.lighten(Ui.DISTRACTING)), 0);
        }
        long average = StatsMath.average(values);
        BarChart chart = new BarChart(a, values, data.shortNames, day, Ui.PRODUCTIVE, average, 160, i -> {
            day = i;
            allApps = false;
            fill(body);
        });
        if (animate) chart.animateIn();
        animate = false;
        Ui.add(card, chart, 14);
        Ui.add(card, Ui.text(a, "Dashed line: daily average " + StatsMath.duration(average)
                + ". Tap a day to see it.", 12, Ui.MUTED), 8);
        return card;
    }

    private View split(UsageMath.Day d) {
        long productive = 0, distracting = 0, total = 0;
        for (Map.Entry<String, Long> e : d.perApp.entrySet()) {
            int kind = Apps.kind(a, e.getKey());
            total += e.getValue();
            if (kind == Apps.PRODUCTIVE) productive += e.getValue();
            if (kind == Apps.DISTRACTING) distracting += e.getValue();
        }
        LinearLayout card = Ui.card(a);
        card.addView(Ui.heading(a, "Where the time went"));
        if (total == 0) {
            card.addView(Ui.text(a, "No app detail for this day.", 14, Ui.MUTED));
            return card;
        }
        long neutral = total - productive - distracting;
        Ui.add(card, new SplitBar(a, new long[]{productive, neutral, distracting},
                new int[]{Ui.PRODUCTIVE, Ui.NEUTRAL, Ui.DISTRACTING}, total, 16), 12);
        Ui.add(card, legend("Productive", Ui.PRODUCTIVE, productive, total), 12);
        Ui.add(card, legend("Neutral", Ui.NEUTRAL, neutral, total), 6);
        Ui.add(card, legend("Distracting", Ui.DISTRACTING, distracting, total), 6);
        return card;
    }

    private View legend(String name, int color, long value, long total) {
        LinearLayout row = Ui.line(a);
        View dot = new View(a);
        dot.setBackground(Ui.round(a, color, 5));
        row.addView(dot, Ui.fixed(a, 10, 10));
        TextView label = Ui.text(a, name, 14, Ui.TEXT);
        label.setPadding(Ui.dp(a, 10), 0, 0, 0);
        row.addView(label, Ui.grow());
        row.addView(Ui.text(a, StatsMath.duration(value) + "  ·  " + Math.round(value * 100f / total) + "%",
                14, Ui.MUTED));
        return row;
    }

    private View tile(String label, String value) {
        LinearLayout card = Ui.card(a);
        card.addView(Ui.text(a, label, 12, Ui.MUTED));
        card.addView(Ui.bold(a, value, 26, Ui.TEXT));
        return card;
    }

    private View tiles(UsageMath.Day d) {
        long start = data.starts[day];
        int streak = StatsData.streak(a);
        LinearLayout grid = Ui.column(a);
        grid.addView(pair(tile("Unlocks", String.valueOf(d.unlocks)),
                tile("Focus streak", streak + (streak == 1 ? " day" : " days"))));
        Ui.add(grid, pair(tile("Shorts blocked", String.valueOf(Store.stat(a, "reels", start))),
                tile("Apps blocked", String.valueOf(Store.stat(a, "blocked", start)))), 8);
        return grid;
    }

    /** Two tiles side by side, lined up with the edges of the other cards. */
    private View pair(View left, View right) {
        LinearLayout row = new LinearLayout(a);
        row.addView(left, Ui.grow());
        LinearLayout.LayoutParams lp = Ui.grow();
        lp.leftMargin = Ui.dp(a, 8);
        row.addView(right, lp);
        return row;
    }

    private View hours(UsageMath.Day d) {
        LinearLayout card = Ui.card(a);
        card.addView(Ui.heading(a, "Through the day"));
        final TextView detail = Ui.text(a, "Busiest around " + StatsMath.hourName(StatsMath.busiest(d.hours))
                + ". Tap a bar for details.", 13, Ui.MUTED);
        card.addView(detail);
        String[] labels = new String[24];
        labels[0] = "12a";
        labels[6] = "6a";
        labels[12] = "12p";
        labels[18] = "6p";
        Ui.add(card, new BarChart(a, d.hours, labels, StatsMath.busiest(d.hours), Ui.PRODUCTIVE, 0, 110,
                i -> detail.setText(StatsMath.hourName(i) + " to " + StatsMath.hourName((i + 1) % 24) + ": "
                        + StatsMath.duration(d.hours[i]))), 10);
        return card;
    }

    private View apps(final LinearLayout body, final UsageMath.Day d) {
        LinearLayout card = Ui.card(a);
        card.addView(Ui.heading(a, "Apps"));
        card.addView(Ui.text(a, "Tap a label to change what counts as productive.", 12, Ui.MUTED));
        List<String> order = new ArrayList<>();
        for (Map.Entry<String, Long> e : d.perApp.entrySet()) if (e.getValue() >= 60_000) order.add(e.getKey());
        Collections.sort(order, (x, y) -> Long.compare(d.perApp.get(y), d.perApp.get(x)));
        long most = order.isEmpty() ? 1 : d.perApp.get(order.get(0));
        int show = allApps ? order.size() : Math.min(TOP_APPS, order.size());
        for (int i = 0; i < show; i++) {
            final String pkg = order.get(i);
            final int kind = Apps.kind(a, pkg);
            int color = kind == Apps.PRODUCTIVE ? Ui.PRODUCTIVE : kind == Apps.DISTRACTING ? Ui.DISTRACTING
                    : Ui.NEUTRAL;
            LinearLayout row = Ui.line(a);
            row.addView(Ui.icon(a, pkg), Ui.fixed(a, 36, 36));
            LinearLayout middle = Ui.column(a);
            middle.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 10), 0);
            LinearLayout words = Ui.line(a);
            TextView name = Ui.text(a, Apps.label(a, pkg), 14, Ui.TEXT);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            words.addView(name, Ui.grow());
            words.addView(Ui.text(a, StatsMath.duration(d.perApp.get(pkg)), 13, Ui.MUTED));
            middle.addView(words);
            Ui.add(middle, SplitBar.progress(a, d.perApp.get(pkg), most, color), 4);
            row.addView(middle, Ui.grow());
            TextView tag = Ui.centered(Ui.tag(a, kind == Apps.PRODUCTIVE ? "Productive"
                    : kind == Apps.DISTRACTING ? "Distracting" : "Neutral", color));
            tag.setOnClickListener(v -> {
                int next = kind == Apps.NEUTRAL ? Apps.PRODUCTIVE
                        : kind == Apps.PRODUCTIVE ? Apps.DISTRACTING : Apps.NEUTRAL;
                Store.prefs(a).edit().putInt("kind_" + pkg, next).apply();
                fill(body);
            });
            tag.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
            row.addView(tag, new LinearLayout.LayoutParams(Ui.dp(a, 82), LinearLayout.LayoutParams.WRAP_CONTENT));
            Ui.add(card, row, 14);
        }
        if (order.size() > TOP_APPS) {
            Ui.add(card, Ui.ghost(a, allApps ? "Show fewer" : "Show all " + order.size() + " apps", Ui.MUTED, () -> {
                allApps = !allApps;
                fill(body);
            }), 14);
        }
        return card;
    }
}
