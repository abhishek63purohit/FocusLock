package com.study.focuslock;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.admin.DevicePolicyManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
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
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
    private static final int TIMER = 0, APPS = 1, INSIGHTS = 2, SETUP = 3;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout page;
    private int tab = TIMER;
    private TextView countdown;
    private String shownState = "";

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            Session s = Engine.sync(MainActivity.this);
            if (tab == TIMER) {
                if (!state(s).equals(shownState)) render();
                else if (countdown != null) countdown.setText(Engine.clock(s.remainingMs));
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BACKGROUND);
        ScrollView scroll = new ScrollView(this);
        page = Ui.column(this);
        page.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 24));
        scroll.addView(page);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(Ui.row(this, tabButton("Timer", TIMER), tabButton("Apps", APPS),
                tabButton("Insights", INSIGHTS), tabButton("Setup", SETUP)));
        setContentView(root);
        if (!serviceOn()) tab = SETUP;
    }

    private android.widget.Button tabButton(String name, final int which) {
        return Ui.button(this, name, new Runnable() {
            public void run() { tab = which; render(); }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }

    private static String state(Session s) {
        return s.active + ":" + s.paused + ":" + s.inBreak + ":" + s.round;
    }

    private void render() {
        page.removeAllViews();
        countdown = null;
        if (tab == TIMER) timerPage();
        else if (tab == APPS) appsPage();
        else if (tab == INSIGHTS) insightsPage();
        else setupPage();
    }

    // ---------------- Timer ----------------

    private void timerPage() {
        final Session s = Engine.sync(this);
        shownState = state(s);
        if (s.active) {
            TextView label = Ui.text(this, (s.inBreak ? "Break" : s.paused ? "Paused" : "Focusing")
                    + (s.strict ? "  ·  strict mode" : "") + "  ·  round " + s.round + " of " + s.rounds,
                    16, s.inBreak ? Ui.GOOD : Ui.MUTED);
            label.setGravity(Gravity.CENTER);
            countdown = Ui.text(this, Engine.clock(s.remainingMs), 64, Ui.TEXT);
            countdown.setGravity(Gravity.CENTER);
            page.addView(label);
            page.addView(countdown);
            if (!s.inBreak) {
                page.addView(Ui.row(this, addButton(5), addButton(15), addButton(30)));
            }
            if (s.paused || s.canPause()) {
                page.addView(Ui.button(this, s.paused ? "Resume" : "Pause", new Runnable() {
                    public void run() { Engine.pauseOrResume(MainActivity.this); render(); }
                }));
            }
            if (!s.strict) {
                page.addView(Ui.button(this, "Stop session", new Runnable() {
                    public void run() { Engine.stop(MainActivity.this); render(); }
                }));
            } else {
                page.addView(Ui.text(this, "Strict mode: there is no stop button. Pausing freezes the "
                        + "countdown and your apps stay locked.", 14, Ui.MUTED));
            }
            return;
        }

        page.addView(Ui.heading(this, "Start a focus session"));
        page.addView(Ui.text(this, "Focus minutes", 14, Ui.MUTED));
        final EditText focus = Ui.number(this, String.valueOf(Store.prefs(this).getInt("ui_focus", 25)));
        page.addView(focus);
        page.addView(Ui.text(this, "Break minutes (Pomodoro)", 14, Ui.MUTED));
        final EditText brk = Ui.number(this, String.valueOf(Store.prefs(this).getInt("ui_break", 5)));
        page.addView(brk);
        page.addView(Ui.text(this, "Rounds (1 = plain timer)", 14, Ui.MUTED));
        final EditText rounds = Ui.number(this, String.valueOf(Store.prefs(this).getInt("ui_rounds", 1)));
        page.addView(rounds);
        final CheckBox strict = Ui.check(this, "Strict mode (cannot be cancelled)",
                Store.flag(this, "ui_strict", false), true, null);
        page.addView(strict);
        page.addView(Ui.button(this, "Start", new Runnable() {
            public void run() { confirmStart(value(focus), value(brk), value(rounds), strict.isChecked()); }
        }));
        page.addView(Ui.text(this, Store.allowed(this).size() + " apps selected to stay usable. "
                + "Phone and alarms always work.", 14, Ui.MUTED));
    }

    private android.widget.Button addButton(final int minutes) {
        return Ui.button(this, "+" + minutes + " min", new Runnable() {
            public void run() { Engine.addMinutes(MainActivity.this, minutes); render(); }
        });
    }

    private static int value(EditText e) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private void confirmStart(final int focus, final int brk, final int rounds, final boolean strict) {
        if (!serviceOn()) {
            toast("Turn on the FocusLock accessibility service first");
            tab = SETUP;
            render();
            return;
        }
        if (focus < 1 || brk < 0 || rounds < 1 || rounds > 24
                || (long) focus * rounds + (long) brk * (rounds - 1) > 720) {
            toast("Use at least 1 minute, up to 24 rounds and 12 hours in total");
            return;
        }
        final Runnable go = new Runnable() {
            public void run() {
                Store.prefs(MainActivity.this).edit().putInt("ui_focus", focus).putInt("ui_break", brk)
                        .putInt("ui_rounds", rounds).putBoolean("ui_strict", strict).apply();
                Engine.start(MainActivity.this, focus * Session.MINUTE, brk * Session.MINUTE, rounds, strict);
                render();
            }
        };
        if (!strict) {
            go.run();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Start strict mode?")
                .setMessage("You will not be able to stop this for " + focus + " minutes x " + rounds
                        + " round(s). Settings and uninstall are blocked until it ends.")
                .setPositiveButton("Start", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { go.run(); }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------------- Apps ----------------

    private void appsPage() {
        final boolean locked = Engine.sync(this).active;
        page.addView(Ui.heading(this, "Short video blocker"));
        page.addView(feedBox("Block YouTube Shorts", "block_youtube", locked));
        page.addView(feedBox("Block Instagram Reels", "block_instagram", locked));
        page.addView(feedBox("Block Snapchat Spotlight", "block_snapchat", locked));
        page.addView(feedBox("Block even when no timer is running", "feeds_always", locked));

        page.addView(Ui.heading(this, "Apps usable during a session"));
        if (locked) page.addView(Ui.text(this, "This list is frozen until the session ends.", 14, Ui.BAD));
        final Set<String> allowed = Store.allowed(this);
        for (final String pkg : Apps.selectable(this)) {
            page.addView(Ui.check(this, Apps.label(this, pkg), allowed.contains(pkg), !locked,
                    new CompoundButton.OnCheckedChangeListener() {
                        public void onCheckedChanged(CompoundButton b, boolean on) {
                            if (Engine.sync(MainActivity.this).active) return;
                            if (on) allowed.add(pkg);
                            else allowed.remove(pkg);
                            Store.setAllowed(MainActivity.this, allowed);
                        }
                    }));
        }
    }

    private CheckBox feedBox(String label, final String key, boolean locked) {
        return Ui.check(this, label, Store.flag(this, key, true), !locked,
                new CompoundButton.OnCheckedChangeListener() {
                    public void onCheckedChanged(CompoundButton b, boolean on) {
                        if (!Engine.sync(MainActivity.this).active) Store.setFlag(MainActivity.this, key, on);
                    }
                });
    }

    // ---------------- Insights ----------------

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
            page.addView(Ui.text(this, "Allow usage access to see screen time and unlocks.", 16, Ui.TEXT));
            page.addView(Ui.button(this, "Allow usage access", new Runnable() {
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

        page.addView(Ui.heading(this, "Today"));
        page.addView(Ui.text(this, "Screen time: " + duration(total(apps)), 22, Ui.TEXT));
        page.addView(Ui.text(this, "Unlocks: " + today.unlocks, 16, Ui.TEXT));
        page.addView(Ui.text(this, "Productive: " + duration(productive), 16, Ui.GOOD));
        page.addView(Ui.text(this, "Distracting: " + duration(distracting), 16, Ui.BAD));
        page.addView(Ui.text(this, "Focus timer: " + duration(Store.stat(this, "focus", now)), 16, Ui.ACCENT));
        page.addView(Ui.text(this, "Short videos blocked: " + Store.stat(this, "reels", now)
                + "  ·  Apps blocked: " + Store.stat(this, "blocked", now), 14, Ui.MUTED));

        page.addView(Ui.heading(this, "Last 7 days"));
        page.addView(new BarChart(this, screen, focus, labels));
        page.addView(Ui.text(this, "Grey: screen time. Blue: focus timer.", 12, Ui.MUTED));

        page.addView(Ui.heading(this, "Apps today (tap to change type)"));
        List<String> order = new ArrayList<>(apps.keySet());
        Collections.sort(order, new Comparator<String>() {
            public int compare(String a, String b) { return Long.compare(apps.get(b), apps.get(a)); }
        });
        for (final String pkg : order) {
            if (apps.get(pkg) < 60000) continue;
            final int kind = Apps.kind(this, pkg);
            String tag = kind == Apps.PRODUCTIVE ? "productive" : kind == Apps.DISTRACTING ? "distracting" : "neutral";
            page.addView(Ui.button(this, Apps.label(this, pkg) + "  ·  " + duration(apps.get(pkg)) + "  ·  " + tag,
                    new Runnable() {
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

    private void step(String title, String help, boolean done, boolean checkable, Runnable action) {
        page.addView(Ui.heading(this, (checkable ? (done ? "✓ " : "✗ ") : "• ") + title));
        page.addView(Ui.text(this, help, 14, Ui.MUTED));
        page.addView(Ui.button(this, "Open", action));
    }

    private void setupPage() {
        final ComponentName admin = new ComponentName(this, AdminReceiver.class);
        final DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        PowerManager power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        final Uri me = Uri.parse("package:" + getPackageName());

        page.addView(Ui.text(this, "Do these once on your Redmi, from top to bottom.", 16, Ui.TEXT));
        step("Accessibility service", "Downloaded apps > FocusLock > On. This does the blocking.",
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
        step("Uninstall protection", "Android will refuse to uninstall FocusLock while this is on.",
                dpm.isAdminActive(admin), true, new Runnable() {
                    public void run() {
                        open(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin));
                    }
                });
        if (dpm.isAdminActive(admin) && !Engine.sync(this).active) {
            page.addView(Ui.button(this, "Turn uninstall protection off", new Runnable() {
                public void run() {
                    dpm.removeActiveAdmin(admin);
                    handler.postDelayed(new Runnable() {
                        public void run() { render(); }
                    }, 700);
                }
            }));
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
