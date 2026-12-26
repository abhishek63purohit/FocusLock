package com.study.focuslock;

import android.app.AlertDialog;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class LimitsPage extends Page {
    private static final long DAY = 24 * 60 * Session.MINUTE;
    private static final long[] LENGTHS = {10 * Session.MINUTE, DAY, 3 * DAY, 7 * DAY, 30 * DAY};
    private static final String[] LENGTH_NAMES = {"10 min test", "1 day", "3 days", "7 days", "30 days"};

    // the "new limit" form
    private boolean adding, daily, strict;
    private String target;
    private int length, minutes, passes, passMinutes;

    LimitsPage(MainActivity a) { super(a); }

    @Override
    int color(Session s) { return Ui.PURPLE; }

    @Override
    void leave() { adding = false; }

    @Override
    void build(LinearLayout page) {
        if (adding) {
            form(page);
            return;
        }
        header(page, "Limits", "Limits renew every day until you remove them.");
        List<Rule> rules = Rules.all(a);
        if (rules.isEmpty()) {
            LinearLayout empty = Ui.card(a);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.addView(Ui.badge(a, IconView.HOURGLASS, Ui.PURPLE), Ui.fixed(a, 56, 56));
            Ui.add(empty, Ui.centered(Ui.bold(a, "No limits yet", 18, Ui.TEXT)), 14);
            empty.addView(Ui.centered(Ui.text(a, "For example: give YouTube 2 hours a day.", 14, Ui.MUTED)));
            Ui.add(page, empty, 16);
        }
        long now = Rules.now(a);
        for (Rule r : rules) Ui.add(page, ruleCard(r, now), 14);
        Ui.add(page, Ui.primary(a, "Add a limit", Ui.PURPLE, () -> {
            adding = true;
            target = null;
            daily = true;
            strict = false;
            length = 1;
            minutes = 120;
            passes = 0;
            passMinutes = 5;
            a.render();
        }), 18);
    }

    private View targetIcon(String what) {
        if (what.startsWith("feed:")) return Ui.badge(a, IconView.PLAY, Ui.BAD);
        return Ui.icon(a, what);
    }

    private View ruleCard(Rule r, long now) {
        LinearLayout card = Ui.card(a);
        LinearLayout top = Ui.line(a);
        top.addView(targetIcon(r.target), Ui.fixed(a, 42, 42));
        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 8), 0);
        words.addView(Ui.heading(a, Apps.targetName(a, r.target)));
        words.addView(Ui.text(a, r.strictNow(now) ? "Strict for " + Ui.left(r.endsAt - now)
                : "Renews every day", 12, Ui.MUTED));
        top.addView(words, Ui.grow());
        if (r.strictNow(now)) top.addView(Ui.tag(a, "STRICT", Ui.PURPLE));
        card.addView(top);

        boolean blocked = r.blocked(now);
        String status = r.inPass(now) ? "Emergency pass running"
                : r.limitMs == 0 ? "Blocked completely"
                : blocked ? "Limit reached for today"
                : StatsMath.duration(r.limitMs - r.usedMs) + " left today";
        Ui.add(card, Ui.bold(a, status, 20, blocked ? Ui.BAD : Ui.TEXT), 14);
        if (r.limitMs > 0) {
            Ui.add(card, SplitBar.progress(a, Math.min(r.usedMs, r.limitMs), r.limitMs,
                    blocked ? Ui.BAD : Ui.PURPLE), 8);
            Ui.add(card, Ui.text(a, "Used " + StatsMath.duration(r.usedMs) + " of "
                    + StatsMath.duration(r.limitMs), 12, Ui.MUTED), 6);
        }
        Ui.add(card, Ui.text(a, r.passes == 0 ? "No emergency passes" : r.passesLeft() + " of " + r.passes
                + " passes left today  ·  " + (r.passMs / Session.MINUTE) + " min each", 13, Ui.MUTED), 4);
        if (r.editable(now)) {
            Ui.add(card, Ui.ghost(a, "Remove limit", Ui.BAD, () -> a.confirm("Remove this limit?",
                    Apps.targetName(a, r.target) + " will be unrestricted again.", "Remove", () -> {
                        Rules.remove(a, r.target);
                        a.render();
                    })));
        }
        return card;
    }

    private LinearLayout step(String title) {
        LinearLayout card = Ui.card(a);
        card.addView(Ui.heading(a, title));
        return card;
    }

    private void form(LinearLayout page) {
        header(page, "New limit", "Set it once. It renews every day.");

        LinearLayout what = step("What to limit");
        LinearLayout pick = Ui.line(a);
        pick.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
        pick.setBackground(Ui.outline(a, Ui.BACKGROUND, Ui.LINE, 16));
        if (target != null) pick.addView(targetIcon(target), Ui.fixed(a, 34, 34));
        TextView name = Ui.bold(a, target == null ? "Choose an app or feed" : Apps.targetName(a, target),
                15, Ui.TEXT);
        name.setPadding(Ui.dp(a, 12), 0, 0, 0);
        pick.addView(name, Ui.grow());
        pick.addView(Ui.text(a, "Change", 13, Ui.lighten(Ui.PURPLE)));
        pick.setOnClickListener(v -> pickTarget());
        Ui.add(what, pick, 10);
        Ui.add(page, what, 14);

        LinearLayout how = step("How");
        Ui.add(how, Ui.segmented(a, new String[]{"Daily limit", "Block completely"}, daily ? 0 : 1, Ui.PURPLE, i -> {
            daily = i == 0;
            a.render();
        }), 10);
        if (daily) {
            Ui.add(how, Ui.stepper(a, "Per day", " min", minutes, 1, 1439, 15, v -> { minutes = v; a.render(); }));
        }
        Ui.add(page, how);

        LinearLayout sos = step("Emergency passes");
        sos.addView(Ui.stepper(a, "Passes per day", "", passes, 0, 10, 1, v -> { passes = v; a.render(); }));
        if (passes > 0) {
            sos.addView(Ui.stepper(a, "Each lasts", " min", passMinutes, 1, 60, 1,
                    v -> { passMinutes = v; a.render(); }));
        }
        Ui.add(page, sos);

        LinearLayout lock = Ui.card(a);
        LinearLayout line = Ui.line(a);
        line.addView(Ui.badge(a, IconView.LOCK, Ui.PURPLE), Ui.fixed(a, 42, 42));
        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 8), 0);
        words.addView(Ui.heading(a, "Strict"));
        words.addView(Ui.text(a, "No removing, changing or uninstalling", 12, Ui.MUTED));
        line.addView(words, Ui.grow());
        Switch sw = new Switch(a);
        sw.setChecked(strict);
        sw.setOnCheckedChangeListener((b, on) -> { strict = on; a.render(); });
        line.addView(sw);
        lock.addView(line);
        if (strict) {
            Ui.add(lock, Ui.segmented(a, LENGTH_NAMES, length, Ui.PURPLE, i -> length = i), 10);
        }
        Ui.add(page, lock);

        Ui.add(page, Ui.primary(a, "Save limit", Ui.PURPLE, this::save), 18);
        Ui.add(page, Ui.ghost(a, "Cancel", Ui.MUTED, () -> {
            adding = false;
            a.render();
        }), 10);
    }

    private void pickTarget() {
        final List<String> targets = new ArrayList<>();
        targets.add(Apps.SHORTS);
        targets.add(Apps.REELS);
        targets.add(Apps.SPOTLIGHT);
        Set<String> never = Apps.essentials(a);
        for (String pkg : Apps.selectable(a)) if (!never.contains(pkg)) targets.add(pkg);
        CharSequence[] names = new CharSequence[targets.size()];
        for (int i = 0; i < names.length; i++) names[i] = Apps.targetName(a, targets.get(i));
        new AlertDialog.Builder(a).setTitle("Limit which?")
                .setItems(names, (d, which) -> {
                    target = targets.get(which);
                    a.render();
                })
                .show();
    }

    private void save() {
        if (target == null) {
            a.toast("Choose what to limit");
            return;
        }
        if (!a.ready(strict)) return;
        Runnable go = () -> {
            Rule r = new Rule(target);
            r.limitMs = daily ? minutes * Session.MINUTE : 0;
            r.endsAt = strict ? Rules.now(a) + LENGTHS[length] : 0;
            r.passes = passes;
            r.passMs = passMinutes * Session.MINUTE;
            r.strict = strict;
            if (!Rules.put(a, r)) a.toast("A strict limit is already running for this");
            adding = false;
            a.render();
        };
        if (!strict) go.run();
        else a.confirm("Start strict limit?", Apps.targetName(a, target) + " is in strict mode for "
                + Ui.left(LENGTHS[length]) + ". You cannot change or remove this limit, and FocusLock cannot be "
                + "uninstalled or updated until then.", "Start", go);
    }
}
