package com.study.focuslock;

import android.app.admin.DevicePolicyManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;

final class SetupPage extends Page {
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

        step(page, "Accessibility service", "Downloaded apps › FocusLock › On. This does the blocking. "
                        + "Check it after every update.", service,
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
        step(page, "Uninstall protection", "Required for strict mode and strict limits.", adminOn,
                () -> a.open(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)), null);

        if (adminOn && !Engine.sync(a).active && !Rules.anyStrict(a)) {
            Ui.add(page, Ui.ghost(a, "Turn uninstall protection off", Ui.MUTED, () -> {
                dpm.removeActiveAdmin(admin);
                a.handler.postDelayed(a::render, 700);
            }), 16);
        }
        final String crash = Store.prefs(a).getString("crash", null);
        if (crash != null) {
            LinearLayout card = Ui.card(a);
            card.addView(Ui.heading(a, "The app crashed earlier"));
            card.addView(Ui.text(a, "Copy the report and send it to whoever fixes the app.", 14, Ui.MUTED));
            Ui.add(card, Ui.button(a, "Copy report", Ui.ACCENT, () -> {
                ClipboardManager board = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                board.setPrimaryClip(ClipData.newPlainText("crash", crash));
                Store.prefs(a).edit().remove("crash").apply();
                a.toast("Copied");
                a.render();
            }));
            Ui.add(page, card);
        }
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
