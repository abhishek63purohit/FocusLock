package com.study.focuslock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Turns Android's raw usage events into per-app time and unlock count. Pure Java. */
public final class UsageMath {
    // Same numbers as android.app.usage.UsageEvents.Event
    public static final int RESUMED = 1, PAUSED = 2, SCREEN_OFF = 16, UNLOCKED = 18, STOPPED = 23;

    public static final class Ev {
        final String pkg, cls;
        final int type;
        final long time;
        public Ev(String pkg, String cls, int type, long time) {
            this.pkg = pkg;
            this.cls = cls;
            this.type = type;
            this.time = time;
        }
    }

    public static final class Day {
        public final Map<String, Long> perApp = new HashMap<>();
        public int unlocks;
    }

    /** Events must be in time order. Anything still open is counted up to "end". */
    public static Day compute(List<Ev> events, long start, long end) {
        Day day = new Day();
        String pkg = null, cls = null;   // the one screen currently in front
        long since = 0;
        boolean seen = false;
        for (Ev e : events) {
            if (e.time < start || e.time > end) continue;
            if (e.type == UNLOCKED) {
                day.unlocks++;
            } else if (e.type == RESUMED) {
                seen = true;
                add(day, pkg, e.time - since);
                pkg = e.pkg;
                cls = e.cls;
                since = e.time;
            } else if (e.type == PAUSED || e.type == STOPPED) {
                if (!seen && e.type == PAUSED) add(day, e.pkg, e.time - start);   // open since midnight
                seen = true;
                if (pkg != null && pkg.equals(e.pkg) && same(cls, e.cls)) {
                    add(day, pkg, e.time - since);
                    pkg = null;
                }
            } else if (e.type == SCREEN_OFF) {
                add(day, pkg, e.time - since);
                pkg = null;
            }
        }
        add(day, pkg, end - since);
        return day;
    }

    private static boolean same(String a, String b) { return a == null ? b == null : a.equals(b); }

    private static void add(Day day, String pkg, long ms) {
        if (pkg == null || ms <= 0) return;
        Long old = day.perApp.get(pkg);
        day.perApp.put(pkg, (old == null ? 0 : old) + ms);
    }
}
