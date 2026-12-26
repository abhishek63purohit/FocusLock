package com.study.focuslock;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.telecom.TelecomManager;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Knows which apps are which. */
final class Apps {
    /** Places where this app could be force-stopped, disabled or uninstalled. Never selectable. */
    static final Set<String> PROTECTED = new HashSet<>(Arrays.asList(
            "com.android.settings",
            "com.miui.securitycenter",
            "com.miui.securitycore",
            "com.miui.cleanmaster",
            "com.miui.powerkeeper",
            "com.miui.packageinstaller",
            "com.miui.global.packageinstaller",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.vending",
            "com.xiaomi.mipicks",
            "com.xiaomi.market"));

    /** Always usable: calls, alarms and system pop-ups. */
    static Set<String> essentials(Context c) {
        Set<String> set = new HashSet<>(Arrays.asList(
                c.getPackageName(),
                "android",
                "com.android.systemui",
                "com.android.phone",
                "com.android.server.telecom",
                "com.android.incallui",
                "com.android.contacts",
                "com.android.dialer",
                "com.google.android.dialer",
                "com.android.emergency",
                "com.android.deskclock",
                "com.google.android.deskclock",
                "com.android.documentsui",
                "com.google.android.documentsui",
                "com.android.permissioncontroller",
                "com.google.android.permissioncontroller",
                "com.lbe.security.miui"));
        TelecomManager tm = (TelecomManager) c.getSystemService(Context.TELECOM_SERVICE);
        if (tm != null && tm.getDefaultDialerPackage() != null) set.add(tm.getDefaultDialerPackage());
        InputMethodManager imm = (InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            for (InputMethodInfo keyboard : imm.getEnabledInputMethodList()) set.add(keyboard.getPackageName());
        }
        return set;
    }

    /** Screens that must be able to appear over the lock screen. */
    static final Set<String> URGENT = new HashSet<>(Arrays.asList(
            "com.android.deskclock", "com.google.android.deskclock", "com.android.incallui"));

    static Set<String> launchers(Context c) {
        Set<String> set = new HashSet<>();
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        for (ResolveInfo r : c.getPackageManager().queryIntentActivities(home, 0)) {
            if (!PROTECTED.contains(r.activityInfo.packageName)) set.add(r.activityInfo.packageName);
        }
        return set;
    }

    /** Apps the user may pick, sorted by name. */
    static List<String> selectable(Context c) {
        Intent launch = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Set<String> found = new HashSet<>();
        for (ResolveInfo r : c.getPackageManager().queryIntentActivities(launch, 0)) {
            found.add(r.activityInfo.packageName);
        }
        found.removeAll(PROTECTED);
        found.removeAll(launchers(c));
        found.remove(c.getPackageName());
        final Context ctx = c;
        List<String> list = new ArrayList<>(found);
        Collections.sort(list, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return label(ctx, a).compareToIgnoreCase(label(ctx, b));
            }
        });
        return list;
    }

    static String label(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    static final String SHORTS = "feed:shorts", REELS = "feed:reels", SPOTLIGHT = "feed:spotlight";

    /** Name of anything a limit can be put on. */
    static String targetName(Context c, String target) {
        if (SHORTS.equals(target)) return "YouTube Shorts";
        if (REELS.equals(target)) return "Instagram Reels";
        if (SPOTLIGHT.equals(target)) return "Snapchat Spotlight";
        return label(c, target);
    }

    static final int PRODUCTIVE = 1, NEUTRAL = 0, DISTRACTING = -1;

    /** The user's own choice wins; otherwise guess from the app's category. */
    static int kind(Context c, String pkg) {
        int chosen = Store.prefs(c).getInt("kind_" + pkg, 99);
        if (chosen != 99) return chosen;
        if (pkg.equals("com.google.android.youtube") || pkg.equals("com.instagram.android")
                || pkg.equals("com.snapchat.android") || pkg.equals("com.facebook.katana")) return DISTRACTING;
        if (Store.allowed(c).contains(pkg)) return PRODUCTIVE;
        try {
            int cat = c.getPackageManager().getApplicationInfo(pkg, 0).category;
            if (cat == ApplicationInfo.CATEGORY_GAME || cat == ApplicationInfo.CATEGORY_SOCIAL
                    || cat == ApplicationInfo.CATEGORY_VIDEO) return DISTRACTING;
            if (cat == ApplicationInfo.CATEGORY_PRODUCTIVITY) return PRODUCTIVE;
        } catch (PackageManager.NameNotFoundException ignored) {
            // uninstalled since it was used
        }
        return NEUTRAL;
    }
}
