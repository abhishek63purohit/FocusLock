package com.study.focuslock;

import android.app.Dialog;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;

final class FocusPage extends Page {
    private static final int[][] PRESETS = {{25, 5, 4}, {50, 10, 2}, {120, 0, 1}};
    private static final String[] PRESET_NAMES = {"Pomodoro\n25 / 5 × 4", "Deep work\n50 / 10 × 2", "Exam\n2 hours"};
    private static final int[] PERCENTS = {0, 5, 10, 15, 20};

    private int focus, rest, rounds, percent;
    private boolean strict;
    private RingView ring;
    private TextView ends;
    private String shown = "";

    FocusPage(MainActivity a) {
        super(a);
        focus = Store.prefs(a).getInt("ui_focus", 25);
        rest = Store.prefs(a).getInt("ui_break", 5);
        rounds = Store.prefs(a).getInt("ui_rounds", 1);
        percent = Store.prefs(a).getInt("ui_emergency", 10);
        strict = Store.flag(a, "ui_strict", false);
    }

    @Override
    int color(Session s) { return s.active ? Ui.stateColor(s) : strict ? Ui.PURPLE : Ui.ACCENT; }

    /** Switched on in settings but not actually running, after giving it time to connect. */
    private boolean stopped() {
        return a.serviceOn() && !BlockerService.running && Engine.now() - FocusApp.startedAt > 3000;
    }

    private String state(Session s) {
        return stopped() + ":" + s.active + ":" + s.paused + ":" + s.inBreak + ":" + s.round + ":" + s.emergency
                + ":" + Engine.unsaved(a);
    }

    @Override
    void tick(Session s) {
        if (!state(s).equals(shown)) {
            a.render();
        } else if (s.active && ring != null) {
            ring.set(s);
            ends.setText(endsAt(s));
        }
    }

