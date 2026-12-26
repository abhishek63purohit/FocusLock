package com.study.focuslock;

import android.app.Application;
import android.util.Log;

/** Remembers the last crash so it can be copied from the Setup tab. */
public class FocusApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler next = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread thread, Throwable error) {
                Store.prefs(FocusApp.this).edit().putString("crash", Log.getStackTraceString(error)).commit();
                if (next != null) next.uncaughtException(thread, error);
            }
        });
    }
}
