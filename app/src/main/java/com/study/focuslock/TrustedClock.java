package com.study.focuslock;

/**
 * A date-and-time that changing the phone's clock cannot push forward. Pure Java.
 * Between reboots it counts uptime. After a reboot it believes the phone's clock only
 * when "automatic date and time" is on.
 */
public final class TrustedClock {
    public static long now(long savedTrusted, long savedUptime, int savedBoot,
                           long wall, long uptime, int boot, boolean autoTime) {
        if (savedTrusted == 0) return wall;
        if (boot == savedBoot && uptime >= savedUptime) return savedTrusted + (uptime - savedUptime);
        if (autoTime) return Math.max(savedTrusted, wall);
        return savedTrusted + uptime;
    }
}
