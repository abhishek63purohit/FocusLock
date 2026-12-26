package com.study.focuslock;

import android.content.Context;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The saved app limits, kept in memory and written back as they change. Main thread only. */
final class Rules {
    private static Map<String, Rule> map;
    private static long savedAt;

    static long now(Context c) {
        android.content.SharedPreferences p = Store.prefs(c);
        int boot = Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
        long wall = System.currentTimeMillis(), uptime = Engine.now();
        long saved = p.getLong("t_time", 0);
        long now = TrustedClock.now(saved, p.getLong("t_uptime", 0), p.getInt("t_boot", 0), wall, uptime, boot,
                Settings.Global.getInt(c.getContentResolver(), Settings.Global.AUTO_TIME, 0) == 1);
        // Re-anchor now and then so a reboot loses little.
        if (saved == 0 || p.getInt("t_boot", 0) != boot || now - saved > 30_000) {
            p.edit().putLong("t_time", now).putLong("t_uptime", uptime).putInt("t_boot", boot).apply();
        }
        return now;
    }

    private static int day(long time) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(time);
        return cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH);
    }

    private static Map<String, Rule> map(Context c) {
        if (map == null) {
            map = new LinkedHashMap<>();
            for (String line : Store.prefs(c).getStringSet("rules", new HashSet<String>())) {
                Rule r = Rule.decode(line);
                if (r != null) map.put(r.target, r);
            }
        }
        return map;
    }

    static void save(Context c) {
        Set<String> lines = new HashSet<>();
        for (Rule r : map(c).values()) lines.add(r.encode());
        Store.prefs(c).edit().putStringSet("rules", lines).apply();
        savedAt = Engine.now();
    }

    /** The running rule for this app or feed, or null. */
    static Rule get(Context c, String target) {
        Rule r = map(c).get(target);
        if (r == null) return null;
        long now = now(c);
        if (!r.active(now)) return null;
        r.rollDay(day(now));
        return r;
    }

    static List<Rule> all(Context c) {
        List<Rule> list = new ArrayList<>();
        for (String target : new ArrayList<>(map(c).keySet())) {
            Rule r = get(c, target);
            if (r != null) list.add(r);
        }
        return list;
    }

    static boolean anyStrict(Context c) {
        for (Rule r : all(c)) if (r.strict) return true;
        return false;
    }

    /** Refuses to replace a strict rule that is still running. */
    static boolean put(Context c, Rule rule) {
        Rule old = get(c, rule.target);
        if (old != null && !old.editable(now(c))) return false;
        rule.rollDay(day(now(c)));
        map(c).put(rule.target, rule);
        save(c);
        return true;
    }

    static void remove(Context c, String target) {
        Rule old = get(c, target);
        if (old != null && !old.editable(now(c))) return;
        map(c).remove(target);
        save(c);
    }

    static void use(Context c, Rule r, long ms) {
        boolean wasBlocked = r.blocked(now(c));
        r.use(ms, now(c));
        if (r.blocked(now(c)) != wasBlocked || Engine.now() - savedAt > 5000) save(c);
    }

    static boolean usePass(Context c, String target) {
        Rule r = get(c, target);
        if (r == null || !r.usePass(now(c))) return false;
        save(c);
        return true;
    }
}
