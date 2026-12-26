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
        public final long[] hours = new long[24];
        public int unlocks;
    }

    /** Events must be in time order. Anything still open is counted up to "end". */
    public static Day compute(List<Ev> events, long start, long end) {
        return compute(events, start, end, java.util.Collections.<String>emptySet());
    }

    /** "start" is midnight. Packages in "skip" (home screen, system UI) are not counted. */
    public static Day compute(List<Ev> events, long start, long end, java.util.Set<String> skip) {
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
                add(day, skip, pkg, since, e.time, start);
                pkg = e.pkg;
                cls = e.cls;
                since = e.time;
            } else if (e.type == PAUSED || e.type == STOPPED) {
                if (!seen && e.type == PAUSED) add(day, skip, e.pkg, start, e.time, start);   // open since midnight
                seen = true;
                if (pkg != null && pkg.equals(e.pkg) && same(cls, e.cls)) {
                    add(day, skip, pkg, since, e.time, start);
                    pkg = null;
                }
            } else if (e.type == SCREEN_OFF) {
                add(day, skip, pkg, since, e.time, start);
                pkg = null;
            }
        }
        add(day, skip, pkg, since, end, start);
        return day;
    }

    private static boolean same(String a, String b) { return a == null ? b == null : a.equals(b); }

    private static void add(Day day, java.util.Set<String> skip, String pkg, long from, long to, long midnight) {
        if (pkg == null || to <= from || skip.contains(pkg)) return;
        Long old = day.perApp.get(pkg);
        day.perApp.put(pkg, (old == null ? 0 : old) + to - from);
        while (from < to) {
            int hour = (int) Math.min(23, (from - midnight) / 3_600_000L);
            long next = hour == 23 ? to : Math.min(to, midnight + (hour + 1) * 3_600_000L);
            day.hours[hour] += next - from;
            from = next;
        }
    }
}
