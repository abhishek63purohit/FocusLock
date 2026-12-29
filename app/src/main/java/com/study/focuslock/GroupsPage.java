package com.study.focuslock;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.InputFilter;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Your one group and its ranking, or the ways to get into one. Black, with green accents. */
final class GroupsPage extends Page {
    static final int BLACK = 0xFF000000;
    private static final int CARD = 0xFF141416, RAISED = 0xFF222226, GREEN = 0xFF4ADE80, WHITE = 0xFFFFFFFF,
            GREY = 0xFF9A9AA2;
    private static final int[] MEDALS = {0xFFFFC94A, 0xFFC9CED6, 0xFFD08B5B};   // gold, silver, bronze

    private List<Cloud.Member> members;   // null until loaded
    private List<Cloud.Group> open;       // public groups; null until loaded
    private String message;
    private boolean loading;
    private long loadedAt;
    private int period;                   // 0 this week, 1 today

    GroupsPage(MainActivity a) { super(a); }

    @Override
    int color(Session s) { return GREEN; }

    @Override
    void arrive() {
        loadedAt = 0;
        message = null;
    }

    @Override
    void build(LinearLayout page) {
        page.addView(Ui.bold(a, "Focus groups", 28, WHITE));
        page.addView(Ui.text(a, "Others see only your nickname, avatar and focus time.", 13, GREY));
        if (!Cloud.ready(a)) {
            note(page, "Groups is not set up in this build.");
            return;
        }
        if (message != null) note(page, message);
        if (Cloud.nick(a).isEmpty()) {
            LinearLayout card = card();
            card.addView(Ui.bold(a, "Make your profile first", 18, WHITE));
            card.addView(Ui.text(a, "A nickname and an avatar. You can change them later in Settings.", 13, GREY));
            Ui.add(card, Ui.button(a, "Set up profile", GREEN, () -> ProfileSheet.show(a)), 14);
            Ui.add(page, card, 20);
            return;
        }
        List<Cloud.Group> mine = Cloud.groups(a);
        if (mine.isEmpty()) outside(page);
        else inside(page, mine.get(0));
        if (!loading && Engine.now() - loadedAt > 30_000) load();
    }

