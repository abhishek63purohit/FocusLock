package com.study.focuslock;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.InputFilter;
import android.view.Gravity;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Groups and their focus-time ranking. */
final class GroupsPage extends Page {
    private String open;                 // code of the group on screen
    private List<Cloud.Member> members;  // null until loaded
    private String message;
    private boolean loading, editing;
    private long loadedAt;
    private int period;                  // 0 this week, 1 today
    private int avatar;
    private String typed;
    private boolean ticked;

    GroupsPage(MainActivity a) { super(a); }

    @Override
    int color(Session s) { return Ui.ACCENT; }

    @Override
    void arrive() {
        loadedAt = 0;
        editing = false;
        message = null;
    }

    @Override
    void build(LinearLayout page) {
        header(page, "Groups", "Focus together. Others see only your nickname, avatar and focus time.");
        if (!Cloud.ready(a)) {
            note(page, "Groups is not set up in this build.");
            return;
        }
        if (message != null) note(page, message);
        if (Cloud.nick(a).isEmpty() || editing) {
            profile(page);
            return;
        }
        LinearLayout me = row(Cloud.avatar(a), Cloud.nick(a), "Edit");
        me.setOnClickListener(v -> {
            editing = true;
            avatar = Cloud.avatar(a);
            typed = Cloud.nick(a);
            a.render();
        });
        Ui.add(page, me, 14);

        List<Cloud.Group> groups = Cloud.groups(a);
        Cloud.Group shown = null;
        for (Cloud.Group g : groups) if (g.code.equals(open)) shown = g;
        if (shown == null && !groups.isEmpty()) {
            shown = groups.get(0);
            open = shown.code;
            members = null;
            loadedAt = 0;
        }
        if (groups.size() > 1) {
            LinearLayout chips = new LinearLayout(a);
            for (final Cloud.Group g : groups) {
                chips.addView(Ui.chip(a, g.name, g.code.equals(open), Ui.ACCENT, () -> {
                    open = g.code;
                    members = null;
                    loadedAt = 0;
                    a.render();
                }));
            }
            HorizontalScrollView across = new HorizontalScrollView(a);
            across.addView(chips);
            Ui.add(page, across, 12);
        }
        if (shown != null) group(page, shown);
        else note(page, "You are not in a group yet. Make one for your friends, or join one.");

        Ui.add(page, Ui.primary(a, "Create a group", Ui.ACCENT, this::createSheet), 18);
        Ui.add(page, Ui.button(a, "Join with a code", Ui.RAISED, this::joinSheet), 10);
        Ui.add(page, Ui.button(a, "Browse public groups", Ui.RAISED, this::browseSheet), 10);
        Ui.add(page, Ui.ghost(a, "Delete my Groups data", Ui.BAD, () -> a.confirm("Delete your Groups data?",
                "You leave every group, groups you made are deleted, and your online entry is removed. "
                        + "Your focus history stays on this phone.", "Delete",
                () -> work(() -> {
                    Cloud.deleteEverything(a);
                    return null;
                }, null))), 24);

        if (shown != null && !loading && Engine.now() - loadedAt > 30_000) load(shown.code);
    }

    private void note(LinearLayout page, String words) {
        LinearLayout card = Ui.card(a);
        card.addView(Ui.text(a, words, 14, Ui.TEXT));
        Ui.add(page, card, 12);
    }

