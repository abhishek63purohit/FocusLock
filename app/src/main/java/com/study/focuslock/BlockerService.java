package com.study.focuslock;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.HashSet;
import java.util.Set;

/** Watches which app is in front and enforces the rules. */
public class BlockerService extends AccessibilityService {
    static BlockerService running;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private LockOverlay overlay;
    private FeedBlocker feeds;
    private Set<String> essentials, launchers;
    private long graceUntil, lastHome, lastFeedCheck;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            enforce();
            overlay.refresh();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onServiceConnected() {
        running = this;
        overlay = new LockOverlay(this);
        feeds = new FeedBlocker(this);
        essentials = Apps.essentials(this);
        launchers = Apps.launchers(this);
        handler.removeCallbacks(tick);
        handler.post(tick);
        Engine.sync(this);
        Engine.schedule(this);   // alarms are lost on reboot
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (overlay == null) return;
        CharSequence pkg = event.getPackageName();
        if (overlay.isShowing() && pkg != null && Apps.URGENT.contains(pkg.toString())
                && event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            graceUntil = Engine.now() + 2000;
            overlay.hide();
            return;
        }
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) enforce();

        if (pkg == null || overlay.isShowing() || Engine.now() - lastFeedCheck < 250) return;
        if (Engine.sync(this).blocksFeeds() || Store.flag(this, "feeds_always", true)) {
            lastFeedCheck = Engine.now();
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null && pkg.equals(root.getPackageName())) feeds.check(pkg.toString(), root);
        }
    }

    private void enforce() {
        Session s = Engine.sync(this);
        KeyguardManager kg = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        boolean ringing = audio.getMode() == AudioManager.MODE_RINGTONE;
        // Never cover the unlock screen or a ringing phone.
        if ((!s.locksApps() && !s.protects()) || kg.isKeyguardLocked() || ringing) {
            overlay.hide();
            return;
        }
        if (overlay.isShowing()) {
            if (!s.locksApps()) overlay.hide();   // a break has started
            return;
        }
        if (Engine.now() < graceUntil) return;

        Set<String> allowed = Store.allowed(this);
        boolean blocked = false, realApp = false;
        for (String pkg : frontPackages()) {
            boolean bad = (s.protects() && Apps.PROTECTED.contains(pkg))
                    || (s.locksApps() && !essentials.contains(pkg)
                    && (launchers.contains(pkg) || Apps.PROTECTED.contains(pkg) || !allowed.contains(pkg)));
            if (bad) {
                blocked = true;
                if (!launchers.contains(pkg)) realApp = true;
            }
        }
        if (s.locksApps() && s.strict && splitScreen()) blocked = true;
        if (!blocked) return;

        if (realApp) Store.addStat(this, "blocked", 1);
        if (Engine.now() - lastHome > 800) {
            lastHome = Engine.now();
            performGlobalAction(GLOBAL_ACTION_HOME);
        }
        if (s.locksApps()) overlay.show();
    }

    /** Every app on screen, including split-screen and floating windows. */
    private Set<String> frontPackages() {
        Set<String> set = new HashSet<>();
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || w.isInPictureInPictureMode()) continue;
            AccessibilityNodeInfo root = w.getRoot();
            if (root != null && root.getPackageName() != null) set.add(root.getPackageName().toString());
        }
        if (set.isEmpty()) {
            AccessibilityNodeInfo active = getRootInActiveWindow();
            if (active != null && active.getPackageName() != null) set.add(active.getPackageName().toString());
        }
        return set;
    }

    private boolean splitScreen() {
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER) return true;
        }
        return false;
    }

    /** Called by the lock screen when an allowed app is tapped. */
    void open(Intent intent) {
        graceUntil = Engine.now() + 2000;
        overlay.hide();
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            graceUntil = 0;
        }
    }

    @Override
    public void onInterrupt() { }

    @Override
    public boolean onUnbind(Intent intent) {
        handler.removeCallbacks(tick);
        if (overlay != null) overlay.hide();
        running = null;
        return super.onUnbind(intent);
    }
}