    private LinearLayout card() {
        LinearLayout card = Ui.column(a);
        card.setPadding(Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18), Ui.dp(a, 18));
        card.setBackground(Ui.round(a, CARD, 22));
        return card;
    }

    private void note(LinearLayout page, String words) {
        LinearLayout card = card();
        card.addView(Ui.text(a, words, 14, WHITE));
        Ui.add(page, card, 16);
    }

    private TextView pill(String words, int back, int ink, Runnable action) {
        TextView p = Ui.centered(Ui.bold(a, words, 13, ink));
        p.setPadding(Ui.dp(a, 16), Ui.dp(a, 9), Ui.dp(a, 16), Ui.dp(a, 9));
        p.setBackground(Ui.round(a, back, 20));
        if (action != null) p.setOnClickListener(v -> action.run());
        return p;
    }

    private void refresh() {
        members = null;
        open = null;
        loadedAt = 0;
        redraw();
    }

    // ---------------- in a group ----------------

    private void inside(LinearLayout page, final Cloud.Group g) {
        LinearLayout head = card();
        LinearLayout top = Ui.line(a);
        top.addView(Ui.bold(a, g.name, 22, WHITE), Ui.grow());
        top.addView(pill("Exit", RAISED, Ui.BAD, () -> a.confirm("Exit this group?",
                g.mine ? "You made this group, so leaving deletes it for everyone in it."
                        : "Your entry is removed from the ranking.", "Exit", () -> {
                    a.toast("Leaving…");
                    Cloud.run(() -> {
                        Cloud.leave(a, g);
                        return null;
                    }, (done, error) -> {
                        message = error;
                        refresh();
                    });
                })));
        head.addView(top);
        LinearLayout facts = Ui.line(a);
        facts.addView(pill(g.open ? "Public" : "Private", RAISED, GREEN, null));
        TextView count = Ui.text(a, members == null ? "" : members.size()
                + (members.size() == 1 ? " member" : " members"), 13, GREY);
        count.setPadding(Ui.dp(a, 12), 0, 0, 0);
        facts.addView(count);
        Ui.add(head, facts, 8);
        LinearLayout code = Ui.line(a);
        code.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        code.setBackground(Ui.round(a, RAISED, 14));
        code.addView(Ui.text(a, "Invite code", 13, GREY), Ui.grow());
        code.addView(Ui.bold(a, g.code + "   Copy", 15, WHITE));
        code.setOnClickListener(v -> {
            ((ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("code", g.code));
            a.toast("Code copied");
        });
        Ui.add(head, code, 14);
        Ui.add(page, head, 18);

        Ui.add(page, Ui.segmented(a, new String[]{"This week", "Today"}, period, GREEN, i -> {
            period = i;
            a.render();
        }), 16);

        if (members == null) {
            note(page, loading ? "Loading the ranking…" : "Ranking not loaded.");
        } else {
            List<Cloud.Member> ranked = new ArrayList<>(members);
            Collections.sort(ranked, (x, y) -> period == 0 ? y.total - x.total : y.today - x.today);
            for (int i = 0; i < ranked.size(); i++) rank(page, g, ranked.get(i), i);
        }
        LinearLayout links = new LinearLayout(a);
        links.setGravity(Gravity.CENTER);
        links.addView(pill("Refresh", CARD, GREEN, this::refresh));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gap.leftMargin = Ui.dp(a, 10);
        links.addView(pill("Report", CARD, GREY, () -> About.feedback(a)), gap);
        Ui.add(page, links, 18);
    }

    private void rank(LinearLayout page, final Cloud.Group g, final Cloud.Member m, int place) {
        boolean self = m.uid.equals(Cloud.uid(a)), medal = place < 3;
        LinearLayout row = Ui.line(a);
        row.setPadding(Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        int back = medal ? Ui.mix(MEDALS[place], CARD, 0.13f) : CARD;
        row.setBackground(self ? Ui.outline(a, back, GREEN, 20) : Ui.round(a, back, 20));
        TextView number = Ui.centered(Ui.bold(a, String.valueOf(place + 1), 14, medal ? BLACK : GREY));
        if (medal) number.setBackground(Ui.round(a, MEDALS[place], 15));
        row.addView(number, Ui.fixed(a, 30, 30));
        LinearLayout.LayoutParams face = Ui.fixed(a, 42, 42);
        face.leftMargin = Ui.dp(a, 12);
        row.addView(new AvatarView(a, m.avatar), face);
        TextView name = Ui.bold(a, (place == 0 ? "👑 " : "") + m.nick + (self ? " (you)" : ""), 15, WHITE);
        name.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 8), 0);
        row.addView(name, Ui.grow());
        row.addView(Ui.bold(a, StatsMath.duration((period == 0 ? m.total : m.today) * Session.MINUTE), 15,
                medal ? MEDALS[place] : WHITE));
        if (g.mine && !self) {
            TextView out = Ui.text(a, "   ✕", 15, GREY);
            out.setContentDescription("Remove " + m.nick);
            out.setOnClickListener(v -> a.confirm("Remove " + m.nick + "?", "They leave this group.", "Remove",
                    () -> Cloud.run(() -> {
                        Cloud.remove(a, g.code, m.uid);
                        return null;
                    }, (done, error) -> {
                        message = error;
                        refresh();
                    })));
            row.addView(out);
        }
        Ui.add(page, row, 8);
    }

    // ---------------- not in a group ----------------

    private void outside(LinearLayout page) {
        LinearLayout start = card();
        start.addView(Ui.bold(a, "Study with friends", 20, WHITE));
        start.addView(Ui.text(a, "You can be in one group at a time.", 13, GREY));
        Ui.add(start, Ui.button(a, "Create a group", GREEN, this::createSheet), 16);
        Ui.add(start, Ui.button(a, "Join with a code", RAISED, this::joinSheet), 10);
        Ui.add(page, start, 18);

        Ui.add(page, Ui.bold(a, "Public groups", 18, WHITE), 26);
        if (open == null) note(page, loading ? "Loading…" : "Could not load. Open this tab again.");
        else if (open.isEmpty()) note(page, "No public groups yet. Make the first one.");
        for (int i = 0; open != null && i < open.size(); i++) {
            final Cloud.Group g = open.get(i);
            LinearLayout row = Ui.line(a);
            row.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
            row.setBackground(Ui.round(a, CARD, 20));
            TextView letter = Ui.centered(Ui.bold(a, g.name.isEmpty() ? "?" : g.name.substring(0, 1)
                    .toUpperCase(java.util.Locale.ROOT), 18, GREEN));
            letter.setBackground(Ui.round(a, RAISED, 22));
            row.addView(letter, Ui.fixed(a, 44, 44));
            LinearLayout words = Ui.column(a);
            words.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 8), 0);
            words.addView(Ui.bold(a, g.name, 16, WHITE));
            words.addView(Ui.text(a, "Public", 12, GREY));
            row.addView(words, Ui.grow());
            row.addView(pill("Join", GREEN, BLACK, () -> enter(null, () -> Cloud.join(a, g.code))));
            Ui.add(page, row, 10);
        }
    }

    private void redraw() {
        if (a.tab == MainActivity.GROUPS && !a.isDestroyed()) a.render();
    }

    /** In a group: send my time, then read the ranking. Otherwise list the public groups. */
    private void load() {
        loading = true;
        loadedAt = Engine.now();
        final List<Cloud.Group> mine = Cloud.groups(a);
        if (mine.isEmpty()) {
            Cloud.run(() -> Cloud.browse(a), (list, error) -> {
                loading = false;
                message = error;
                if (list != null) open = list;
                redraw();
            });
        } else {
            final String code = mine.get(0).code;
            Cloud.run(() -> {
                Cloud.sync(a);
                return Cloud.members(a, code);
            }, (list, error) -> {
                loading = false;
                message = error;
                if (list != null) members = list;
                redraw();
            });
        }
    }

    private void enter(Dialog sheet, Cloud.Job<String> job) {
        if (sheet != null) sheet.dismiss();
        a.toast("Joining…");
        Cloud.run(job, (code, error) -> {
            message = error;
            refresh();
        });
    }

    private EditText field(String hint, int longest) {
        EditText box = new EditText(a);
        box.setHint(hint);
        box.setSingleLine(true);
        box.setFilters(new InputFilter[]{new InputFilter.LengthFilter(longest)});
        box.setTextColor(Ui.TEXT);
        box.setHintTextColor(Ui.MUTED);
        box.setBackground(Ui.round(a, Ui.CARD, 20));
        box.setPadding(Ui.dp(a, 18), Ui.dp(a, 14), Ui.dp(a, 18), Ui.dp(a, 14));
        return box;
    }

    private void createSheet() {
        LinearLayout box = Ui.column(a);
        final Dialog sheet = Ui.sheet(a, box);
        box.addView(Ui.bold(a, "Create a group", 20, Ui.TEXT));
        final EditText name = field("Group name", 20);
        Ui.add(box, name, 14);
        final boolean[] isPublic = {false};
        Ui.add(box, Ui.segmented(a, new String[]{"Private (code only)", "Public"}, 0, GREEN,
                i -> isPublic[0] = i == 1), 12);
        Ui.add(box, Ui.primary(a, "Create", GREEN, () -> {
            String n = name.getText().toString().trim();
            if (!n.matches(Cloud.GROUP_NAME)) a.toast("Use 3 to 20 letters and numbers, no long numbers.");
            else enter(sheet, () -> Cloud.create(a, n, isPublic[0]));
        }), 16);
    }

    private void joinSheet() {
        LinearLayout box = Ui.column(a);
        final Dialog sheet = Ui.sheet(a, box);
        box.addView(Ui.bold(a, "Join with a code", 20, Ui.TEXT));
        final EditText code = field("6-character code", 6);
        Ui.add(box, code, 14);
        Ui.add(box, Ui.primary(a, "Join", GREEN, () -> {
            String c = code.getText().toString().trim().toUpperCase(java.util.Locale.ROOT);
            if (!c.matches("[A-Z2-9]{6}")) a.toast("The code has 6 characters.");
            else enter(sheet, () -> Cloud.join(a, c));
        }), 16);
    }
}
