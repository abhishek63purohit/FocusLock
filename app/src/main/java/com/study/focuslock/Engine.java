package com.study.focuslock;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;

/** The single live timer, shared by the screen, the blocker service and the alarm. Main thread only. */
final class Engine {
    private static Session session;
    private static long savedAt, pendingFocus;

    static long now() { return SystemClock.elapsedRealtime(); }

    private static int bootCount(Context c) {
        return Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
    }

    /** Brings the timer up to date and returns it. */
    static Session sync(Context c) {
        if (session == null) session = Store.load(c);
        boolean wasActive = session.active;
        int oldBoot = session.boot;
        Session.Result r = session.advance(now(), bootCount(c));
        pendingFocus += r.focusedMs;
        if (r.finished) Store.prefs(c).edit().putLong("done",
                session.focusMs * session.rounds + Store.prefs(c).getLong("extra", 0)).apply();
        if (r.emergencyEnded) {
            persist(c);
            schedule(c);
            if (session.active) notify(c, "Emergency time over", "Your apps are locked again.");
        }
        if (r.phaseChanged || oldBoot != session.boot || (wasActive && now() - savedAt > 5000)) persist(c);
        if (r.phaseChanged) {
            if (r.finished) notify(c, "Session complete", "Well done. Your apps are unlocked.");
            else if (session.inBreak) notify(c, "Break time", "Relax for a few minutes.");
            else notify(c, "Focus time", "Round " + session.round + " of " + session.rounds);
            schedule(c);
            SyncJob.schedule(c);
        }
        return session;
    }

    private static void persist(Context c) {
        Store.save(c, session);
        if (pendingFocus > 0) Store.hold(c, pendingFocus);   // counted in Stats by Store.commitFocus
        pendingFocus = 0;
        savedAt = now();
    }

    private static void changed(Context c) {
        persist(c);
        schedule(c);
    }

    static boolean start(Context c, long focus, long brk, int rounds, boolean strict, int emergencyPercent) {
        Session s = sync(c);
        if (unsaved(c)) return false;   // the last session is waiting for "Done"
        if (!s.start(focus, brk, rounds, strict, emergencyPercent, now(), bootCount(c))) return false;
        Store.prefs(c).edit().remove("done").remove("extra").apply();
        changed(c);
        return true;
    }

    /** A finished session that the user has not saved with "Done" yet. */
    static boolean unsaved(Context c) { return Store.prefs(c).getLong("done", 0) > 0; }

    static void pauseOrResume(Context c) {
        Session s = sync(c);
        if (s.paused ? s.resume(now()) : s.pause()) changed(c);
    }

    static void toggleEmergency(Context c) {
        Session s = sync(c);
        if (s.emergency ? s.endEmergency() : s.startEmergency()) changed(c);
    }

    static void addMinutes(Context c, int minutes) {
        if (!sync(c).addTime(minutes * Session.MINUTE)) return;
        long extra = Store.prefs(c).getLong("extra", 0) + minutes * Session.MINUTE;
        Store.prefs(c).edit().putLong("extra", extra).apply();
        changed(c);
    }

    static void stop(Context c) {
        if (sync(c).stop()) {
            changed(c);
            Store.commitFocus(c);   // stopped early: saved at once
            SyncJob.schedule(c);
        }
    }

    /** Wakes the phone when the current phase ends, even with the screen off. */
    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, new Intent(c, AlarmReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (!session.active || (session.paused && !session.emergency)) return;
        long at = now() + (session.emergency ? session.emergencyLeftMs : session.remainingMs) + 500;
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi);
        }
    }

    private static void notify(Context c, String title, String text) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("timer", "Timer", NotificationManager.IMPORTANCE_HIGH));
        nm.notify(1, new Notification.Builder(c, "timer")
                .setSmallIcon(R.drawable.ic_lock)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                .setAutoCancel(true)
                .build());
    }

    static String clock(long ms) {
        long s = (ms + 999) / 1000;
        if (s >= 3600) return String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
        return String.format(java.util.Locale.US, "%02d:%02d", s / 60, s % 60);
    }
}
