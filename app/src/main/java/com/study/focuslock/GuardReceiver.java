package com.study.focuslock;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;

/**
 * The running blocker keeps pushing this alarm back, so it normally never fires. If the phone
 * stops the app, it fires and starts the app again, and Android can then reconnect the blocker.
 */
public class GuardReceiver extends BroadcastReceiver {
    private static PendingIntent alarm(Context c) {
        return PendingIntent.getBroadcast(c, 4, new Intent(c, GuardReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void arm(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        long at = Engine.now() + 20_000;
        // Not a "wakeup" alarm: a sleeping phone is left asleep.
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            am.setExact(AlarmManager.ELAPSED_REALTIME, at, alarm(c));
        } else {
            am.set(AlarmManager.ELAPSED_REALTIME, at, alarm(c));
        }
    }

    static void cancel(Context c) {
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(alarm(c));
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        String on = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (on == null || !on.contains(c.getPackageName() + "/")) return;   // switched off by the user
        // Try again later in case the blocker does not come back this time.
        if (Engine.sync(c).active || !Rules.all(c).isEmpty() || Rules.guardLeft(c) > 0) arm(c);
    }
}
