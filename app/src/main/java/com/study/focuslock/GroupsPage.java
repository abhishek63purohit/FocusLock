package com.study.focuslock;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Your one group and its ranking, or the ways to get into one. Black, with green accents. */
final class GroupsPage extends Page {
    static final int BLACK = 0xFF000000;
    private static final int CARD = 0xFF161618, RAISED = 0xFF232327, EDGE = 0xFF333338, GREEN = 0xFF4ADE80, WHITE = 0xFFFFFFFF,
            GREY = 0xFF9A9AA2;
    private static final int[] MEDALS = {0xFFFFC94A, 0xFFC9CED6, 0xFFD08B5B};   // gold, silver, bronze

    private List<Cloud.Member> members;   // null until loaded
    private List<Cloud.Group> open;       // public groups; null until loaded
    private String message;
    private boolean loading;
    private long loadedAt;
    private int period;                   // 0 this week, 1 today
    private boolean all;                  // show every public group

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
        LinearLayout title = Ui.line(a);
        title.addView(Ui.bold(a, "Focus Groups", 22, WHITE), Ui.grow());
        title.addView(button("?  Help", CARD, WHITE, this::helpSheet));
        page.addView(title);
        if (!Cloud.ready(a)) {
            note(page, "Groups is not set up in this build.");
            return;
        }
        if (message != null) note(page, message);
        if (Cloud.nick(a).isEmpty()) {
            LinearLayout box = card();
            box.setBackground(Ui.dashed(a, BLACK, EDGE, 14));
            box.addView(Ui.bold(a, "Make your profile first", 17, WHITE));
            box.addView(Ui.text(a, "A nickname and an avatar. Change them later in Settings.", 13, GREY));
            Ui.add(box, button("Set up profile", GREEN, BLACK, () -> ProfileSheet.show(a)), 14);
            Ui.add(page, box, 24);
            return;
        }
        List<Cloud.Group> mine = Cloud.groups(a);
        if (mine.isEmpty()) outside(page);
        else inside(page, mine.get(0));
        if (!loading && Engine.now() - loadedAt > 30_000) load();
    }

    // ---------------- shared pieces ----------------

    private LinearLayout card() {
        LinearLayout card = Ui.column(a);
        card.setPadding(Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16));
        card.setBackground(Ui.round(a, CARD, 14));
        return card;
    }

    private void note(LinearLayout page, String words) {
        LinearLayout card = card();
        card.addView(Ui.text(a, words, 14, GREY));
        Ui.add(page, card, 12);
    }

    private TextView button(String words, int back, int ink, Runnable action) {
        TextView b = Ui.centered(Ui.bold(a, words, 13, ink));
        b.setPadding(Ui.dp(a, 16), Ui.dp(a, 10), Ui.dp(a, 16), Ui.dp(a, 10));
        b.setBackground(Ui.round(a, back, 10));
        b.setOnClickListener(v -> action.run());
        Ui.springy(b);
        return b;
    }

    /** "Your groups ............ + Create group" */
    private void section(LinearLayout page, String name, String link, Runnable action) {
        LinearLayout line = Ui.line(a);
        line.addView(Ui.bold(a, name, 17, WHITE), Ui.grow());
        if (link != null) {
            TextView l = Ui.bold(a, link, 14, GREEN);
            l.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), 0, Ui.dp(a, 8));
            l.setOnClickListener(v -> action.run());
            line.addView(l);
        }
        Ui.add(page, line, 24);
    }

    private TextView tile(String name) {
        int[] colors = {GREEN, 0xFF60A5FA, 0xFFFBBF24, 0xFFF472B6, 0xFFA78BFA};
        int color = colors[(name.hashCode() & 0x7fffffff) % colors.length];
        TextView t = Ui.centered(Ui.bold(a, name.isEmpty() ? "?" : name.substring(0, 1)
                .toUpperCase(java.util.Locale.ROOT), 20, color));
        t.setBackground(Ui.round(a, Ui.mix(color, CARD, 0.16f), 12));
        return t;
    }

    private LinearLayout words(String name, String about) {
        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 8), 0);
        TextView n = Ui.bold(a, name, 16, WHITE);
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(n);
        words.addView(Ui.text(a, about, 13, GREY));
        return words;
    }

    private void refresh() {
        members = null;
        open = null;
        loadedAt = 0;
        redraw();
    }

    // ---------------- not in a group ----------------

    private void outside(LinearLayout page) {
        section(page, "Your groups", "+  Create group", this::createSheet);
        LinearLayout box = card();
        box.setBackground(Ui.dashed(a, BLACK, EDGE, 14));
        LinearLayout line = Ui.line(a);
        TextView plus = Ui.centered(Ui.text(a, "+", 26, GREEN));
        plus.setBackground(Ui.round(a, Ui.mix(GREEN, BLACK, 0.14f), 12));
        line.addView(plus, Ui.fixed(a, 52, 52));
        LinearLayout text = Ui.column(a);
        text.setPadding(Ui.dp(a, 14), 0, 0, 0);
        text.addView(Ui.bold(a, "Start a study group", 16, WHITE));
        LinearLayout faces = new LinearLayout(a);
        faces.addView(new AvatarView(a, Cloud.avatar(a)), Ui.fixed(a, 28, 28));
        for (int i = 0; i < 3; i++) {
            View empty = new View(a);
            empty.setBackground(Ui.outline(a, RAISED, BLACK, 14));
            LinearLayout.LayoutParams lp = Ui.fixed(a, 28, 28);
            lp.leftMargin = -Ui.dp(a, 8);
            faces.addView(empty, lp);
        }
        Ui.add(text, faces, 8);
        line.addView(text, Ui.grow());
        box.addView(line);
        box.setOnClickListener(v -> createSheet());
        Ui.add(page, box, 8);
        Ui.add(page, button("Have an invite code?  Join", CARD, WHITE, this::joinSheet), 10);

        boolean more = open != null && open.size() > 4;
        section(page, "Suggested groups", more ? (all ? "Show less" : "View all") : null, () -> {
            all = !all;
            a.render();
        });
        if (open == null) note(page, loading ? "Loading…" : "Could not load. Open this tab again.");
        else if (open.isEmpty()) note(page, "No public groups yet. Make the first one.");
        for (int i = 0; open != null && i < (all ? open.size() : Math.min(open.size(), 4)); i++) {
            final Cloud.Group g = open.get(i);
            LinearLayout row = Ui.line(a);
            row.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
            row.setBackground(Ui.round(a, CARD, 14));
            row.addView(tile(g.name), Ui.fixed(a, 52, 52));
            row.addView(words(g.name, "Public group"), Ui.grow());
            row.addView(button("Join", WHITE, BLACK, () -> enter(null, () -> Cloud.join(a, g.code))));
            Ui.add(page, row, 10);
        }
    }

    // ---------------- in a group ----------------

    private void inside(LinearLayout page, final Cloud.Group g) {
        section(page, "Your group", null, null);
        LinearLayout head = card();
        LinearLayout top = Ui.line(a);
        top.addView(tile(g.name), Ui.fixed(a, 52, 52));
        String count = members == null ? "" : ",  " + members.size() + (members.size() == 1 ? " member" : " members");
        top.addView(words(g.name, (g.open ? "Public" : "Private") + count), Ui.grow());
        top.addView(button("Exit", RAISED, Ui.BAD, () -> a.confirm("Exit this group?",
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
        LinearLayout code = Ui.line(a);
        code.setPadding(Ui.dp(a, 14), Ui.dp(a, 11), Ui.dp(a, 14), Ui.dp(a, 11));
        code.setBackground(Ui.dashed(a, CARD, EDGE, 10));
        code.addView(Ui.text(a, "Invite code", 13, GREY), Ui.grow());
        code.addView(Ui.bold(a, g.code, 15, WHITE));
        TextView copy = Ui.bold(a, "Copy", 14, GREEN);
        copy.setPadding(Ui.dp(a, 16), 0, 0, 0);
        code.addView(copy);
        code.setOnClickListener(v -> {
            ((ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("code", g.code));
            a.toast("Code copied");
        });
        Ui.add(head, code, 14);
        Ui.add(page, head, 8);

        LinearLayout tabs = new LinearLayout(a);
        String[] names = {"This week", "Today"};
        for (int i = 0; i < names.length; i++) {
            final int which = i;
            LinearLayout tab = Ui.column(a);
            TextView n = Ui.centered(Ui.bold(a, names[i], 14, i == period ? WHITE : GREY));
            n.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 10));
            tab.addView(n);
            View under = new View(a);
            under.setBackgroundColor(i == period ? GREEN : EDGE);
            tab.addView(under, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 2)));
            tab.setOnClickListener(v -> {
                period = which;
                a.render();
            });
            tabs.addView(tab, Ui.grow());
        }
        Ui.add(page, tabs, 14);

        if (members == null) {
            note(page, loading ? "Loading the ranking…" : "Ranking not loaded.");
        } else {
            List<Cloud.Member> ranked = new ArrayList<>(members);
            Collections.sort(ranked, (x, y) -> period == 0 ? y.total - x.total : y.today - x.today);
            for (int i = 0; i < ranked.size(); i++) rank(page, g, ranked.get(i), i);
        }
        LinearLayout links = new LinearLayout(a);
        links.setGravity(Gravity.CENTER);
        links.addView(button("Refresh", CARD, GREEN, this::refresh));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gap.leftMargin = Ui.dp(a, 10);
        links.addView(button("Report", CARD, GREY, () -> About.feedback(a)), gap);
        Ui.add(page, links, 18);
    }

    private void rank(LinearLayout page, final Cloud.Group g, final Cloud.Member m, int place) {
        boolean self = m.uid.equals(Cloud.uid(a)), medal = place < 3;
        LinearLayout row = Ui.line(a);
        row.setPadding(Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12));
        if (self) row.setBackground(Ui.round(a, Ui.mix(GREEN, BLACK, 0.12f), 10));
        TextView number = Ui.centered(Ui.bold(a, String.valueOf(place + 1), 13, medal ? BLACK : GREY));
        if (medal) number.setBackground(Ui.round(a, MEDALS[place], 13));
        row.addView(number, Ui.fixed(a, 26, 26));
        LinearLayout.LayoutParams face = Ui.fixed(a, 42, 42);
        face.leftMargin = Ui.dp(a, 14);
        row.addView(new AvatarView(a, m.avatar), face);
        TextView name = Ui.bold(a, m.nick + (place == 0 ? "  👑" : "") + (self ? "  (you)" : ""), 15, WHITE);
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
        Ui.add(page, row, 4);
        View line = new View(a);
        line.setBackgroundColor(RAISED);
        page.addView(line, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 1)));
    }

    private void helpSheet() {
        LinearLayout box = Ui.column(a);
        Ui.sheet(a, box);
        box.addView(Ui.bold(a, "How groups work", 20, Ui.TEXT));
        for (String s : new String[]{"You can be in one group at a time.",
                "Only your focus session time counts. The week starts on Monday.",
                "Others in your group see your nickname, avatar and time, nothing else.",
                "See something wrong? Use Report under the ranking."}) {
            Ui.add(box, Ui.text(a, s, 15, Ui.MUTED), 12);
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
                if (Cloud.groups(a).isEmpty()) loadedAt = 0;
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
