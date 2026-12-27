package com.study.focuslock;

import android.app.Application;

public class FocusApp extends Application {
    static long startedAt;

    @Override
    public void onCreate() {
        super.onCreate();
        Ui.theme(this);
        Ui.fonts(this);
        startedAt = android.os.SystemClock.elapsedRealtime();
        Store.prefs(this).edit().remove("crash").apply();   // from older versions
    }
}
