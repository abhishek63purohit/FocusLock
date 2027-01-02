package com.study.focuslock;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** The window and bottom navigation. Each tab is built by its own Page class. */
public class MainActivity extends Activity {
    static final int FOCUS = 0, APPS = 1, LIMITS = 2, STATS = 3, GROUPS = 4, SETUP = 5;
    private static final String[] NAMES = {"Focus", "Apps", "Limits", "Stats", "Groups", "Setup"};
    private static final int[] ICONS = {IconView.CLOCK, IconView.GRID, IconView.GAUGE, IconView.BARS,
            IconView.PEOPLE, IconView.SLIDERS};

    /** True while this screen is in front, so the floating timer can stay out of the way. */
    static boolean visible;

    final Handler handler = new Handler(Looper.getMainLooper());
    int tab = FOCUS;
    private int shownTab = -1;
    private final IconView[] icons = new IconView[NAMES.length];
    private final TextView[] labels = new TextView[NAMES.length];
    private final Page[] pages = new Page[NAMES.length];
    private LinearLayout root, page;
    private ScrollView scroll;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            pages[tab].tick(Engine.sync(MainActivity.this));
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(Ui.BACKGROUND);
        getWindow().setNavigationBarColor(Ui.BACKGROUND);
        pages[FOCUS] = new FocusPage(this);
        pages[APPS] = new AppsPage(this);
        pages[LIMITS] = new LimitsPage(this);
        pages[STATS] = new StatsPage(this);
        pages[GROUPS] = new GroupsPage(this);
        pages[SETUP] = new SetupPage(this);

