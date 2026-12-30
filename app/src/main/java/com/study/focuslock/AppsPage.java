package com.study.focuslock;

import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

final class AppsPage extends Page {
    private int section;       // 0 study apps, 1 YouTube channels, 2 short videos
    private boolean switched;  // animate the section that was just opened

    AppsPage(MainActivity a) { super(a); }

    @Override
    int color(Session s) { return s.active ? Ui.stateColor(s) : Ui.ACCENT; }

    @Override
    void build(LinearLayout page) {
        final boolean locked = Engine.sync(a).active;
        header(page, "Apps", locked ? "Frozen until the session ends." : "What stays usable while you focus.");

        final List<String> apps = Apps.selectable(a);
        final Set<String> allowed = Store.allowed(a);
        final LinearLayout hero = Ui.column(a);
        hero.setPadding(Ui.dp(a, 20), Ui.dp(a, 18), Ui.dp(a, 20), Ui.dp(a, 18));
        GradientDrawable glow = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Ui.mix(Ui.ACCENT, Ui.CARD, 0.35f), Ui.mix(Ui.ACCENT, Ui.CARD, 0.22f)});
        glow.setCornerRadius(Ui.dp(a, 16));
        hero.setBackground(glow);
        fillHero(hero, apps, allowed, locked);
        Ui.add(page, hero, 14);

        Ui.add(page, Ui.segmented(a, new String[]{"Study apps", "YouTube", "Shorts"}, section, Ui.ACCENT, i -> {
            section = i;
            switched = true;
            a.render();
        }), 14);

        LinearLayout content = Ui.column(a);
        if (section == 0) studyApps(content, hero, apps, allowed, locked);
        else if (section == 1) channels(content, locked);
        else feeds(content, locked);
        Ui.add(page, content, 2);
        if (switched) Ui.enter(content);
        switched = false;
    }

    private void fillHero(LinearLayout hero, List<String> apps, Set<String> allowed, boolean locked) {
        hero.removeAllViews();
        List<String> chosen = new ArrayList<>();
        for (String pkg : apps) if (allowed.contains(pkg)) chosen.add(pkg);

        LinearLayout top = Ui.line(a);
        top.addView(Ui.bold(a, String.valueOf(chosen.size()), 40, Ui.TEXT));
        TextView what = Ui.text(a, chosen.size() == 1 ? "study app ready" : "study apps ready", 15, Ui.TEXT);
        what.setPadding(Ui.dp(a, 12), 0, 0, 0);
        top.addView(what, Ui.grow());
        if (locked) top.addView(Ui.tag(a, "LOCKED", Ui.PURPLE));
        hero.addView(top);

        LinearLayout icons = Ui.line(a);
        for (int i = 0; i < Math.min(chosen.size(), 6); i++) {
            LinearLayout.LayoutParams lp = Ui.fixed(a, 34, 34);
            lp.rightMargin = Ui.dp(a, 8);
            icons.addView(Ui.icon(a, chosen.get(i)), lp);
        }
        if (chosen.size() > 6) icons.addView(Ui.bold(a, "+" + (chosen.size() - 6), 14, Ui.TEXT));
        if (chosen.isEmpty()) icons.addView(Ui.text(a, "Tap an app below to add it.", 13, Ui.TEXT));
        Ui.add(hero, icons, 8);
    }

    private EditText field(String hint) {
        EditText box = new EditText(a);
        box.setHint(hint);
        box.setSingleLine(true);
        box.setTextSize(15);
        box.setTextColor(Ui.TEXT);
        box.setHintTextColor(Ui.MUTED);
        box.setBackground(Ui.outline(a, Ui.CARD, Ui.LINE, 12));
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 14), Ui.dp(a, 18), Ui.dp(a, 14));
        return box;
    }

    // ---------------- study apps ----------------

    private void studyApps(LinearLayout content, LinearLayout hero, List<String> apps, Set<String> allowed,
                           boolean locked) {
        EditText search = field("Search apps");
        Ui.add(content, search, 10);

        // selected apps first, each group already in name order
        List<String> order = new ArrayList<>();
        for (String pkg : apps) if (allowed.contains(pkg)) order.add(pkg);
        for (String pkg : apps) if (!allowed.contains(pkg)) order.add(pkg);
        final List<View> rows = new ArrayList<>();
        final List<String> names = new ArrayList<>();

        for (final String pkg : order) {
            String name = Apps.label(a, pkg);
            final LinearLayout row = Ui.line(a);
            row.setPadding(Ui.dp(a, 14), Ui.dp(a, 11), Ui.dp(a, 14), Ui.dp(a, 11));
            row.addView(Ui.icon(a, pkg), Ui.fixed(a, 42, 42));
            TextView label = Ui.bold(a, name, 15, Ui.TEXT);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 8), 0);
            row.addView(label, Ui.grow());
            final IconView tick = new IconView(a, IconView.CHECK, Ui.TEXT);
            row.addView(tick, Ui.fixed(a, 30, 30));
            style(row, tick, allowed.contains(pkg));
            if (!locked) {
                row.setOnClickListener(v -> {
                    if (Engine.sync(a).active) return;
                    boolean on = !allowed.contains(pkg);
                    if (on) allowed.add(pkg);
                    else allowed.remove(pkg);
                    Store.setAllowed(a, allowed);
                    style(row, tick, on);
                    tick.setScaleX(0.4f);
                    tick.setScaleY(0.4f);
                    tick.animate().scaleX(1f).scaleY(1f).setDuration(220).start();
                    fillHero(hero, apps, allowed, false);
                });
                Ui.springy(row);
            }
            Ui.add(content, row, 8);
            rows.add(row);
            names.add(name.toLowerCase(Locale.getDefault()));
        }
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            public void afterTextChanged(Editable text) {
                String wanted = text.toString().trim().toLowerCase(Locale.getDefault());
                for (int i = 0; i < rows.size(); i++) {
                    rows.get(i).setVisibility(names.get(i).contains(wanted) ? View.VISIBLE : View.GONE);
                }
            }
        });
    }

    private void style(View row, IconView tick, boolean on) {
        row.setBackground(Ui.outline(a, on ? Ui.mix(Ui.ACCENT, Ui.CARD, 0.16f) : Ui.CARD,
                on ? Ui.alpha(Ui.ACCENT, 0x99) : Ui.LINE, 12));
        tick.color(on ? Ui.on(Ui.ACCENT) : 0x00000000);
        tick.setBackground(on ? Ui.round(a, Ui.ACCENT, 15) : Ui.outline(a, 0x00000000, Ui.alpha(Ui.MUTED, 0x88), 15));
    }

    // ---------------- YouTube study channels ----------------

    private void channels(LinearLayout content, boolean locked) {
        Ui.add(content, Ui.text(a, "In a focus session only these channels can play, and they do not use up a "
                + "YouTube limit. Shorts are blocked.", 13, Ui.MUTED), 12);
        final Set<String> set = StudyTube.channels(a);
        if (set.isEmpty()) {
            LinearLayout empty = Ui.card(a);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.addView(Ui.badge(a, IconView.PLAY, Ui.BAD), Ui.fixed(a, 56, 56));
            Ui.add(empty, Ui.centered(Ui.bold(a, "No study channels yet", 17, Ui.TEXT)), 12);
            Ui.add(content, empty, 10);
        }
        for (final String entry : new TreeSet<>(set)) {
            final boolean handle = entry.startsWith("@");
            String shown = handle ? entry : capitals(entry);
            LinearLayout row = Ui.line(a);
            row.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12));
            row.setBackground(Ui.outline(a, Ui.CARD, Ui.LINE, 12));
            int[] avatars = {Ui.ACCENT, Ui.GOOD, Ui.WARN, Ui.PURPLE, Ui.BAD};
            int color = avatars[(entry.hashCode() & 0x7fffffff) % avatars.length];
            String first = entry.substring(handle && entry.length() > 1 ? 1 : 0);
            TextView avatar = Ui.centered(Ui.bold(a, first.substring(0, 1).toUpperCase(Locale.ROOT), 18, Ui.on(color)));
            avatar.setBackground(Ui.round(a, color, 22));
            row.addView(avatar, Ui.fixed(a, 44, 44));
            LinearLayout words = Ui.column(a);
            words.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 8), 0);
            words.addView(Ui.bold(a, shown, 15, Ui.TEXT));
            words.addView(Ui.text(a, handle ? "Channel handle" : "Channel name", 12, Ui.MUTED));
            row.addView(words, Ui.grow());
            if (!locked) {
                TextView remove = Ui.ghost(a, "✕", Ui.BAD, () -> a.confirm("Remove this channel?",
                        shown + " will be blocked in focus sessions.", "Remove", () -> {
                            if (Engine.sync(a).active) return;
                            set.remove(entry);
                            StudyTube.setChannels(a, set);
                            a.render();
                        }));
                remove.setPadding(0, 0, 0, 0);
                row.addView(remove, Ui.fixed(a, 40, 40));
            }
            Ui.add(content, row, 8);
        }
        if (locked) return;
        Rule limit = Rules.get(a, FeedBlocker.YOUTUBE);
        if (limit != null && limit.strictNow(Rules.now(a))) {
            // A new channel would be a way around the strict limit.
            Ui.add(content, Ui.text(a, "No new channels while YouTube has a strict limit.", 13, Ui.WARN), 12);
            return;
        }
        final EditText input = field("@PW-JEEWallah");
        Ui.add(content, input, 16);
        Ui.add(content, Ui.text(a, "Type the channel's @handle or its full name.", 12, Ui.MUTED), 6);
        Ui.add(content, Ui.primary(a, "Add channel", Ui.ACCENT, () -> {
            if (Engine.sync(a).active) return;
            String typed = input.getText().toString().trim();
            String added = typed.startsWith("@") || typed.contains("/") ? Links.handle(typed)
                    : typed.isEmpty() ? null : typed.toLowerCase(Locale.ROOT);
            if (added == null) {
                a.toast("Type the channel name or @handle, or paste its link");
                return;
            }
            set.add(added);
            StudyTube.setChannels(a, set);
            a.render();
        }), 10);
    }

    private static String capitals(String name) {
        StringBuilder out = new StringBuilder(name);
        for (int i = 0; i < out.length(); i++) {
            if (i == 0 || out.charAt(i - 1) == ' ') out.setCharAt(i, Character.toUpperCase(out.charAt(i)));
        }
        return out.toString();
    }

    // ---------------- short videos ----------------

    private void feeds(LinearLayout content, boolean locked) {
        Ui.add(content, feed("YouTube Shorts", "block_youtube", locked), 12);
        Ui.add(content, feed("Instagram Reels", "block_instagram", locked), 8);
        Ui.add(content, feed("Snapchat Spotlight", "block_snapchat", locked), 8);
        Ui.add(content, Ui.text(a, "These are blocked during focus. To block them at other times too, add a limit.",
                12, Ui.MUTED), 10);
    }

    private View feed(String label, String key, boolean locked) {
        LinearLayout row = Ui.line(a);
        row.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
        row.setBackground(Ui.outline(a, Ui.CARD, Ui.LINE, 12));
        row.addView(Ui.badge(a, IconView.PLAY, Ui.BAD), Ui.fixed(a, 42, 42));
        TextView name = Ui.bold(a, label, 15, Ui.TEXT);
        name.setPadding(Ui.dp(a, 14), 0, 0, 0);
        row.addView(name, Ui.grow());
        Switch sw = Ui.toggle(a);
        sw.setChecked(Store.flag(a, key, true));
        sw.setEnabled(!locked);
        sw.setOnCheckedChangeListener((b, on) -> {
            if (!Engine.sync(a).active) Store.setFlag(a, key, on);
        });
        row.addView(sw);
        return row;
    }
}
