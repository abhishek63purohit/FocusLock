package com.study.focuslock;

import android.content.Intent;
import android.view.Gravity;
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

    private static String state(Session s) {
        return s.active + ":" + s.paused + ":" + s.inBreak + ":" + s.round + ":" + s.emergency;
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
                android.view.View dot = new android.view.View(a);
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
                    "Your progress so far is kept in Stats.", "Stop", () -> {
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

    private void setup(LinearLayout page) {
        long done = Store.prefs(a).getLong("done", 0);
        if (done > 0) completed(page, done);

        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String hello = hour < 5 ? "Late night focus" : hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon"
                : "Good evening";
        page.addView(Ui.bold(a, hello, 28, Ui.TEXT));
        long today = Store.stat(a, "focus", System.currentTimeMillis());
        int streak = StatsData.streak(a);
        page.addView(Ui.text(a, StatsMath.duration(today) + " focused today"
                + (streak > 0 ? "  ·  " + streak + " day streak" : ""), 14, Ui.MUTED));

        int color = strict ? Ui.PURPLE : Ui.ACCENT;
        LinearLayout presets = new LinearLayout(a);
        for (int i = 0; i < PRESETS.length; i++) {
            int[] p = PRESETS[i];
            presets.addView(Ui.chip(a, PRESET_NAMES[i], focus == p[0] && rest == p[1] && rounds == p[2], color, () -> {
                focus = p[0];
                rest = p[1];
                rounds = p[2];
                a.render();
            }), Ui.weight(a));
        }
        Ui.add(page, presets, 16);

        LinearLayout time = Ui.card(a);
        time.addView(Ui.stepper(a, "Focus", " min", focus, 1, 720, 5, v -> { focus = v; a.render(); }));
        time.addView(Ui.stepper(a, "Break", " min", rest, 0, 60, 1, v -> { rest = v; a.render(); }));
        time.addView(Ui.stepper(a, "Rounds", "", rounds, 1, 24, 1, v -> { rounds = v; a.render(); }));
        Ui.add(page, time);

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
        Ui.add(page, sos);

        LinearLayout lock = Ui.card(a);
        LinearLayout line = Ui.line(a);
        line.addView(Ui.badge(a, IconView.LOCK, Ui.PURPLE), Ui.fixed(a, 42, 42));
        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 8), 0);
        words.addView(Ui.heading(a, "Strict mode"));
        words.addView(Ui.text(a, "No stop button until time is up", 12, Ui.MUTED));
        line.addView(words, Ui.grow());
        Switch sw = new Switch(a);
        sw.setChecked(strict);
        sw.setOnCheckedChangeListener((b, on) -> {
            strict = on;
            a.render();
        });
        line.addView(sw);
        lock.addView(line);
        Ui.add(page, lock);

        LinearLayout tube = Ui.card(a);
        tube.addView(Ui.heading(a, "YouTube during focus"));
        Ui.add(tube, Ui.segmented(a, new String[]{"Study channels", "Blocked"},
                Store.flag(a, "yt_study", true) ? 0 : 1, color,
                i -> Store.setFlag(a, "yt_study", i == 0)), 10);
        int channels = StudyTube.channels(a).size();
        Ui.add(tube, Ui.text(a, channels == 0
                ? "No study channels yet, so YouTube stays blocked. Add them on the Apps tab."
                : "Study channels on your list: " + channels, 12, Ui.MUTED), 8);
        Ui.add(page, tube);

        long total = (long) focus * rounds + (long) rest * (rounds - 1);
        Ui.add(page, Ui.primary(a, "Start focusing  ·  " + StatsMath.duration(total * Session.MINUTE), color,
                this::start), 18);
        Ui.add(page, Ui.centered(Ui.text(a, "Ends around " + clockTime(total * Session.MINUTE) + "  ·  "
                + Store.allowed(a).size() + " study apps + phone and alarms", 12, Ui.MUTED)), 8);
    }

    private String emergencyText() {
        long ms = (long) focus * rounds * percent * Session.MINUTE / 100;
        return percent == 0 ? "None" : Engine.clock(ms) + " in total";
    }

    private void completed(LinearLayout page, long done) {
        LinearLayout card = Ui.card(a);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.addView(Ui.badge(a, IconView.CHECK, Ui.GOOD), Ui.fixed(a, 56, 56));
        card.addView(Ui.centered(Ui.bold(a, "Session complete", 22, Ui.TEXT)));
        card.addView(Ui.centered(Ui.text(a, "You focused for " + Ui.left(done) + ". Your apps are unlocked.",
                14, Ui.MUTED)));
        Ui.add(card, Ui.button(a, "Done", Ui.RAISED, () -> {
            Store.prefs(a).edit().remove("done").apply();
            a.render();
        }));
        Ui.add(page, card, 0);
        page.addView(new android.view.View(a), Ui.fixed(a, 1, 18));
    }

    private void start() {
        if (!a.ready(strict)) return;
        if ((long) focus * rounds + (long) rest * (rounds - 1) > 720) {
            a.toast("A session can be 12 hours at most");
            return;
        }
        Runnable go = () -> {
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
