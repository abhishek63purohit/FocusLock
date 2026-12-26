package com.study.focuslock;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Everything saved on the phone. Nothing ever leaves it: the app has no internet permission. */
final class Store {
    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("focuslock", Context.MODE_PRIVATE);
    }

    static Session load(Context c) {
        SharedPreferences p = prefs(c);
        Session s = new Session();
        s.active = p.getBoolean("active", false);
        s.paused = p.getBoolean("paused", false);
        s.strict = p.getBoolean("strict", false);
        s.inBreak = p.getBoolean("inBreak", false);
        s.focusMs = p.getLong("focusMs", 0);
        s.breakMs = p.getLong("breakMs", 0);
        s.remainingMs = p.getLong("remainingMs", 0);
        s.anchorMs = p.getLong("anchorMs", 0);
        s.rounds = p.getInt("rounds", 1);
        s.round = p.getInt("round", 1);
        s.boot = p.getInt("boot", 0);
        s.emergency = p.getBoolean("emergency", false);
        s.emergencyLeftMs = p.getLong("emergencyLeftMs", 0);
        s.totalMs = p.getLong("totalMs", s.remainingMs);
        return s;
    }

    static void save(Context c, Session s) {
        prefs(c).edit()
                .putBoolean("active", s.active).putBoolean("paused", s.paused)
                .putBoolean("strict", s.strict).putBoolean("inBreak", s.inBreak)
                .putLong("focusMs", s.focusMs).putLong("breakMs", s.breakMs)
                .putLong("remainingMs", s.remainingMs).putLong("anchorMs", s.anchorMs)
                .putInt("rounds", s.rounds).putInt("round", s.round).putInt("boot", s.boot)
                .putBoolean("emergency", s.emergency).putLong("emergencyLeftMs", s.emergencyLeftMs)
                .putLong("totalMs", s.totalMs)
                .apply();
    }

    static Set<String> allowed(Context c) {
        return new HashSet<>(prefs(c).getStringSet("allowed", new HashSet<String>()));
    }

    static void setAllowed(Context c, Set<String> set) {
        prefs(c).edit().putStringSet("allowed", new HashSet<>(set)).apply();
    }

    static boolean flag(Context c, String key, boolean def) { return prefs(c).getBoolean(key, def); }

    static void setFlag(Context c, String key, boolean value) { prefs(c).edit().putBoolean(key, value).apply(); }

    private static String dayKey(String name, long wallTime) {
        return name + "_" + new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(wallTime));
    }

    static long stat(Context c, String name, long wallTime) { return prefs(c).getLong(dayKey(name, wallTime), 0); }

    static void putStat(Context c, String name, long wallTime, long value) {
        prefs(c).edit().putLong(dayKey(name, wallTime), value).apply();
    }

    static void addStat(Context c, String name, long amount) {
        long now = System.currentTimeMillis();
        prefs(c).edit().putLong(dayKey(name, now), stat(c, name, now) + amount).apply();
    }
}
