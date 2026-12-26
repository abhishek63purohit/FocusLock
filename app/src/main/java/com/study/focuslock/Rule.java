package com.study.focuslock;

/**
 * One daily limit, kept until removed, on an app or a short-video feed. Pure Java.
 * limitMs 0 means blocked completely. Usage and emergency passes start fresh each day.
 */
public final class Rule {
    public final String target;      // package name, or "feed:shorts" / "feed:reels" / "feed:spotlight"
    public long limitMs, endsAt, passMs, usedMs, passUntil;
    public int passes, passesUsed, day;
    public boolean strict;

    public Rule(String target) { this.target = target; }

    /** endsAt is when strict mode ends; the limit itself does not expire. */
    public boolean strictNow(long now) { return strict && now < endsAt; }

    /** Only moves forward, so changing the time zone back and forth cannot refill the allowance. */
    public void rollDay(int today) {
        if (today <= day) return;
        day = today;
        usedMs = 0;
        passesUsed = 0;
    }

    public boolean inPass(long now) { return now < passUntil; }

    public boolean blocked(long now) { return !inPass(now) && usedMs >= limitMs; }

    public void use(long ms, long now) {
        if (!inPass(now)) usedMs += ms;
    }

    public int passesLeft() { return Math.max(0, passes - passesUsed); }

    public boolean usePass(long now) {
        if (!blocked(now) || passesLeft() == 0 || passMs <= 0) return false;
        passesUsed++;
        passUntil = now + passMs;
        return true;
    }

    /** A strict rule cannot be changed or removed while strict mode is running. */
    public boolean editable(long now) { return !strictNow(now); }

    public String encode() {
        return target + "|" + limitMs + "|" + endsAt + "|" + passMs + "|" + usedMs + "|" + passUntil + "|"
                + passes + "|" + passesUsed + "|" + day + "|" + (strict ? 1 : 0);
    }

    public static Rule decode(String line) {
        String[] p = line.split("\\|");
        if (p.length != 10) return null;
        try {
            Rule r = new Rule(p[0]);
            r.limitMs = Long.parseLong(p[1]);
            r.endsAt = Long.parseLong(p[2]);
            r.passMs = Long.parseLong(p[3]);
            r.usedMs = Long.parseLong(p[4]);
            r.passUntil = Long.parseLong(p[5]);
            r.passes = Integer.parseInt(p[6]);
            r.passesUsed = Integer.parseInt(p[7]);
            r.day = Integer.parseInt(p[8]);
            r.strict = "1".equals(p[9]);
            return r;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