    private LinearLayout row(int picture, String name, String right) {
        LinearLayout row = Ui.line(a);
        row.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));
        row.setBackground(Ui.round(a, Ui.CARD, 20));
        row.addView(face(picture, false), Ui.fixed(a, 42, 42));
        TextView n = Ui.bold(a, name, 15, Ui.TEXT);
        n.setPadding(Ui.dp(a, 12), 0, 0, 0);
        row.addView(n, Ui.grow());
        row.addView(Ui.bold(a, right, 14, Ui.ACCENT));
        return row;
    }

    private TextView face(int picture, boolean chosen) {
        TextView f = Ui.centered(Ui.text(a, Cloud.AVATARS[picture], 22, Ui.TEXT));
        f.setBackground(chosen ? Ui.outline(a, Ui.alpha(Ui.ACCENT, 0x55), Ui.ACCENT, 21)
                : Ui.round(a, Ui.RAISED, 21));
        return f;
    }

    private EditText field(String hint, int longest) {
        EditText box = new EditText(a);
        box.setHint(hint);
        box.setSingleLine(true);
        box.setFilters(new InputFilter[]{new InputFilter.LengthFilter(longest)});
        box.setTextColor(Ui.TEXT);
        box.setHintTextColor(Ui.MUTED);
        box.setBackground(Ui.outline(a, Ui.CARD, Ui.LINE, 24));
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 14), Ui.dp(a, 18), Ui.dp(a, 14));
        return box;
    }

    private void profile(LinearLayout page) {
        final EditText name = field("Nickname (not your real name)", 12);
        if (typed != null) name.setText(typed);
        Ui.add(page, name, 16);
        for (int r = 0; r < 2; r++) {
            LinearLayout faces = new LinearLayout(a);
            faces.setGravity(Gravity.CENTER);
            for (int i = r * 6; i < r * 6 + 6; i++) {
                final int which = i;
                TextView f = face(i, i == avatar);
                f.setOnClickListener(v -> {
                    avatar = which;
                    typed = name.getText().toString();
                    a.render();
                });
                LinearLayout.LayoutParams lp = Ui.fixed(a, 44, 44);
                lp.setMargins(Ui.dp(a, 4), 0, Ui.dp(a, 4), 0);
                faces.addView(f, lp);
            }
            Ui.add(page, faces, 10);
        }
        final CheckBox agreed = new CheckBox(a);
        agreed.setText("I am 18 or older, or my parent or guardian has said yes.");
        agreed.setTextColor(Ui.TEXT);
        agreed.setChecked(editing || ticked);   // survives choosing an avatar
        agreed.setOnCheckedChangeListener((b, on) -> ticked = on);
        Ui.add(page, agreed, 16);
        Ui.add(page, Ui.primary(a, editing ? "Save" : "Continue", Ui.ACCENT, () -> {
            String nick = name.getText().toString().trim();
            if (!nick.matches(Cloud.NICK)) a.toast("Use 2 to 12 letters. No numbers or symbols.");
            else if (!agreed.isChecked()) a.toast("Ask your parent or guardian first, then tick the box.");
            else {
                Cloud.profile(a, nick, avatar);
                editing = false;
                loadedAt = 0;
                a.render();
            }
        }), 16);
    }

    private void group(LinearLayout page, final Cloud.Group g) {
        LinearLayout card = Ui.card(a);
        card.addView(Ui.bold(a, g.name, 20, Ui.TEXT));
        card.addView(Ui.text(a, (g.open ? "Public group" : "Private group") + ". Tap to copy the code: " + g.code,
                13, Ui.MUTED));
        card.setOnClickListener(v -> {
            ((ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("code", g.code));
            a.toast("Code copied");
        });
        Ui.add(page, card, 12);
        Ui.add(page, Ui.segmented(a, new String[]{"This week", "Today"}, period, Ui.ACCENT, i -> {
            period = i;
            a.render();
        }), 12);

        if (members == null) {
            note(page, loading ? "Loading the ranking…" : "Ranking not loaded.");
        } else {
            List<Cloud.Member> ranked = new ArrayList<>(members);
            Collections.sort(ranked, (x, y) -> period == 0 ? y.total - x.total : y.today - x.today);
            for (int i = 0; i < ranked.size(); i++) {
                final Cloud.Member m = ranked.get(i);
                boolean self = m.uid.equals(Cloud.uid(a));
                String time = StatsMath.duration((period == 0 ? m.total : m.today) * Session.MINUTE);
                LinearLayout row = row(m.avatar, (i + 1) + ".  " + m.nick + (self ? " (you)" : ""), time);
                if (self) row.setBackground(Ui.outline(a, Ui.mix(Ui.ACCENT, Ui.CARD, 0.18f), Ui.ACCENT, 20));
                if (g.mine && !self) {
                    TextView out = Ui.text(a, "   ✕", 16, Ui.BAD);
                    out.setContentDescription("Remove " + m.nick);
                    out.setOnClickListener(v -> a.confirm("Remove " + m.nick + "?", "They leave this group.",
                            "Remove", () -> work(() -> {
                                Cloud.remove(a, g.code, m.uid);
                                return null;
                            }, g.code)));
                    row.addView(out);
                }
                Ui.add(page, row, 8);
            }
        }
        LinearLayout actions = new LinearLayout(a);
        actions.addView(Ui.ghost(a, "Refresh", Ui.ACCENT, () -> load(g.code)), Ui.weight(a));
        actions.addView(Ui.ghost(a, "Report", Ui.WARN, () -> About.feedback(a)), Ui.weight(a));
        actions.addView(Ui.ghost(a, g.mine ? "Delete" : "Leave", Ui.BAD, () -> a.confirm(
                g.mine ? "Delete this group?" : "Leave this group?",
                g.mine ? "It disappears for everyone in it." : "Your entry is removed from it.",
                g.mine ? "Delete" : "Leave", () -> work(() -> {
                    Cloud.leave(a, g);
                    return null;
                }, null))), Ui.weight(a));
        Ui.add(page, actions, 14);
    }

    private void redraw() {
        if (a.tab == MainActivity.GROUPS && !a.isDestroyed()) a.render();
    }

    /** Sends my time, then reads the ranking. */
    private void load(final String code) {
        loading = true;
        loadedAt = Engine.now();
        Cloud.run(() -> {
            Cloud.sync(a);
            return Cloud.members(a, code);
        }, (list, error) -> {
            loading = false;
            message = error;
            if (code.equals(open)) members = list != null ? list : members;
            redraw();
        });
    }

    /** A change to groups; afterwards show the group given, or the first one. */
    private void work(Cloud.Job<Object> job, final String then) {
        a.toast("Working…");
        Cloud.run(job, (result, error) -> {
            message = error;
            open = then;
            members = null;
            loadedAt = 0;
            redraw();
        });
    }

    private void enter(final Dialog sheet, Cloud.Job<String> job) {
        if (Cloud.groups(a).size() >= 3) {
            a.toast("You can be in 3 groups. Leave one first.");
            return;
        }
        sheet.dismiss();
        a.toast("Working…");
        Cloud.run(job, (code, error) -> {
            message = error;
            if (code != null) open = code;
            members = null;
            loadedAt = 0;
            redraw();
        });
    }

    private void createSheet() {
        LinearLayout box = Ui.column(a);
        final Dialog sheet = Ui.sheet(a, box);
        box.addView(Ui.bold(a, "Create a group", 20, Ui.TEXT));
        final EditText name = field("Group name", 20);
        Ui.add(box, name, 14);
        final boolean[] open = {false};
        Ui.add(box, Ui.segmented(a, new String[]{"Private (code only)", "Public"}, 0, Ui.ACCENT,
                i -> open[0] = i == 1), 12);
        Ui.add(box, Ui.primary(a, "Create", Ui.ACCENT, () -> {
            String n = name.getText().toString().trim();
            if (!n.matches(Cloud.GROUP_NAME)) a.toast("Use 3 to 20 letters and numbers, no long numbers.");
            else enter(sheet, () -> Cloud.create(a, n, open[0]));
        }), 16);
    }

    private void joinSheet() {
        LinearLayout box = Ui.column(a);
        final Dialog sheet = Ui.sheet(a, box);
        box.addView(Ui.bold(a, "Join with a code", 20, Ui.TEXT));
        final EditText code = field("6-character code", 6);
        Ui.add(box, code, 14);
        Ui.add(box, Ui.primary(a, "Join", Ui.ACCENT, () -> {
            String c = code.getText().toString().trim().toUpperCase(java.util.Locale.ROOT);
            if (!c.matches("[A-Z2-9]{6}")) a.toast("The code has 6 characters.");
            else enter(sheet, () -> Cloud.join(a, c));
        }), 16);
    }

    private void browseSheet() {
        final LinearLayout box = Ui.column(a);
        final Dialog sheet = Ui.sheet(a, box);
        box.addView(Ui.bold(a, "Public groups", 20, Ui.TEXT));
        final TextView state = Ui.text(a, "Loading…", 14, Ui.MUTED);
        Ui.add(box, state, 12);
        Cloud.run(() -> Cloud.browse(a), (found, error) -> {
            state.setText(error != null ? error : found.isEmpty() ? "No public groups yet. Make the first one."
                    : "Tap a group to join it.");
            for (int i = 0; found != null && i < found.size(); i++) {
                final Cloud.Group g = found.get(i);
                Ui.add(box, Ui.button(a, g.name, Ui.RAISED, () -> enter(sheet, () -> Cloud.join(a, g.code))), 8);
            }
        });
    }
}
