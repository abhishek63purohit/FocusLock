package com.study.focuslock;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class AppsPage extends Page {
    AppsPage(MainActivity a) { super(a); }

    @Override
    int color(Session s) { return s.active ? Ui.stateColor(s) : Ui.GOOD; }

    @Override
    void build(LinearLayout page) {
        final boolean locked = Engine.sync(a).active;
        header(page, "Apps", locked ? "Frozen until the session ends." : "What stays usable while you focus.");

        LinearLayout feeds = Ui.card(a);
        feeds.addView(Ui.heading(a, "Block short videos while focusing"));
        feeds.addView(feed("YouTube Shorts", "block_youtube", locked));
        feeds.addView(feed("Instagram Reels", "block_instagram", locked));
        feeds.addView(feed("Snapchat Spotlight", "block_snapchat", locked));
        feeds.addView(Ui.text(a, "To block them outside sessions too, add a limit.", 12, Ui.MUTED));
        Ui.add(page, feeds, 14);

        Ui.add(page, channels(locked));

        final Set<String> allowed = Store.allowed(a);
        List<String> apps = Apps.selectable(a);
        LinearLayout list = Ui.card(a);
        LinearLayout title = Ui.line(a);
        title.addView(Ui.heading(a, "Study apps"), Ui.grow());
        final TextView count = Ui.tag(a, "", Ui.GOOD);
        title.addView(count);
        list.addView(title);

        EditText search = new EditText(a);
        search.setHint("Search apps");
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setTextColor(Ui.TEXT);
        search.setHintTextColor(Ui.MUTED);
        search.setBackground(Ui.round(a, Ui.BACKGROUND, 16));
        search.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        Ui.add(list, search, 10);

        // selected apps first, each group already in name order
        List<String> order = new ArrayList<>();
        for (String pkg : apps) if (allowed.contains(pkg)) order.add(pkg);
        for (String pkg : apps) if (!allowed.contains(pkg)) order.add(pkg);
        final List<View> rows = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        int chosen = 0;
        for (String pkg : order) if (allowed.contains(pkg)) chosen++;
        count.setText(chosen + " selected");

        for (final String pkg : order) {
            String name = Apps.label(a, pkg);
            LinearLayout row = Ui.line(a);
            row.setPadding(0, Ui.dp(a, 9), 0, Ui.dp(a, 9));
            row.addView(Ui.icon(a, pkg), Ui.fixed(a, 38, 38));
            TextView label = Ui.text(a, name, 15, Ui.TEXT);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 8), 0);
            row.addView(label, Ui.grow());
            final Switch sw = new Switch(a);
            sw.setChecked(allowed.contains(pkg));
            sw.setEnabled(!locked);
            sw.setOnCheckedChangeListener((b, on) -> {
                if (Engine.sync(a).active) return;
                if (on) allowed.add(pkg);
                else allowed.remove(pkg);
                Store.setAllowed(a, allowed);
                int n = 0;
                for (String p : apps) if (allowed.contains(p)) n++;
                count.setText(n + " selected");
            });
            row.addView(sw);
            if (!locked) row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
            list.addView(row);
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
        Ui.add(page, list);
    }

    private View channels(boolean locked) {
        LinearLayout card = Ui.card(a);
        card.addView(Ui.heading(a, "YouTube study channels"));
        card.addView(Ui.text(a, "In a strict session only these can play. Shorts are blocked.", 12, Ui.MUTED));
        final Set<String> set = StudyTube.channels(a);
        for (final String handle : new java.util.TreeSet<>(set)) {
            Ui.add(card, Ui.text(a, handle, 15, Ui.TEXT), 10);
            if (!locked) Ui.add(card, Ui.ghost(a, "Remove " + handle, Ui.BAD, () -> {
                if (Engine.sync(a).active) return;
                set.remove(handle);
                StudyTube.setChannels(a, set);
                a.render();
            }), 4);
        }
        final String screen = Store.prefs(a).getString("screen", null);
        if (screen != null) Ui.add(card, Ui.button(a, "Copy YouTube screen report", Ui.ACCENT, () -> {
            android.content.ClipboardManager board = (android.content.ClipboardManager)
                    a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            board.setPrimaryClip(android.content.ClipData.newPlainText("screen", screen));
            a.toast("Copied");
        }), 8);
        if (locked) return card;
        final String last = Store.prefs(a).getString("last_channel", null);
        if (last != null && !set.contains(last)) Ui.add(card, Ui.button(a, "Add " + last, Ui.ACCENT, () -> {
            if (Engine.sync(a).active) return;
            set.add(last);
            StudyTube.setChannels(a, set);
            a.render();
        }), 10);
        final EditText input = new EditText(a);
        input.setHint("@PW-JEEWallah");
        input.setSingleLine(true);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.MUTED);
        Ui.add(card, input, 10);
        Ui.add(card, Ui.button(a, "Add channel", Ui.ACCENT, () -> {
            if (Engine.sync(a).active) return;
            String h = input.getText().toString().trim().toLowerCase(Locale.ROOT);
            if (h.startsWith("@")) h = h.substring(1);
            if (h.isEmpty() || h.contains(" ")) {
                a.toast("Type the @handle, without spaces");
                return;
            }
            set.add("@" + h);
            StudyTube.setChannels(a, set);
            a.render();
        }), 8);
        return card;
    }

    private View feed(String label, String key, boolean locked) {
        LinearLayout row = Ui.line(a);
        row.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
        row.addView(Ui.badge(a, IconView.PLAY, Ui.BAD), Ui.fixed(a, 38, 38));
        TextView name = Ui.text(a, label, 15, Ui.TEXT);
        name.setPadding(Ui.dp(a, 14), 0, 0, 0);
        row.addView(name, Ui.grow());
        Switch sw = new Switch(a);
        sw.setChecked(Store.flag(a, key, true));
        sw.setEnabled(!locked);
        sw.setOnCheckedChangeListener((b, on) -> {
            if (!Engine.sync(a).active) Store.setFlag(a, key, on);
        });
        row.addView(sw);
        return row;
    }
}
