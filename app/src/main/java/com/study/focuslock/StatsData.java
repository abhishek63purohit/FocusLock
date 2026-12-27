package com.study.focuslock;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The last seven days, loaded off the main thread. Index 6 is today. */
final class StatsData {
    static final int DAYS = 7;
    static final long STREAK_MINIMUM = 25 * Session.MINUTE;

    final long[] starts = new long[DAYS], screen = new long[DAYS], focus = new long[DAYS];
    final String[] shortNames = new String[DAYS], longNames = new String[DAYS];
    final UsageMath.Day[] days = new UsageMath.Day[DAYS];

    static long midnight(int daysAgo) {
        Calendar day = Calendar.getInstance();
        day.add(Calendar.DAY_OF_MONTH, -daysAgo);
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        return day.getTimeInMillis();
    }

    static int streak(Context c) {
        long[] focus = new long[90];
        for (int i = 0; i < focus.length; i++) focus[i] = Store.stat(c, "focus", midnight(i));
        return StatsMath.streak(focus, STREAK_MINIMUM);
    }

    /** Screen time since midnight, for the home screen. Lighter than load(). */
    static long today(Context c) {
        UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        Set<String> skip = Apps.launchers(c);
        skip.add("com.android.systemui");
        long start = midnight(0), now = System.currentTimeMillis();
        UsageEvents events = usm.queryEvents(start, now);
        List<UsageMath.Ev> list = new ArrayList<>();
        UsageEvents.Event e = new UsageEvents.Event();
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            list.add(new UsageMath.Ev(e.getPackageName(), e.getClassName(), e.getEventType(), e.getTimeStamp()));
        }
        long total = 0;
        for (long v : UsageMath.compute(list, start, now, skip).perApp.values()) total += v;
        return total;
    }

    static StatsData load(Context c) {
        StatsData data = new StatsData();
        UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        Set<String> skip = Apps.launchers(c);
        skip.add("com.android.systemui");
        long now = System.currentTimeMillis();
        for (int i = 0; i < DAYS; i++) {
            long start = midnight(DAYS - 1 - i);
            long end = i == DAYS - 1 ? now : midnight(DAYS - 2 - i);
            UsageEvents events = usm.queryEvents(start, end);
            List<UsageMath.Ev> list = new ArrayList<>();
            UsageEvents.Event e = new UsageEvents.Event();
            while (events.hasNextEvent()) {
                events.getNextEvent(e);
                list.add(new UsageMath.Ev(e.getPackageName(), e.getClassName(), e.getEventType(), e.getTimeStamp()));
            }
            UsageMath.Day day = UsageMath.compute(list, start, end, skip);
            long total = 0;
            for (long v : day.perApp.values()) total += v;
            data.starts[i] = start;
            data.days[i] = day;
            // Android forgets detailed history after a few days, so keep the daily totals ourselves.
            data.screen[i] = keep(c, "screen", start, total);
            day.unlocks = (int) keep(c, "unlocks", start, day.unlocks);
            data.focus[i] = Store.stat(c, "focus", start);
            data.shortNames[i] = new SimpleDateFormat("EEE", Locale.getDefault()).format(start);
            data.longNames[i] = i == DAYS - 1 ? "Today" : i == DAYS - 2 ? "Yesterday"
                    : new SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(start);
        }
        return data;
    }

    private static long keep(Context c, String name, long day, long value) {
        long stored = Store.stat(c, name, day);
        if (value <= stored) return stored;
        Store.putStat(c, name, day, value);
        return value;
    }
}
