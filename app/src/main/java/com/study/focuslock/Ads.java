package com.study.focuslock;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;
import com.google.ads.mediation.admob.AdMobAdapter;
import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.RequestConfiguration;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import java.util.Calendar;

/** One full-screen ad after a finished session, at most 3 a day, and only if the user said yes. */
final class Ads {
    // Google's TEST ad unit. Put your own here only when your AdMob account is ready.
    private static final String UNIT = "ca-app-pub-3940256099942544/1033173712";
    private static final int PER_DAY = 3, UNASKED = 0, YES = 1, NO = 2;
    private static InterstitialAd ad;
    private static long loadedAt, triedAt;
    private static boolean started;

    static boolean on(Context c) { return Store.prefs(c).getInt("ads", UNASKED) == YES; }

    static void set(Context c, boolean yes) {
        Store.prefs(c).edit().putInt("ads", yes ? YES : NO).apply();
        if (!yes) ad = null;
    }

    private static int today() {
        Calendar now = Calendar.getInstance();
        return now.get(Calendar.YEAR) * 1000 + now.get(Calendar.DAY_OF_YEAR);
    }

    private static int shownToday(Context c) {
        return Store.prefs(c).getInt("ad_day", 0) == today() ? Store.prefs(c).getInt("ad_count", 0) : 0;
    }

    /** Loads ahead of time, so the ad is ready when "Done" is tapped. */
    static void prepare(Activity a) {
        if (!on(a) || shownToday(a) >= PER_DAY) return;
        long now = SystemClock.elapsedRealtime();
        if (ad != null && now - loadedAt < 55 * 60_000) return;      // loaded ads expire after an hour
        if (triedAt != 0 && now - triedAt < 60_000) return;          // do not retry on every redraw
        triedAt = now;
        ad = null;
        Context app = a.getApplicationContext();
        if (!started) {
            MobileAds.setRequestConfiguration(new RequestConfiguration.Builder()
                    .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                    .build());
            MobileAds.initialize(app);
            started = true;
        }
        Bundle extras = new Bundle();
        extras.putString("npa", "1");   // non-personalised ads only
        AdRequest request = new AdRequest.Builder()
                .addNetworkExtrasBundle(AdMobAdapter.class, extras)
                .build();
        InterstitialAd.load(app, UNIT, request, new InterstitialAdLoadCallback() {
            @Override
            public void onAdLoaded(InterstitialAd loaded) {
                ad = loaded;
                loadedAt = SystemClock.elapsedRealtime();
            }

            @Override
            public void onAdFailedToLoad(LoadAdError error) { ad = null; }   // the app just carries on
        });
    }

    /** Call only after the user taps "Done" on a finished session. */
    static void afterSession(Activity a) {
        if (Engine.sync(a).active) return;   // never while anything is locked by a session
        if (Store.prefs(a).getInt("ads", UNASKED) == UNASKED) {
            ask(a);
            return;
        }
        if (!on(a) || shownToday(a) >= PER_DAY || ad == null
                || SystemClock.elapsedRealtime() - loadedAt >= 55 * 60_000) return;
        InterstitialAd next = ad;
        ad = null;
        next.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdShowedFullScreenContent() {
                Store.prefs(a).edit().putInt("ad_count", shownToday(a) + 1).putInt("ad_day", today()).apply();
            }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError error) { }
        });
        next.show(a);
    }

    private static void ask(Activity a) {
        new AlertDialog.Builder(a)
                .setTitle("Show ads in FocusLock?")
                .setMessage("At most 3 a day, only after you finish a session. Google receives some data "
                        + "about your phone to show them.\n\nPrivacy policy:\n"
                        + "get-focuslock.netlify.app/privacy.html\n\nYou can change this in Setup.")
                .setPositiveButton("Yes, show ads", (d, w) -> {
                    set(a, true);
                    prepare(a);
                })
                .setNegativeButton("No", (d, w) -> set(a, false))
                .show();
    }
}
