package com.study.focuslock;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;

final class SetupPage extends Page {
    private static final long[] GUARD_TIMES = {60 * Session.MINUTE, 1440 * Session.MINUTE,
            7 * 1440 * Session.MINUTE, 30 * 1440 * Session.MINUTE};
    private int guardChoice;   // starts at one hour, the safe one to try

    SetupPage(MainActivity a) { super(a); }

    @Override
    int color(Session s) { return s.active ? Ui.stateColor(s) : Ui.ACCENT; }

    @Override
    void build(LinearLayout page) {
        final ComponentName admin = new ComponentName(a, AdminReceiver.class);
        final DevicePolicyManager dpm = (DevicePolicyManager) a.getSystemService(Context.DEVICE_POLICY_SERVICE);
        PowerManager power = (PowerManager) a.getSystemService(Context.POWER_SERVICE);
        final Uri me = Uri.parse("package:" + a.getPackageName());

        boolean service = a.serviceOn(), usage = a.usageAccess(), adminOn = a.adminOn();
        boolean battery = power.isIgnoringBatteryOptimizations(a.getPackageName());
        boolean autostart = Store.flag(a, "manual_autostart", false), popup = Store.flag(a, "manual_popup", false);
        int ready = 0;
        for (boolean done : new boolean[]{service, usage, autostart, popup, battery, adminOn}) if (done) ready++;

        header(page, "Setup", ready == 6 ? "Everything is ready." : ready + " of 6 done. Go from top to bottom.");
        Ui.add(page, SplitBar.progress(a, ready, 6, ready == 6 ? Ui.GOOD : Ui.ACCENT), 10);

        guardCard(page);

        step(page, "Accessibility service", "Downloaded apps › FocusLock › On. It sees which app is on screen "
                        + "so it can block it. Check it after every update.", service,
                () -> a.open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)), null);
        step(page, "Usage access", "For screen time and unlock counts.", usage,
                () -> a.open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)), null);
        step(page, "Autostart", "Switch FocusLock on, or MIUI may stop the blocker.", autostart,
                () -> a.open(new Intent().setComponent(new ComponentName("com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"))), "manual_autostart");
        step(page, "Pop-up windows", "Allow \"Display pop-up windows while running in the background\".", popup,
                () -> a.open(new Intent("miui.intent.action.APP_PERM_EDITOR")
                        .putExtra("extra_pkgname", a.getPackageName())), "manual_popup");
        step(page, "No battery restrictions", "Also set Battery saver to \"No restrictions\" in app info.", battery,
                () -> a.open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, me)), null);
        step(page, "Device admin", "Needed for strict mode, strict limits and Uninstall protection.", adminOn,
                () -> a.open(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)), null);

        Ui.add(page, Ui.ghost(a, Ads.on(a) ? "Ads are on. Tap to turn off" : "Ads are off. Tap to turn on",
                Ui.MUTED, () -> {
                    Ads.set(a, !Ads.on(a));
                    a.render();
                }), 16);

        if (adminOn && !Engine.sync(a).active && !Rules.anyStrict(a) && Rules.guardLeft(a) == 0) {
            Ui.add(page, Ui.ghost(a, "Turn device admin off", Ui.MUTED, () -> {
                dpm.removeActiveAdmin(admin);
                a.handler.postDelayed(a::render, 700);
            }), 16);
        }
    }

    /** Its own switch: keeps FocusLock installed and running for a chosen time. */
    private void guardCard(LinearLayout page) {
        long left = Rules.guardLeft(a);
        LinearLayout card = Ui.card(a);
        LinearLayout top = Ui.line(a);
        top.addView(Ui.badge(a, IconView.LOCK, left > 0 ? Ui.GOOD : Ui.ACCENT), Ui.fixed(a, 40, 40));
        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 12), 0, 0, 0);
        words.addView(Ui.heading(a, "Uninstall protection"));
        words.addView(Ui.text(a, left > 0 ? "On for " + Ui.left(left) + " more. It cannot be switched off."
                : "Stops FocusLock being removed or switched off, even with no focus session.", 12, Ui.MUTED));
        top.addView(words, Ui.grow());
        card.addView(top);
        if (left == 0) {
            final String[] names = {"1 hour", "1 day", "7 days", "30 days"};
            Ui.add(card, Ui.segmented(a, names, guardChoice, Ui.ACCENT, i -> guardChoice = i), 12);
            Ui.add(card, Ui.button(a, "Turn on", Ui.ACCENT, () -> {
                if (!a.ready(true)) return;
                a.confirm("Turn on uninstall protection?", "For " + names[guardChoice]
                        + " you cannot switch this off. FocusLock's pages in Settings will close, so you cannot "
                        + "uninstall, stop, clear or update it. Finish the other setup steps first.", "Turn on",
                        () -> {
                            Rules.guard(a, GUARD_TIMES[guardChoice]);
                            a.render();
                        });
            }), 10);
        }
        Ui.add(page, card);
    }

    /** "manual" is set for MIUI switches the app cannot read; the user ticks those. */
    private void step(LinearLayout page, String name, String help, boolean done, Runnable open, String manual) {
        LinearLayout card = Ui.card(a);
        LinearLayout top = Ui.line(a);
        top.addView(Ui.badge(a, done ? IconView.CHECK : IconView.ALERT, done ? Ui.GOOD : Ui.WARN),
                Ui.fixed(a, 40, 40));
        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 12), 0, 0, 0);
        words.addView(Ui.heading(a, name));
        words.addView(Ui.text(a, help, 12, Ui.MUTED));
        top.addView(words, Ui.grow());
        card.addView(top);
        if (!done || manual != null) {
            LinearLayout buttons = new LinearLayout(a);
            View button = done ? Ui.ghost(a, "Open", Ui.MUTED, open) : Ui.button(a, "Open", Ui.ACCENT, open);
            buttons.addView(button, Ui.weight(a));
            if (manual != null) {
                buttons.addView(Ui.ghost(a, done ? "Undo tick" : "I've done this", done ? Ui.MUTED : Ui.GOOD, () -> {
                    Store.setFlag(a, manual, !done);
                    a.render();
                }), Ui.weight(a));
            }
            Ui.add(card, buttons);
        }
        Ui.add(page, card);
    }
}
