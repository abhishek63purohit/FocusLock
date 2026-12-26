package com.study.focuslock;

/**
 * The timer rules. Pure Java (no Android) so it can be tested on its own.
 * Time comes from the phone's monotonic uptime clock, so changing the date or time does nothing.
 */
public final class Session {
    public static final long MINUTE = 60_000L;
    public static final long MAX_TOTAL = 12 * 60 * MINUTE;   // safety cap: nobody gets locked out for days
    public static final int MAX_EMERGENCY_PERCENT = 30;

    public boolean active, paused, strict, inBreak, emergency;
    public long focusMs, breakMs, remainingMs, anchorMs;
    public long totalMs;            // length of the current phase, for the progress ring
    public long emergencyLeftMs;    // fixed when the session starts; adding time does not add more
    public int rounds, round, boot;

    /** What happened during one advance(). */
    public static final class Result {
        public long focusedMs, emergencyMs;
        public boolean phaseChanged, finished, emergencyEnded;
    }

    public boolean start(long focus, long brk, int count, boolean isStrict, int emergencyPercent,
                         long now, int bootCount) {
        if (active || focus <= 0 || brk < 0 || count < 1 || count > 24) return false;
        if (focus > MAX_TOTAL || brk > MAX_TOTAL) return false;
        if (focus * count + brk * (count - 1) > MAX_TOTAL) return false;
        if (emergencyPercent < 0 || emergencyPercent > MAX_EMERGENCY_PERCENT) return false;
        focusMs = focus;
        breakMs = brk;
        rounds = count;
        round = 1;
        strict = isStrict;
        active = true;
        paused = false;
        inBreak = false;
        emergency = false;
        emergencyLeftMs = focus * count * emergencyPercent / 100;
        remainingMs = totalMs = focus;
        anchorMs = now;
        boot = bootCount;
        return true;
    }

    public Result advance(long now, int bootCount) {
        Result r = new Result();
        if (!active) return r;
        if (bootCount != boot || now < anchorMs) {   // rebooted: time switched off does not count
            boot = bootCount;
            anchorMs = now;
            if (emergency) {
                emergency = false;
                r.emergencyEnded = true;
            }
            return r;
        }
        long spent = now - anchorMs;
        anchorMs = now;
        if (emergency) {                              // focus countdown is frozen during emergency use
            long used = Math.min(spent, emergencyLeftMs);
            emergencyLeftMs -= used;
            spent -= used;
            r.emergencyMs = used;
            if (emergencyLeftMs == 0) {
                emergency = false;
                r.emergencyEnded = true;
            }
        }
        if (paused) return r;
        while (spent > 0 && active) {
            long step = Math.min(spent, remainingMs);
            spent -= step;
            remainingMs -= step;
            if (!inBreak) r.focusedMs += step;
            if (remainingMs == 0) nextPhase(r);
        }
        return r;
    }

    private void nextPhase(Result r) {
        r.phaseChanged = true;
        if (inBreak) {
            inBreak = false;
            round++;
            remainingMs = totalMs = focusMs;
        } else if (round >= rounds) {
            active = false;
            paused = false;
            emergency = false;
            r.finished = true;
        } else if (breakMs > 0) {
            inBreak = true;
            remainingMs = totalMs = breakMs;
        } else {
            round++;
            remainingMs = totalMs = focusMs;
        }
    }

    public boolean canEmergency() {
        return active && !emergency && !inBreak && emergencyLeftMs > 0 && !(paused && !strict);
    }

    public boolean startEmergency() {
        if (!canEmergency()) return false;
        emergency = true;
        return true;
    }

    public boolean endEmergency() {
        if (!emergency) return false;
        emergency = false;
        return true;
    }

    /** Strict mode: a break cannot be paused, otherwise it would be a way out. */
    public boolean canPause() { return active && !paused && !emergency && !(strict && inBreak); }

    public boolean pause() {
        if (!canPause()) return false;
        paused = true;
        return true;
    }

    public boolean resume(long now) {
        if (!active || !paused || emergency) return false;
        paused = false;
        anchorMs = now;
        return true;
    }

    /** Adds focus time only. Breaks cannot be stretched. */
    public boolean addTime(long ms) {
        if (!active || inBreak || ms <= 0) return false;
        if (remainingMs + ms > MAX_TOTAL) return false;
        remainingMs += ms;
        totalMs += ms;
        return true;
    }

    public boolean stop() {
        if (!active || strict) return false;
        active = false;
        paused = false;
        emergency = false;
        return true;
    }

    /** Are only the selected apps usable right now? Pausing unlocks in normal mode only. */
    public boolean locksApps() { return active && !inBreak && !emergency && !(paused && !strict); }

    /** Are Settings, app info and uninstall screens blocked? */
    public boolean protects() { return active && strict; }

    public boolean blocksFeeds() { return active && !(paused && !strict); }
}