    @Override
    void build(LinearLayout page) {
        Session s = Engine.sync(a);
        shown = state(s);
        ring = null;
        if (stopped()) {
            LinearLayout warn = Ui.card(a);
            warn.addView(Ui.bold(a, "Blocking has stopped", 18, Ui.BAD));
            warn.addView(Ui.text(a, "Turn FocusLock off and on again in Accessibility settings.", 13, Ui.MUTED));
            Ui.add(warn, Ui.button(a, "Open Accessibility settings", Ui.RAISED,
                    () -> a.open(new android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))), 10);
            Ui.add(page, warn, 0);
        }
        if (s.active) running(page, s);
        else setup(page);
    }

    private static String clockTime(long inMs) {
        return DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(System.currentTimeMillis() + inMs));
    }

    private static String endsAt(Session s) {
        if (s.paused) return "Paused. The countdown is waiting.";
        if (s.emergency) return "Any app is open. The countdown is waiting.";
        long rest = s.remainingMs;
        int after = s.rounds - s.round;
        if (s.inBreak) rest += after * s.focusMs + Math.max(0, after - 1) * s.breakMs;
        else rest += after * (s.focusMs + s.breakMs);
        return "All done around " + clockTime(rest);
    }

    // ---------------- running ----------------

    private void running(LinearLayout page, Session s) {
        LinearLayout top = Ui.line(a);
        top.addView(Ui.bold(a, s.inBreak ? "Take a breather" : "Stay with it", 24, Ui.TEXT), Ui.grow());
        if (s.strict) top.addView(Ui.tag(a, "STRICT", Ui.PURPLE));
        page.addView(top);

        ring = new RingView(a);
        ring.set(s);
        Ui.add(page, ring, 4);
        ends = Ui.centered(Ui.text(a, endsAt(s), 14, Ui.MUTED));
        page.addView(ends);

        if (s.rounds > 1) {
            LinearLayout dots = Ui.line(a);
            dots.setGravity(Gravity.CENTER);
            for (int i = 1; i <= Math.min(s.rounds, 12); i++) {
                View dot = new View(a);
                dot.setBackground(Ui.round(a, i < s.round ? Ui.stateColor(s)
                        : i == s.round ? Ui.TEXT : Ui.RAISED, 4));
                LinearLayout.LayoutParams lp = Ui.fixed(a, i == s.round ? 22 : 8, 8);
                lp.leftMargin = lp.rightMargin = Ui.dp(a, 3);
                dots.addView(dot, lp);
            }
            Ui.add(page, dots);
        }

        if (s.emergency || s.canEmergency()) {
            Ui.add(page, Ui.primary(a, s.emergency ? "End emergency and lock again"
                    : "Emergency use  ·  " + Engine.clock(s.emergencyLeftMs), Ui.WARN, () -> {
                Engine.toggleEmergency(a);
                a.render();
            }), 18);
        }

        LinearLayout apps = Ui.card(a);
        apps.addView(Ui.heading(a, "Study apps"));
        apps.addView(Ui.appGrid(a, StudyTube.usableApps(a, s), pkg -> {
            Intent launch = a.getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch != null) a.open(launch);
        }));
        Ui.add(page, apps, 16);

        if (!s.inBreak) {
            LinearLayout more = Ui.card(a);
            more.addView(Ui.heading(a, "Keep going longer"));
            Ui.add(more, Ui.row(a, add(5), add(15), add(30)), 10);
            Ui.add(page, more);
        }

        LinearLayout controls = new LinearLayout(a);
        if (s.paused || s.canPause()) {
            controls.addView(Ui.button(a, s.paused ? "Resume" : "Pause", Ui.RAISED, () -> {
                Engine.pauseOrResume(a);
                a.render();
            }), Ui.weight(a));
        }
        if (!s.strict) {
            controls.addView(Ui.ghost(a, "Stop session", Ui.BAD, () -> a.confirm("Stop this session?",
                    "You still have " + Ui.left(Engine.sync(a).remainingMs)
                    + " in this round. Your progress so far is kept in Stats.", "Stop", () -> {
                        Engine.stop(a);
                        a.render();
                    })), Ui.weight(a));
        }
        Ui.add(page, controls);
        if (s.strict) Ui.add(page, Ui.centered(Ui.text(a, "Strict mode has no stop button.", 13, Ui.MUTED)));
    }

    private TextView add(int minutes) {
        return Ui.button(a, "+" + minutes + " min", Ui.RAISED, () -> {
            Engine.addMinutes(a, minutes);
            a.render();
        });
    }

    // ---------------- not running ----------------

    /** The home screen: today's goal, screen time and one big button. */
    private void setup(LinearLayout page) {
        long done = Store.prefs(a).getLong("done", 0);
        if (done > 0) completed(page, done);

        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String hello = hour < 5 ? "Late night focus" : hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon"
                : "Good evening";
        int streak = StatsData.streak(a);
        LinearLayout head = Ui.line(a);
        head.addView(Ui.bold(a, hello, 26, Ui.TEXT), Ui.grow());
        IconView gear = new IconView(a, IconView.GEAR, Ui.TEXT);
        gear.setBackground(Ui.round(a, Ui.CARD, 22));
        gear.setContentDescription("Settings");
        gear.setOnClickListener(v -> settings());
        Ui.springy(gear);
        head.addView(gear, Ui.fixed(a, 44, 44));
        page.addView(head);
        page.addView(Ui.text(a, streak > 0 ? streak + " day streak" : "One session at a time", 14, Ui.MUTED));

        final int target = Store.prefs(a).getInt("goal_min", 180);
        RingView dial = new RingView(a);
        dial.goal(Store.stat(a, "focus", System.currentTimeMillis()), target * Session.MINUTE);
        dial.setOnClickListener(v -> Ui.type(a, "Daily focus goal", " min", target, 15, 720, minutes -> {
            Store.prefs(a).edit().putInt("goal_min", minutes).apply();
            a.render();
        }));
        Ui.add(page, dial, 10);
        page.addView(Ui.centered(Ui.text(a, "Tap the dial to change your goal", 12, Ui.MUTED)));

        final boolean usage = a.usageAccess();
        LinearLayout tiles = new LinearLayout(a);
        LinearLayout.LayoutParams wide = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.4f);
        wide.rightMargin = Ui.dp(a, 10);
        tiles.addView(tile(usage ? StatsMath.duration(StatsData.today(a)) : "Allow",
                usage ? "Screen time today" : "usage access", usage ? MainActivity.STATS : MainActivity.SETUP), wide);
        tiles.addView(tile(String.valueOf(Store.allowed(a).size()), "Study apps", MainActivity.APPS),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        Ui.add(page, tiles, 18);
        Ui.add(page, week(target * Session.MINUTE), 10);

        Ui.add(page, Ui.primary(a, "Start focus", strict ? Ui.PURPLE : Ui.ACCENT, this::openSettings), 18);
    }

    private void settings() {
        LinearLayout box = Ui.column(a);
        Dialog sheet = Ui.sheet(a, box);
        box.addView(Ui.bold(a, "Settings", 20, Ui.TEXT));
        option(box, sheet, IconView.PEOPLE, "Profile",
                Cloud.nick(a).isEmpty() ? "Nickname and avatar" : Cloud.nick(a), () -> ProfileSheet.show(a));
        option(box, sheet, IconView.GRID, "Shop", "Unlock hair styles and backgrounds",
                () -> Shop.show(a, () -> { }));
        option(box, sheet, IconView.GEAR, "Theme", Ui.THEMES[Ui.chosenTheme(a)], this::chooseTheme);
        option(box, sheet, IconView.CHECK, "About me", "Who built FocusLock and why", () -> About.show(a));
        option(box, sheet, IconView.ALERT, "Send feedback", "Share an idea or report a bug",
                () -> About.feedback(a));
    }

    private void option(LinearLayout box, Dialog sheet, int shape, String name, String about, Runnable open) {
        LinearLayout row = Ui.line(a);
        row.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
        row.setBackground(Ui.round(a, Ui.CARD, 12));
        row.addView(Ui.badge(a, shape, Ui.ACCENT), Ui.fixed(a, 42, 42));
        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 14), 0, 0, 0);
        words.addView(Ui.heading(a, name));
        words.addView(Ui.text(a, about, 13, Ui.MUTED));
        row.addView(words, Ui.grow());
        row.setOnClickListener(v -> {
            sheet.dismiss();
            open.run();
        });
        Ui.springy(row);
        Ui.add(box, row, 10);
    }

    private void chooseTheme() {
        LinearLayout box = Ui.column(a);
        Dialog sheet = Ui.sheet(a, box);
        box.addView(Ui.bold(a, "Colour theme", 20, Ui.TEXT));
        for (int i = 0; i < Ui.THEMES.length; i++) {
            final int which = i;
            boolean on = i == Ui.chosenTheme(a);
            LinearLayout row = Ui.line(a);
            row.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
            row.setBackground(Ui.outline(a, Ui.CARD, on ? Ui.accentOf(i) : Ui.LINE, 12));
            View swatch = new View(a);
            swatch.setBackground(Ui.round(a, Ui.accentOf(i), 17));
            row.addView(swatch, Ui.fixed(a, 34, 34));
            TextView name = Ui.bold(a, Ui.THEMES[i], 16, Ui.TEXT);
            name.setPadding(Ui.dp(a, 14), 0, 0, 0);
            row.addView(name, Ui.grow());
            if (on) row.addView(new IconView(a, IconView.CHECK, Ui.accentOf(i)), Ui.fixed(a, 28, 28));
            row.setOnClickListener(v -> {
                Store.prefs(a).edit().putInt("theme", which).apply();
                Ui.theme(a);
                sheet.dismiss();
                a.recreate();
            });
            Ui.add(box, row, 10);
        }
    }

    private View tile(String value, String name, int tab) {
        LinearLayout card = Ui.card(a);
        card.addView(Ui.bold(a, value, 24, Ui.TEXT));
        card.addView(Ui.text(a, name, 13, Ui.MUTED));
        card.setOnClickListener(v -> a.goTo(tab));
        Ui.springy(card);
        return card;
    }

    /** Focused time on each of the last seven days; a full bar is the daily goal or the best day. */
    private View week(long target) {
        long now = System.currentTimeMillis(), day = 24 * 60 * Session.MINUTE, top = target;
        long[] done = new long[7];
        for (int i = 0; i < 7; i++) {
            done[i] = Store.stat(a, "focus", now - (6 - i) * day);
            top = Math.max(top, done[i]);
        }
        LinearLayout card = Ui.card(a);
        card.addView(Ui.heading(a, "Your week"));
        LinearLayout bars = new LinearLayout(a);
        for (int i = 0; i < 7; i++) {
            LinearLayout column = Ui.column(a);
            column.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            View bar = new View(a);
            bar.setBackground(Ui.round(a, done[i] == 0 ? Ui.RAISED : done[i] >= target ? Ui.GOOD : Ui.ACCENT, 6));
            column.addView(bar, Ui.fixed(a, 16, 6 + (int) (54 * done[i] / top)));
            String name = new java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault())
                    .format(new Date(now - (6 - i) * day));
            column.addView(Ui.centered(Ui.text(a, name, 11, i == 6 ? Ui.TEXT : Ui.MUTED)));
            bars.addView(column, new LinearLayout.LayoutParams(0, Ui.dp(a, 82), 1));
        }
        Ui.add(card, bars, 8);
        return card;
    }

    /** A sheet that slides up with everything about the next session. */
    private void openSettings() {
        if (waitingForDone()) return;
        LinearLayout box = Ui.column(a);
        fill(box, Ui.sheet(a, box));
    }

    private void fill(final LinearLayout box, final Dialog sheet) {
        box.removeAllViews();
        final int color = strict ? Ui.PURPLE : Ui.ACCENT;
        box.addView(Ui.bold(a, "Focus settings", 20, Ui.TEXT));

        LinearLayout presets = new LinearLayout(a);
        for (int i = 0; i < PRESETS.length; i++) {
            int[] p = PRESETS[i];
            presets.addView(Ui.chip(a, PRESET_NAMES[i], focus == p[0] && rest == p[1] && rounds == p[2], color, () -> {
                focus = p[0];
                rest = p[1];
                rounds = p[2];
                fill(box, sheet);
            }), Ui.weight(a));
        }
        Ui.add(box, presets, 12);

        LinearLayout time = Ui.card(a);
        time.addView(Ui.stepper(a, "Focus", " min", focus, 1, 720, 5, v -> { focus = v; fill(box, sheet); }));
        time.addView(Ui.stepper(a, "Break", " min", rest, 0, 60, 1, v -> { rest = v; fill(box, sheet); }));
        time.addView(Ui.stepper(a, "Rounds", "", rounds, 1, 24, 1, v -> { rounds = v; fill(box, sheet); }));
        Ui.add(box, time);

        Ui.add(box, toggle(IconView.LOCK, "Strict mode", "You cannot stop until the timer ends", strict, on -> {
            strict = on == 1;
            fill(box, sheet);
        }));
        int channels = StudyTube.channels(a).size();
        boolean study = Store.flag(a, "yt_study", true);
        String about = !study ? "Off: YouTube is blocked during focus"
                : channels == 0 ? "Add channels on the Apps tab, or YouTube stays blocked"
                : "Only your study channels: " + channels;
        Ui.add(box, toggle(IconView.CHECK, "YouTube study mode", about, study, on -> {
            Store.setFlag(a, "yt_study", on == 1);
            fill(box, sheet);
        }));

        LinearLayout sos = Ui.card(a);
        LinearLayout title = Ui.line(a);
        title.addView(Ui.heading(a, "Emergency time"), Ui.grow());
        final TextView amount = Ui.text(a, emergencyText(), 14, Ui.MUTED);
        title.addView(amount);
        sos.addView(title);
        String[] names = new String[PERCENTS.length];
        int selected = 0;
        for (int i = 0; i < PERCENTS.length; i++) {
            names[i] = PERCENTS[i] + "%";
            if (PERCENTS[i] == percent) selected = i;
        }
        Ui.add(sos, Ui.segmented(a, names, selected, Ui.WARN, i -> {
            percent = PERCENTS[i];
            amount.setText(emergencyText());
        }), 10);
        Ui.add(box, sos);

        long total = (long) focus * rounds + (long) rest * (rounds - 1);
        Ui.add(box, Ui.primary(a, "Start focus now  ·  " + StatsMath.duration(total * Session.MINUTE), color,
                () -> start(sheet)), 18);
        Ui.add(box, Ui.centered(Ui.text(a, "Ends around " + clockTime(total * Session.MINUTE) + "  ·  "
                + Store.allowed(a).size() + " study apps + phone and alarms", 12, Ui.MUTED)), 8);
    }

    /** A settings card with a switch. The pick gets 1 for on and 0 for off. */
    private LinearLayout toggle(int shape, String name, String about, boolean value, Ui.Pick pick) {
        LinearLayout card = Ui.card(a);
        LinearLayout line = Ui.line(a);
        line.addView(Ui.badge(a, shape, value ? Ui.GOOD : Ui.PURPLE), Ui.fixed(a, 42, 42));
        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 8), 0);
        words.addView(Ui.heading(a, name));
        words.addView(Ui.text(a, about, 12, Ui.MUTED));
        line.addView(words, Ui.grow());
        Switch sw = Ui.toggle(a);
        sw.setChecked(value);
        sw.setOnCheckedChangeListener((b, on) -> pick.pick(on ? 1 : 0));
        line.addView(sw);
        card.addView(line);
        return card;
    }

    private String emergencyText() {
        long ms = (long) focus * rounds * percent * Session.MINUTE / 100;
        return percent == 0 ? "None" : Engine.clock(ms) + " in total";
    }

    private void completed(LinearLayout page, long done) {
        Ads.prepare(a);
        LinearLayout card = Ui.card(a);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.addView(Ui.badge(a, IconView.CHECK, Ui.GOOD), Ui.fixed(a, 56, 56));
        card.addView(Ui.centered(Ui.bold(a, "Session complete", 22, Ui.TEXT)));
        card.addView(Ui.centered(Ui.text(a, "You focused for " + Ui.left(done) + ". Your apps are unlocked.",
                14, Ui.MUTED)));
        card.addView(Ui.centered(Ui.text(a, "Tap Done to add it to your stats.", 14, Ui.MUTED)));
        Ui.add(card, Ui.button(a, "Done", Ui.RAISED, () -> Ads.afterSession(a, () -> {
            if (!Engine.unsaved(a)) return;   // already saved
            Store.commitFocus(a);
            SyncJob.schedule(a);
            a.render();
        })));
        Ui.add(page, card, 0);
        page.addView(new View(a), Ui.fixed(a, 1, 18));
    }

    private boolean waitingForDone() {
        if (!Engine.unsaved(a)) return false;
        a.toast("Tap Done to save your last session first");
        return true;
    }

    private void start(Dialog sheet) {
        if (waitingForDone()) {
            sheet.dismiss();
            return;
        }
        if (!a.ready(strict)) {
            sheet.dismiss();
            return;
        }
        if ((long) focus * rounds + (long) rest * (rounds - 1) > 720) {
            a.toast("A session can be 12 hours at most");
            return;
        }
        Runnable go = () -> {
            sheet.dismiss();
            Store.prefs(a).edit().putInt("ui_focus", focus).putInt("ui_break", rest).putInt("ui_rounds", rounds)
                    .putBoolean("ui_strict", strict).putInt("ui_emergency", percent).apply();
            Engine.start(a, focus * Session.MINUTE, rest * Session.MINUTE, rounds, strict, percent);
            a.render();
        };
        if (!strict) go.run();
        else a.confirm("Start strict mode?", "You cannot stop this for " + focus + " minutes × " + rounds
                + " round(s). Settings and uninstall are blocked until it ends.", "Start", go);
    }
}
