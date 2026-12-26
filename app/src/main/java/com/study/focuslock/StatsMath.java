package com.study.focuslock;

/** Small calculations for the Stats screen. Pure Java. */
public final class StatsMath {
    /** Days in a row reaching the minimum. Index 0 is today; an unfinished today does not break the run. */
    public static int streak(long[] focusByDaysAgo, long minimum) {
        int count = 0;
        for (int i = 0; i < focusByDaysAgo.length; i++) {
            if (focusByDaysAgo[i] >= minimum) count++;
            else if (i > 0) break;
        }
        return count;
    }

    /** Average of the days that have any data, so empty days do not drag it down. */
    public static long average(long[] values) {
        long sum = 0;
        int n = 0;
        for (long v : values) {
            if (v > 0) {
                sum += v;
                n++;
            }
        }
        return n == 0 ? 0 : sum / n;
    }

    /** The hour with the most use, or -1 if there was none. */
    public static int busiest(long[] hours) {
        int best = -1;
        for (int i = 0; i < hours.length; i++) {
            if (hours[i] > 0 && (best < 0 || hours[i] > hours[best])) best = i;
        }
        return best;
    }

    public static String hourName(int hour) {
        int h = hour % 12 == 0 ? 12 : hour % 12;
        return h + (hour < 12 ? " am" : " pm");
    }

    public static String duration(long ms) {
        long m = ms / 60_000;
        if (m < 60) return m + "m";
        return m % 60 == 0 ? (m / 60) + "h" : (m / 60) + "h " + (m % 60) + "m";
    }
}
