package com.study.focuslock;

import android.app.Application;

public class FocusApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Store.prefs(this).edit().remove("crash").apply();   // from older versions
    }
}
