package com.study.focuslock;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.admin.DevicePolicyManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int TIMER = 0, APPS = 1, LIMITS = 2, INSIGHTS = 3, SETUP = 4;
    private static final String[] TABS = {"Focus", "Apps", "Limits", "Stats", "Setup"};

    /** True while this screen is in front, so the floating timer can stay out of the way. */
    static boolean visible;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView[] tabs = new TextView[TABS.length];
    private LinearLayout root, page;
    private ScrollView scroll;
    private int tab = TIMER, shownTab = -1;
    private RingView ring;
    private String shownState = "";
    private int emergencyPercent = 10;

    // the "new limit" form
    private boolean adding;
    private String newTarget;
    private boolean newDaily = true, newStrict = false;
    private long newLength = 24 * 60 * Session.MINUTE;
    private String newMinutes = "180", newPasses = "3", newPassMinutes = "5";

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            Session s = Engine.sync(MainActivity.this);
            if (tab == TIMER) {
                if (!state(s).equals(shownState)) render();
                else if (ring != null) ring.set(s);
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(Ui.BACKGROUND);
        getWindow().setNavigationBarColor(Ui.BACKGROUND);
        root = Ui.column(this);
        scroll = new ScrollView(this);
        page = Ui.page(this);
        page.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 24));
        scroll.addView(page);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout bar = new LinearLayout(this);
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 8));
        for (int i = 0; i < TABS.length; i++) {
            final int which = i;
            tabs[i] = Ui.button(this, TABS[i], Ui.BACKGROUND, new Runnable() {
                public void run() { tab = which; adding = false; render(); }
            });
            tabs[i].setTextSize(13);
            bar.addView(tabs[i], Ui.weight(this));
        }
        root.addView(bar);
        setContentView(root);
        emergencyPercent = Store.prefs(this).getInt("ui_emergency", 10);
        if (!serviceOn()) tab = SETUP;
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
        render();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        visible = false;
        handler.removeCallbacks(tick);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        tab = TIMER;
    }

    private static String state(Session s) {
        return s.active + ":" + s.paused + ":" + s.inBreak + ":" + s.round + ":" + s.emergency;
    }

    private void render() {
        Session s = Engine.sync(this);
        int y = scroll.getScrollY();
        page.removeAllViews();
        ring = null;
        int color = s.active ? Ui.stateColor(s) : tab == LIMITS ? Ui.PURPLE : Ui.ACCENT;
        root.setBackground(Ui.backdrop(color));
        for (int i = 0; i < TABS.length; i++) Ui.paint(tabs[i], i == tab ? color : Ui.BACKGROUND);
        if (tab == TIMER) timerPage();
        else if (tab == APPS) appsPage();
        else if (tab == LIMITS) limitsPage();
        else if (tab == INSIGHTS) insightsPage();
        else setupPage();
        if (tab != shownTab) {
            Ui.enter(page);
            scroll.scrollTo(0, 0);
        } else {
            scroll.scrollTo(0, y);
        }
        shownTab = tab;
        hideFromRecents(s.active || Rules.anyStrict(this));
    }

    /** While something is locked, keep the app out of Recents so it cannot be swiped away. */
    private void hideFromRecents(boolean hide) {
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        for (ActivityManager.AppTask task : am.getAppTasks()) task.setExcludeFromRecents(hide);
    }

    private TextView title(String big, String small) {
        TextView t = Ui.text(this, big, 28, Ui.TEXT);
        page.addView(t);
        TextView sub = Ui.text(this, small, 14, Ui.MUTED);
        page.addView(sub);
        return t;
    }

    private Switch toggle(String label, boolean checked, boolean enabled,
                          CompoundButton.OnCheckedChangeListener listener) {
        Switch sw = new Switch(this);
        sw.setText(label);
        sw.setTextColor(Ui.TEXT);
        sw.setTextSize(16);
        sw.setChecked(checked);
        sw.setEnabled(enabled);
        sw.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        sw.setOnCheckedChangeListener(listener);
        return sw;
    }

    private boolean adminOn() {
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        return dpm.isAdminActive(new ComponentName(this, AdminReceiver.class));
    }

    /** Blocking needs the service; strict locks also need uninstall protection. */
    private boolean ready(boolean strict) {
        if (!serviceOn()) toast("Turn on the FocusLock accessibility service first");
        else if (strict && !adminOn()) toast("Strict needs Uninstall protection. Turn it on in Setup.");
        else return true;
        tab = SETUP;
        render();
        return false;
    }

    private void confirm(String title, String message, final Runnable go) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setPositiveButton("Start", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { go.run(); }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static int value(EditText e) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    // ---------------- Focus ----------------

    private void timerPage() {
        final Session s = Engine.sync(this);
        shownState = state(s);
        if (s.active) runningPage(s);
        else startPage();
    }

    private void runningPage(final Session s) {
        ring = new RingView(this);
        ring.set(s);
        page.addView(ring);
        TextView label = Ui.text(this, (s.strict ? "Strict mode  ·  " : "") + "round " + s.round + " of " + s.rounds,
                15, Ui.MUTED);
        label.setGravity(Gravity.CENTER);
        page.addView(label);

        if (s.emergency || s.canEmergency()) {
            Ui.add(page, Ui.button(this, s.emergency ? "End emergency and lock again"
                    : "Emergency use  ·  " + Engine.clock(s.emergencyLeftMs) + " left", Ui.WARN, new Runnable() {
                public void run() { Engine.toggleEmergency(MainActivity.this); render(); }
            }));
        }
        if (!s.inBreak) Ui.add(page, Ui.row(this, addButton(5), addButton(15), addButton(30)));
        if (s.paused || s.canPause()) {
            Ui.add(page, Ui.button(this, s.paused ? "Resume" : "Pause", Ui.CARD, new Runnable() {
                public void run() { Engine.pauseOrResume(MainActivity.this); render(); }
            }));
        }
        if (!s.strict) {
            Ui.add(page, Ui.button(this, "Stop session", Ui.BAD, new Runnable() {
                public void run() { Engine.stop(MainActivity.this); render(); }
            }));
        } else {
            page.addView(Ui.text(this, "Strict mode has no stop button.", 13, Ui.MUTED));
        }
        LinearLayout apps = Ui.card(this);
        apps.addView(Ui.heading(this, "Open a study app"));
        apps.addView(Ui.appGrid(this, Store.allowed(this), new Ui.AppTap() {
            public void tap(String pkg) {
                Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null) open(launch);
            }
        }));
        Ui.add(page, apps);
    }

    private TextView addButton(final int minutes) {
        return Ui.button(this, "+" + minutes + " min", Ui.CARD, new Runnable() {
            public void run() { Engine.addMinutes(MainActivity.this, minutes); render(); }
        });
    }

    private void startPage() {
        long done = Store.prefs(this).getLong("done", 0);
        if (done > 0) {
            LinearLayout card = Ui.card(this);
            TextView big = Ui.text(this, "Session complete", 24, Ui.GOOD);
            big.setGravity(Gravity.CENTER);
            TextView sub = Ui.text(this, "You focused for " + Ui.left(done) + ". Your apps are unlocked.",
                    15, Ui.TEXT);
            sub.setGravity(Gravity.CENTER);
            card.addView(big);
            card.addView(sub);
            Ui.add(card, Ui.button(this, "Done", Ui.GOOD, new Runnable() {
                public void run() {
                    Store.prefs(MainActivity.this).edit().remove("done").apply();
                    render();
                }
            }));
            Ui.add(page, card);
        }
        title("Ready to focus?", Store.allowed(this).size() + " study apps selected. Phone and alarms always work.");

        final EditText focus = Ui.number(this, String.valueOf(Store.prefs(this).getInt("ui_focus", 25)));
        final EditText brk = Ui.number(this, String.valueOf(Store.prefs(this).getInt("ui_break", 5)));
        final EditText rounds = Ui.number(this, String.valueOf(Store.prefs(this).getInt("ui_rounds", 1)));
        LinearLayout card = Ui.card(this);
        card.addView(Ui.row(this, preset("25 / 5  x4", focus, brk, rounds, 25, 5, 4),
                preset("50 / 10  x2", focus, brk, rounds, 50, 10, 2),
                preset("2 h", focus, brk, rounds, 120, 0, 1)));
        Ui.add(card, Ui.row(this, Ui.field(this, "Focus min", focus), Ui.field(this, "Break min", brk),
                Ui.field(this, "Rounds", rounds)));
        Ui.add(page, card);

        LinearLayout sos = Ui.card(this);
        sos.addView(Ui.heading(this, "Emergency time"));
        final TextView[] chips = new TextView[5];
        final int[] percents = {0, 5, 10, 15, 20};
        for (int i = 0; i < chips.length; i++) {
            final int percent = percents[i];
            chips[i] = Ui.button(this, percent + "%", percent == emergencyPercent ? Ui.WARN : Ui.BACKGROUND,
                    new Runnable() {
                        public void run() {
                            emergencyPercent = percent;
                            for (int j = 0; j < chips.length; j++) {
                                Ui.paint(chips[j], percents[j] == percent ? Ui.WARN : Ui.BACKGROUND);
                            }
                        }
                    });
        }
        sos.addView(Ui.row(this, chips));
        sos.addView(Ui.text(this, "Share of your total focus time when any app can be used. "
                + "The countdown waits while you use it.", 12, Ui.MUTED));
        Ui.add(page, sos);

        final Switch strict = toggle("Strict mode (cannot be cancelled)", Store.flag(this, "ui_strict", false), true, null);
        Ui.add(page, strict);
        Ui.add(page, Ui.button(this, "Start", Ui.ACCENT, new Runnable() {
            public void run() { confirmStart(value(focus), value(brk), value(rounds), strict.isChecked()); }
        }));
    }

    private TextView preset(String name, final EditText focus, final EditText brk, final EditText rounds,
                            final int f, final int b, final int r) {
        return Ui.button(this, name, Ui.BACKGROUND, new Runnable() {
            public void run() {
                focus.setText(String.valueOf(f));
                brk.setText(String.valueOf(b));
                rounds.setText(String.valueOf(r));
            }
        });
    }

    private void confirmStart(final int focus, final int brk, final int rounds, final boolean strict) {
        if (!ready(strict)) return;
        if (focus < 1 || brk < 0 || rounds < 1 || rounds > 24
                || (long) focus * rounds + (long) brk * (rounds - 1) > 720) {
            toast("Use at least 1 minute, up to 24 rounds and 12 hours in total");
            return;
        }
        final Runnable go = new Runnable() {
            public void run() {
                Store.prefs(MainActivity.this).edit().putInt("ui_focus", focus).putInt("ui_break", brk)
                        .putInt("ui_rounds", rounds).putBoolean("ui_strict", strict)
                        .putInt("ui_emergency", emergencyPercent).apply();
                Engine.start(MainActivity.this, focus * Session.MINUTE, brk * Session.MINUTE, rounds, strict,
                        emergencyPercent);
                render();
            }
        };
        if (!strict) go.run();
        else confirm("Start strict mode?", "You cannot stop this for " + focus + " minutes x " + rounds
                + " round(s). Settings and uninstall are blocked until it ends.", go);
    }

    // ---------------- Apps ----------------

    private void appsPage() {
        final boolean locked = Engine.sync(this).active;
        title("Apps", locked ? "Frozen until the session ends." : "Choose what stays usable while you focus.");

        LinearLayout feeds = Ui.card(this);
        feeds.addView(Ui.heading(this, "Block short videos while focusing"));
        feeds.addView(feedSwitch("YouTube Shorts", "block_youtube", locked));
        feeds.addView(feedSwitch("Instagram Reels", "block_instagram", locked));
        feeds.addView(feedSwitch("Snapchat Spotlight", "block_snapchat", locked));
        feeds.addView(Ui.text(this, "To block them outside sessions too, add a rule on the Limits tab.", 12, Ui.MUTED));
        Ui.add(page, feeds);

        LinearLayout list = Ui.card(this);
        list.addView(Ui.heading(this, "Study apps"));
        final Set<String> allowed = Store.allowed(this);
        for (final String pkg : Apps.selectable(this)) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(Ui.icon(this, pkg), new LinearLayout.LayoutParams(Ui.dp(this, 32), Ui.dp(this, 32)));
            Switch sw = toggle(Apps.label(this, pkg), allowed.contains(pkg), !locked,
                    new CompoundButton.OnCheckedChangeListener() {
                        public void onCheckedChanged(CompoundButton b, boolean on) {
                            if (Engine.sync(MainActivity.this).active) return;
                            if (on) allowed.add(pkg);
                            else allowed.remove(pkg);
                            Store.setAllowed(MainActivity.this, allowed);
                        }
                    });
            sw.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), 0, Ui.dp(this, 10));
            row.addView(sw, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            list.addView(row);
        }
        Ui.add(page, list);
    }

    private Switch feedSwitch(String label, final String key, boolean locked) {
        return toggle(label, Store.flag(this, key, true), !locked, new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean on) {
                if (!Engine.sync(MainActivity.this).active) Store.setFlag(MainActivity.this, key, on);
            }
        });
    }

    // ---------------- Limits ----------------

    private void limitsPage() {
        title("Limits", "Daily limits and multi-day blocks. They work with or without a focus session.");
        if (adding) {
            newLimitForm();
            return;
        }
        long now = Rules.now(this);
        for (final Rule r : Rules.all(this)) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.heading(this, Apps.targetName(this, r.target)));
            card.addView(Ui.text(this, (r.limitMs == 0 ? "Blocked completely" : "Used " + Ui.left(r.usedMs)
                    + " of " + Ui.left(r.limitMs) + " today"), 15, r.blocked(now) ? Ui.BAD : Ui.GOOD));
            if (r.limitMs > 0) {
                ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
                bar.setMax(1000);
                bar.setProgress((int) Math.min(1000, r.usedMs * 1000 / r.limitMs));
                card.addView(bar);
            }
            card.addView(Ui.text(this, Ui.left(r.endsAt - now) + " left"
                    + (r.passes > 0 ? "  ·  " + r.passesLeft() + " of " + r.passes + " passes today ("
                    + (r.passMs / Session.MINUTE) + " min each)" : "  ·  no passes")
                    + (r.strict ? "  ·  STRICT" : ""), 13, Ui.MUTED));
            if (r.editable(now)) {
                Ui.add(card, Ui.button(this, "Remove", Ui.BACKGROUND, new Runnable() {
                    public void run() { Rules.remove(MainActivity.this, r.target); render(); }
                }));
            }
            Ui.add(page, card);
        }
        Ui.add(page, Ui.button(this, "+ Add a limit", Ui.PURPLE, new Runnable() {
            public void run() { adding = true; newTarget = null; newStrict = false; render(); }
        }));
    }

    private void newLimitForm() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "1. What to limit"));
        Ui.add(card, Ui.button(this, newTarget == null ? "Choose app or feed" : Apps.targetName(this, newTarget),
                Ui.BACKGROUND, new Runnable() {
                    public void run() { pickTarget(); }
                }));

        final EditText minutes = Ui.number(this, newMinutes);
        final EditText passes = Ui.number(this, newPasses);
        final EditText passMinutes = Ui.number(this, newPassMinutes);
        final Runnable keep = new Runnable() {
            public void run() {
                newMinutes = minutes.getText().toString();
                newPasses = passes.getText().toString();
                newPassMinutes = passMinutes.getText().toString();
            }
        };

        Ui.add(card, Ui.heading(this, "2. How"));
        Ui.add(card, Ui.row(this, choice("Daily limit", newDaily, keep, new Runnable() {
            public void run() { newDaily = true; }
        }), choice("Block completely", !newDaily, keep, new Runnable() {
            public void run() { newDaily = false; }
        })));
        if (newDaily) Ui.add(card, Ui.field(this, "Minutes allowed per day (180 = 3 hours)", minutes));

        Ui.add(card, Ui.heading(this, "3. For how long"));
        String[] names = {"10 min test", "1 day", "3 days", "7 days"};
        long day = 24 * 60 * Session.MINUTE;
        final long[] lengths = {10 * Session.MINUTE, day, 3 * day, 7 * day};
        TextView[] chips = new TextView[4];
        for (int i = 0; i < 4; i++) {
            final long length = lengths[i];
            chips[i] = choice(names[i], newLength == length, keep, new Runnable() {
                public void run() { newLength = length; }
            });
        }
        Ui.add(card, Ui.row(this, chips));

        Ui.add(card, Ui.heading(this, "4. Emergency passes"));
        Ui.add(card, Ui.row(this, Ui.field(this, "Passes per day", passes),
                Ui.field(this, "Minutes each", passMinutes)));

        Ui.add(card, toggle("Strict (no changes until it ends)", newStrict, true,
                new CompoundButton.OnCheckedChangeListener() {
                    public void onCheckedChanged(CompoundButton b, boolean on) { newStrict = on; }
                }));
        Ui.add(page, card);

        Ui.add(page, Ui.button(this, "Save limit", Ui.PURPLE, new Runnable() {
            public void run() {
                keep.run();
                saveLimit(newDaily ? value(minutes) : 0, value(passes), value(passMinutes));
            }
        }));
        Ui.add(page, Ui.button(this, "Cancel", Ui.CARD, new Runnable() {
            public void run() { adding = false; render(); }
        }));
    }

    private TextView choice(String name, boolean selected, final Runnable keep, final Runnable pick) {
        return Ui.button(this, name, selected ? Ui.PURPLE : Ui.BACKGROUND, new Runnable() {
            public void run() {
                keep.run();
                pick.run();
                render();
            }
        });
    }

    private void pickTarget() {
        final List<String> targets = new ArrayList<>();
        targets.add(Apps.SHORTS);
        targets.add(Apps.REELS);
        targets.add(Apps.SPOTLIGHT);
        Set<String> never = Apps.essentials(this);
        for (String pkg : Apps.selectable(this)) if (!never.contains(pkg)) targets.add(pkg);
        CharSequence[] names = new CharSequence[targets.size()];
        for (int i = 0; i < names.length; i++) names[i] = Apps.targetName(this, targets.get(i));
        new AlertDialog.Builder(this).setTitle("Limit which?")
                .setItems(names, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        newTarget = targets.get(which);
                        render();
                    }
                })
                .show();
    }

    private void saveLimit(final int minutes, final int passes, final int passMinutes) {
        if (newTarget == null) {
            toast("Choose what to limit");
            return;
        }
        if ((newDaily && (minutes < 1 || minutes > 1439)) || passes < 0 || passes > 10
                || passMinutes < 0 || passMinutes > 60 || (passes > 0 && passMinutes < 1)) {
            toast("Limit 1 to 1439 min, up to 10 passes of 1 to 60 min");
            return;
        }
        if (!ready(newStrict)) return;
        final Runnable go = new Runnable() {
            public void run() {
                Rule r = new Rule(newTarget);
                r.limitMs = minutes * Session.MINUTE;
                r.endsAt = Rules.now(MainActivity.this) + newLength;
                r.passes = passes;
                r.passMs = passMinutes * Session.MINUTE;
                r.strict = newStrict;
                if (!Rules.put(MainActivity.this, r)) toast("A strict limit is already running for this");
                adding = false;
                render();
            }
        };
        if (!newStrict) go.run();
        else confirm("Start strict limit?", Apps.targetName(this, newTarget) + " stays limited for "
                + Ui.left(newLength) + ". You cannot change or remove this, and FocusLock cannot be "
                + "uninstalled or updated until then.", go);
    }

    // ---------------- Stats ----------------

    private UsageMath.Day usage(long start, long end) {
        UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        UsageEvents events = usm.queryEvents(start, end);
        List<UsageMath.Ev> list = new ArrayList<>();
        UsageEvents.Event e = new UsageEvents.Event();
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            list.add(new UsageMath.Ev(e.getPackageName(), e.getClassName(), e.getEventType(), e.getTimeStamp()));
        }
        UsageMath.Day day = UsageMath.compute(list, start, end);
        for (String launcher : Apps.launchers(this)) day.perApp.remove(launcher);
        day.perApp.remove("com.android.systemui");
        return day;
    }

    private static long total(Map<String, Long> map) {
        long sum = 0;
        for (long v : map.values()) sum += v;
        return sum;
    }

    private static String duration(long ms) {
        long m = ms / 60000;
        return m >= 60 ? (m / 60) + " h " + (m % 60) + " min" : m + " min";
    }

    private void insightsPage() {
        if (!usageAccess()) {
            title("Stats", "Your screen time");
            page.addView(Ui.text(this, "Allow usage access to see screen time and unlocks.", 16, Ui.TEXT));
            page.addView(Ui.button(this, "Allow usage access", Ui.ACCENT, new Runnable() {
                public void run() { open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
            }));
            return;
        }
        long now = System.currentTimeMillis();
        long[] screen = new long[7], focus = new long[7];
        String[] labels = new String[7];
        UsageMath.Day today = null;
        for (int i = 0; i < 7; i++) {
            Calendar day = Calendar.getInstance();
            day.add(Calendar.DAY_OF_MONTH, i - 6);
            day.set(Calendar.HOUR_OF_DAY, 0);
            day.set(Calendar.MINUTE, 0);
            day.set(Calendar.SECOND, 0);
            day.set(Calendar.MILLISECOND, 0);
            long start = day.getTimeInMillis();
            day.add(Calendar.DAY_OF_MONTH, 1);
            UsageMath.Day u = usage(start, Math.min(now, day.getTimeInMillis()));
            screen[i] = Math.max(total(u.perApp), Store.stat(this, "screen", start));
            Store.putStat(this, "screen", start, screen[i]);
            focus[i] = Store.stat(this, "focus", start);
            labels[i] = new SimpleDateFormat("EEE", Locale.getDefault()).format(start);
            if (i == 6) today = u;
        }

        final Map<String, Long> apps = today.perApp;
        long productive = 0, distracting = 0;
        for (Map.Entry<String, Long> a : apps.entrySet()) {
            int kind = Apps.kind(this, a.getKey());
            if (kind == Apps.PRODUCTIVE) productive += a.getValue();
            if (kind == Apps.DISTRACTING) distracting += a.getValue();
        }

        title("Stats", "Your screen time");
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "Screen time today", 13, Ui.MUTED));
        card.addView(Ui.text(this, duration(total(apps)), 34, Ui.TEXT));
        card.addView(Ui.text(this, "Unlocks: " + today.unlocks, 16, Ui.TEXT));
        card.addView(Ui.text(this, "Productive: " + duration(productive), 16, Ui.GOOD));
        card.addView(Ui.text(this, "Distracting: " + duration(distracting), 16, Ui.BAD));
        card.addView(Ui.text(this, "Focus timer: " + duration(Store.stat(this, "focus", now)), 16, Ui.ACCENT));
        card.addView(Ui.text(this, "Short videos blocked: " + Store.stat(this, "reels", now)
                + "  ·  Apps blocked: " + Store.stat(this, "blocked", now), 13, Ui.MUTED));
        Ui.add(page, card);

        LinearLayout week = Ui.card(this);
        week.addView(Ui.heading(this, "Last 7 days"));
        week.addView(new BarChart(this, screen, focus, labels));
        week.addView(Ui.text(this, "Grey: screen time. Blue: focus timer.", 12, Ui.MUTED));
        Ui.add(page, week);

        page.addView(Ui.text(this, "Apps today (tap to change type)", 14, Ui.MUTED));
        List<String> order = new ArrayList<>(apps.keySet());
        Collections.sort(order, new Comparator<String>() {
            public int compare(String a, String b) { return Long.compare(apps.get(b), apps.get(a)); }
        });
        for (final String pkg : order) {
            if (apps.get(pkg) < 60000) continue;
            final int kind = Apps.kind(this, pkg);
            String tag = kind == Apps.PRODUCTIVE ? "productive" : kind == Apps.DISTRACTING ? "distracting" : "neutral";
            Ui.add(page, Ui.button(this, Apps.label(this, pkg) + "  ·  " + duration(apps.get(pkg)) + "  ·  " + tag,
                    Ui.CARD, new Runnable() {
                        public void run() {
                            int next = kind == Apps.NEUTRAL ? Apps.PRODUCTIVE
                                    : kind == Apps.PRODUCTIVE ? Apps.DISTRACTING : Apps.NEUTRAL;
                            Store.prefs(MainActivity.this).edit().putInt("kind_" + pkg, next).apply();
                            render();
                        }
                    }));
        }
    }

    // ---------------- Setup ----------------

    private boolean serviceOn() {
        String on = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        ComponentName me = new ComponentName(this, BlockerService.class);
        return on != null && (on.contains(me.flattenToString()) || on.contains(me.flattenToShortString()));
    }

    @SuppressWarnings("deprecation")
    private boolean usageAccess() {
        AppOpsManager ops = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName())
                == AppOpsManager.MODE_ALLOWED;
    }

    private void step(String name, String help, boolean done, boolean checkable, Runnable action) {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, (checkable ? (done ? "✓ " : "✗ ") : "• ") + name));
        card.addView(Ui.text(this, help, 14, Ui.MUTED));
        Ui.add(card, Ui.button(this, "Open", done ? Ui.BACKGROUND : Ui.ACCENT, action));
        Ui.add(page, card);
    }

    private void setupPage() {
        final ComponentName admin = new ComponentName(this, AdminReceiver.class);
        final DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        PowerManager power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        final Uri me = Uri.parse("package:" + getPackageName());

        title("Setup", "Do these once on your Redmi, from top to bottom.");
        step("Accessibility service", "Downloaded apps > FocusLock > On. Check it again after every update.",
                serviceOn(), true, new Runnable() {
                    public void run() { open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
                });
        step("Usage access", "Needed for screen time and unlock counts.", usageAccess(), true, new Runnable() {
            public void run() { open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
        });
        step("Autostart (MIUI)", "Switch FocusLock on, or MIUI may stop the blocker.", false, false,
                new Runnable() {
                    public void run() {
                        open(new Intent().setComponent(new ComponentName("com.miui.securitycenter",
                                "com.miui.permcenter.autostart.AutoStartManagementActivity")));
                    }
                });
        step("Pop-up windows (MIUI)", "Allow \"Display pop-up windows while running in the background\".",
                false, false, new Runnable() {
                    public void run() {
                        open(new Intent("miui.intent.action.APP_PERM_EDITOR")
                                .putExtra("extra_pkgname", getPackageName()));
                    }
                });
        step("No battery restrictions", "Also set Battery saver to \"No restrictions\" in app info.",
                power.isIgnoringBatteryOptimizations(getPackageName()), true, new Runnable() {
                    public void run() {
                        open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, me));
                    }
                });
        step("Uninstall protection", "Required for strict mode.", dpm.isAdminActive(admin), true, new Runnable() {
            public void run() {
                open(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin));
            }
        });
        if (dpm.isAdminActive(admin) && !Engine.sync(this).active && !Rules.anyStrict(this)) {
            Ui.add(page, Ui.button(this, "Turn uninstall protection off", Ui.CARD, new Runnable() {
                public void run() {
                    dpm.removeActiveAdmin(admin);
                    handler.postDelayed(new Runnable() {
                        public void run() { render(); }
                    }, 700);
                }
            }));
        }
        final String crash = Store.prefs(this).getString("crash", null);
        if (crash != null) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.heading(this, "The app crashed earlier"));
            card.addView(Ui.text(this, "Copy the report and send it to whoever fixes the app.", 14, Ui.MUTED));
            Ui.add(card, Ui.button(this, "Copy report", Ui.ACCENT, new Runnable() {
                public void run() {
                    ClipboardManager board = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    board.setPrimaryClip(ClipData.newPlainText("crash", crash));
                    Store.prefs(MainActivity.this).edit().remove("crash").apply();
                    toast("Copied");
                }
            }));
            Ui.add(page, card);
        }
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (RuntimeException e) {
            // Some MIUI screens differ by version; fall back to the app's info page.
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