        root = Ui.column(this);
        scroll = new ScrollView(this);
        page = Ui.column(this);
        page.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 28));
        scroll.addView(page);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout.LayoutParams floating = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        floating.setMargins(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 10));
        root.addView(navigation(), floating);
        Ui.clearOfBars(root);
        setContentView(root);
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        if (!serviceOn()) tab = SETUP;
    }

    private LinearLayout navigation() {
        LinearLayout bar = new LinearLayout(this);
        bar.setBackground(Ui.round(this, Ui.CARD, 18));
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 8));
        for (int i = 0; i < NAMES.length; i++) {
            final int which = i;
            LinearLayout item = Ui.column(this);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            icons[i] = new IconView(this, ICONS[i], Ui.MUTED);
            item.addView(icons[i], Ui.fixed(this, 46, 30));
            labels[i] = Ui.centered(Ui.bold(this, NAMES[i], 11, Ui.MUTED));
            item.addView(labels[i]);
            item.setOnClickListener(v -> goTo(which));
            bar.addView(item, Ui.grow());
        }
        return bar;
    }

    void goTo(int which) {
        if (which != tab) pages[tab].leave();
        tab = which;
        render();
    }

    void render() {
        Session s = Engine.sync(this);
        boolean arriving = tab != shownTab;
        int y = scroll.getScrollY();
        Page current = pages[tab];
        if (arriving) current.arrive();
        int color = current.color(s);
        boolean black = tab == GROUPS;   // Groups has its own plain black look
        if (black) root.setBackgroundColor(GroupsPage.BLACK);
        else root.setBackground(Ui.backdrop(color));
        getWindow().setStatusBarColor(black ? GroupsPage.BLACK : Ui.BACKGROUND);
        getWindow().setNavigationBarColor(black ? GroupsPage.BLACK : Ui.BACKGROUND);
        for (int i = 0; i < NAMES.length; i++) {
            boolean on = i == tab;
            icons[i].color(on ? Ui.on(color) : Ui.MUTED);
            icons[i].setBackground(Ui.round(this, on ? color : 0x00000000, 10));
            labels[i].setTextColor(on ? Ui.TEXT : Ui.MUTED);
        }
        page.removeAllViews();
        current.build(page);
        if (arriving) Ui.enter(page);
        scroll.scrollTo(0, arriving ? 0 : y);
        shownTab = tab;
        showInRecents();
    }

    /** Always listed in Recents, so it can be padlocked there. Also undoes hiding by older versions. */
    private void showInRecents() {
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        for (ActivityManager.AppTask task : am.getAppTasks()) task.setExcludeFromRecents(false);
    }

    private static long leftAt;   // static: changing the theme must not count as reopening

    @Override
    protected void onStart() {
        super.onStart();
        SyncJob.schedule(this);   // send any focus time still waiting
        // on opening the app, not on every quick trip to Settings and back
        if (serviceOn() && (leftAt == 0 || Engine.now() - leftAt > 60_000)) Quotes.show(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        leftAt = Engine.now();
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
        shownTab = -1;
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
        tab = FOCUS;
    }

    // ---------------- shared by the pages ----------------

    boolean serviceOn() {
        String on = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        ComponentName me = new ComponentName(this, BlockerService.class);
        return on != null && (on.contains(me.flattenToString()) || on.contains(me.flattenToShortString()));
    }

    @SuppressWarnings("deprecation")
    boolean usageAccess() {
        AppOpsManager ops = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName())
                == AppOpsManager.MODE_ALLOWED;
    }

    boolean adminOn() {
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        return dpm.isAdminActive(new ComponentName(this, AdminReceiver.class));
    }

    /** Blocking needs the service; strict locks also need uninstall protection. */
    boolean ready(boolean strict) {
        if (!serviceOn()) toast("Turn on the FocusLock accessibility service first");
        else if (strict && !adminOn()) toast("Turn on Device admin in Setup first.");
        else return true;
        goTo(SETUP);
        return false;
    }

    void confirm(String title, String message, String action, Runnable go) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setPositiveButton(action, (d, w) -> go.run())
                .setNegativeButton("Cancel", null)
                .show();
    }

    void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (RuntimeException e) {
            // Some MIUI screens differ by version; fall back to the app's info page.
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        }
    }

    /**
     * Google Play's rule: say what Accessibility is used for, and get a clear yes,
     * before sending anyone to turn it on. Closing the sheet counts as no.
     */
    void openAccessibility() {
        final Intent settings = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        if (Store.flag(this, "accessibility_agreed", false)) {
            open(settings);
            return;
        }
        LinearLayout box = Ui.column(this);
        final android.app.Dialog sheet = Ui.sheet(this, box);
        box.addView(Ui.bold(this, "Before you turn on Accessibility", 20, Ui.TEXT));
        Ui.add(box, Ui.text(this, "FocusLock uses Android's Accessibility service to block the apps and "
                + "short videos you choose. Blocking does not work without it.", 14, Ui.TEXT), 12);
        Ui.add(box, Ui.heading(this, "What it can see"), 14);
        Ui.add(box, Ui.text(this, "• Which app and screen is open\n"
                + "• Words and buttons on the screen, to find short videos like Shorts and Reels\n"
                + "• YouTube channel names, in study mode\n"
                + "• The web address in Chrome, to find YouTube", 14, Ui.MUTED), 6);
        Ui.add(box, Ui.heading(this, "What it does"), 14);
        Ui.add(box, Ui.text(this, "• Closes or leaves a blocked app or video\n"
                + "• During a lock, strict mode or Uninstall protection, closes Settings and uninstall "
                + "screens, so the lock cannot be skipped", 14, Ui.MUTED), 6);
        Ui.add(box, Ui.heading(this, "Your privacy"), 14);
        Ui.add(box, Ui.text(this, "What Accessibility sees stays on this phone. It is not sent to us, "
                + "to advertisers or to anyone else.", 14, Ui.MUTED), 6);
        Ui.add(box, Ui.primary(this, "I agree", Ui.ACCENT, () -> {
            Store.setFlag(this, "accessibility_agreed", true);
            sheet.dismiss();
            open(settings);
        }), 18);
        Ui.add(box, Ui.ghost(this, "Not now", Ui.MUTED, sheet::dismiss), 10);
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
