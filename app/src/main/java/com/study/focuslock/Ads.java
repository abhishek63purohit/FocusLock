package com.study.focuslock;

import android.app.Activity;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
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
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import java.util.Calendar;

/**
 * Google ads: a full-screen ad after a finished session (at most 5 a day), and rewarded ads that the user
 * starts in the Shop. Offline, or with no ad ready, the app just carries on.
 */
final class Ads {
    // The real ad units (after_session and shop_unlock). Their ads must never be tapped by the owner.
    private static final String AFTER_SESSION = "ca-app-pub-1407239428585765/6262297496";
    private static final String REWARDED = "ca-app-pub-1407239428585765/4270704764";
    // Google's sample units, used on a phone where the test switch is on. Safe to tap.
    private static final String TEST_AFTER_SESSION = "ca-app-pub-3940256099942544/1033173712";
    private static final String TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917";
    private static final int PER_DAY = 5;
    private static final long TOO_OLD = 55 * 60_000;   // loaded ads expire after an hour

    private static InterstitialAd ad;
    private static RewardedAd reward;
    private static long loadedAt, triedAt, shownAt, rewardLoadedAt;
    private static boolean started, rewardLoading;
    private static Runnable rewardChanged;

    static boolean online(Context c) {
        ConnectivityManager net = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkCapabilities now = net.getNetworkCapabilities(net.getActiveNetwork());
        return now != null && now.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    /** The hidden switch on the "About me" screen: test ads only on this phone. */
    static boolean testing(Context c) { return Store.flag(c, "ad_test", false); }

    static void setTesting(Context c, boolean on) {
        Store.setFlag(c, "ad_test", on);
        ad = null;       // drop ads loaded for the other setting
        reward = null;
        triedAt = 0;
    }

    private static void start(Context app) {
        if (started) return;
        MobileAds.setRequestConfiguration(new RequestConfiguration.Builder()
                .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                .build());
        MobileAds.initialize(app);
        started = true;
    }

    private static AdRequest request() {
        Bundle extras = new Bundle();
        extras.putString("npa", "1");   // non-personalised ads only
        return new AdRequest.Builder()
                .addNetworkExtrasBundle(AdMobAdapter.class, extras)
                .build();
    }

    private static int today() {
        Calendar now = Calendar.getInstance();
        return now.get(Calendar.YEAR) * 1000 + now.get(Calendar.DAY_OF_YEAR);
    }

    private static int shownToday(Context c) {
        return Store.prefs(c).getInt("ad_day", 0) == today() ? Store.prefs(c).getInt("ad_count", 0) : 0;
    }

    // ---------------- after a session ----------------

    /** Loads ahead of time, so the ad is ready when "Done" is tapped. */
    static void prepare(Activity a) {
        if (!online(a) || shownToday(a) >= PER_DAY) return;
        long now = SystemClock.elapsedRealtime();
        if (ad != null && now - loadedAt < TOO_OLD) return;
        if (triedAt != 0 && now - triedAt < 60_000) return;   // do not retry on every redraw
        triedAt = now;
        ad = null;
        Context app = a.getApplicationContext();
        start(app);
        boolean test = testing(app);
        InterstitialAd.load(app, test ? TEST_AFTER_SESSION : AFTER_SESSION, request(),
                new InterstitialAdLoadCallback() {
            @Override
            public void onAdLoaded(InterstitialAd loaded) {
                if (test != testing(app)) return;   // the switch changed while it was loading
                ad = loaded;
                loadedAt = SystemClock.elapsedRealtime();
            }

            @Override
            public void onAdFailedToLoad(LoadAdError error) { ad = null; }
        });
    }

    /**
     * Call when the user taps "Done". "save" always runs: after the ad is closed or fails to show, or at
     * once if there is no ad to show.
     */
    static void afterSession(Activity a, Runnable save) {
        long now = SystemClock.elapsedRealtime();
        if (now - shownAt < 3000) return;   // a second tap while the ad is still opening
        if (Engine.sync(a).active            // never put an ad over a lock
                || !online(a) || shownToday(a) >= PER_DAY || ad == null || now - loadedAt >= TOO_OLD) {
            save.run();
            return;
        }
        shownAt = now;
        InterstitialAd next = ad;
        ad = null;
        next.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdShowedFullScreenContent() {
                Store.prefs(a).edit().putInt("ad_count", shownToday(a) + 1).putInt("ad_day", today()).apply();
            }

            @Override
            public void onAdDismissedFullScreenContent() { save.run(); }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError error) { save.run(); }
        });
        next.show(a);
    }

    // ---------------- rewarded, for the Shop ----------------

    static boolean rewardReady() {
        return reward != null && SystemClock.elapsedRealtime() - rewardLoadedAt < TOO_OLD;
    }

    static boolean rewardLoading() { return rewardLoading; }

    /** Gets a rewarded ad ready. "changed" runs when it arrives or fails, so the Shop can redraw. */
    static void loadRewarded(Activity a, Runnable changed) {
        rewardChanged = changed;
        if (rewardReady() || rewardLoading || !online(a)) return;
        reward = null;
        rewardLoading = true;
        Context app = a.getApplicationContext();
        start(app);
        boolean test = testing(app);
        RewardedAd.load(app, test ? TEST_REWARDED : REWARDED, request(), new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(RewardedAd loaded) {
                if (test == testing(app)) reward = loaded;
                rewardLoadedAt = SystemClock.elapsedRealtime();
                rewardLoading = false;
                rewardChanged.run();
            }

            @Override
            public void onAdFailedToLoad(LoadAdError error) {
                rewardLoading = false;
                rewardChanged.run();
            }
        });
    }

    /** Only from a button the user tapped. "earned" runs only when Google says the reward was earned. */
    static void showRewarded(Activity a, Runnable earned, Runnable closed) {
        if (!rewardReady()) return;
        RewardedAd next = reward;
        reward = null;
        next.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() { closed.run(); }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError error) { closed.run(); }
        });
        next.show(a, item -> earned.run());
    }
}
