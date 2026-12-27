package com.study.focuslock;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Toast;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Watches which app is in front and enforces the focus session and the app limits. */
public class BlockerService extends AccessibilityService {
    static boolean running;          // true while Android has this service connected
    private boolean guarding;        // showing the notification that helps keep us alive
    private long guardTried, armedAt;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LockOverlay panel;
    private Bubble bubble;
    private FeedBlocker feeds;
    private StudyTube study;
    private Set<String> essentials, launchers;
    private long graceUntil, lastHome, lastFeedCheck, lastTick, lastBackOut, lastFloating;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long now = Engine.now();
            long passed = lastTick == 0 ? 0 : Math.min(now - lastTick, 1500);
            lastTick = now;
            enforce(passed);
            panel.refresh();
            keepAlive();
            boolean awake = ((PowerManager) getSystemService(Context.POWER_SERVICE)).isInteractive();
            handler.postDelayed(this, awake ? 1000 : 5000);
        }
    };

    /** A second look shortly after a screen change: MIUI is still animating at the first one. */
    private final Runnable recheck = new Runnable() {
        @Override
        public void run() { enforce(0); }
    };

    @Override
    protected void onServiceConnected() {
        panel = new LockOverlay(this);
        bubble = new Bubble(this);
        feeds = new FeedBlocker(this);
        study = new StudyTube(this);
        running = true;
        Rules.reload();
        essentials = Apps.essentials(this);
        Store.prefs(this).edit().remove("screen").remove("last_channel").apply();   // from older versions
        launchers = Apps.launchers(this);
        handler.removeCallbacks(tick);
        handler.post(tick);
        Engine.sync(this);
        Engine.schedule(this);   // alarms are lost on reboot
    }

    /**
     * While there is something to guard, run in the foreground with a quiet notification:
     * the phone is less likely to stop an app that does. Android may refuse from the background,
     * so this is tried again later.
     */
    private void keepAlive() {
        boolean wanted = Engine.sync(this).active || !Rules.all(this).isEmpty() || Rules.guardLeft(this) > 0;
        if (wanted && Engine.now() - armedAt > 5000) {
            armedAt = Engine.now();
            GuardReceiver.arm(this);
        } else if (!wanted && armedAt != 0) {
            armedAt = 0;
            GuardReceiver.cancel(this);
        }
        if (wanted == guarding) return;
        if (!wanted) {
            stopForeground(true);
            guarding = false;
            return;
        }
        if (Engine.now() - guardTried < 10_000) return;
        guardTried = Engine.now();
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("guard", "Blocking is on",
                NotificationManager.IMPORTANCE_LOW));
        Notification note = new Notification.Builder(this, "guard")
                .setSmallIcon(R.drawable.ic_lock)
                .setContentTitle("FocusLock is on")
                .setContentText("Guarding your limits")
                .setContentIntent(PendingIntent.getActivity(this, 3, new Intent(this, MainActivity.class),
                        PendingIntent.FLAG_IMMUTABLE))
                .setOngoing(true)
                .build();
        try {
            startForeground(2, note);
            guarding = true;
        } catch (RuntimeException refused) {
            // blocking still works without it
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (panel == null) return;
        CharSequence pkg = event.getPackageName();
        if (pkg != null && getPackageName().contentEquals(pkg)) return;   // our own button and panel
        int type = event.getEventType();
        if (panel.isShowing() && pkg != null && Apps.URGENT.contains(pkg.toString())
                && type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            graceUntil = Engine.now() + 2000;
            panel.hide();
            return;
        }
        if (type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            enforce(0);
            handler.removeCallbacks(recheck);
            handler.postDelayed(recheck, 400);
            handler.postDelayed(recheck, 1000);
        } else if (pkg != null && watchesContent(pkg.toString()) && Engine.now() - lastFeedCheck > 500) {
            lastFeedCheck = Engine.now();
            enforce(0);
        }
    }

    private static boolean watchesContent(String pkg) {
        return pkg.equals(FeedBlocker.YOUTUBE) || pkg.equals(FeedBlocker.INSTAGRAM)
                || pkg.equals(FeedBlocker.SNAPCHAT) || pkg.equals("com.android.chrome")
                || Apps.PROTECTED.contains(pkg);
    }

    private void enforce(long passed) {
        Session s = Engine.sync(this);
        KeyguardManager kg = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        PowerManager power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        boolean screenOff = !power.isInteractive() || kg.isKeyguardLocked();
        boolean studying = StudyTube.on(this, s);
        if (!studying) study.reset();
        // Never cover the unlock screen or a ringing phone.
        if (screenOff || audio.getMode() == AudioManager.MODE_RINGTONE) {
            if (screenOff && s.emergency) Engine.toggleEmergency(this);   // keep the unused emergency time
            panel.hide();
            bubble.hide();
            return;
        }

        if (s.active && !panel.isShowing() && !MainActivity.visible) bubble.show(s);
        else bubble.hide();

        if (Engine.now() >= graceUntil) holdFloating(s, audio, passed);

        if (panel.isShowing()) {
            if (panel.isStale(s)) {
                boolean finished = !s.active && panel.isSessionPanel() && Store.prefs(this).getLong("done", 0) > 0;
                panel.hide();
                if (finished) open(new Intent(this, MainActivity.class));
            }
            return;
        }
        if (Engine.now() < graceUntil) return;

        if (!s.active && Rules.all(this).isEmpty() && Rules.guardLeft(this) == 0) return;

        Map<String, AccessibilityNodeInfo> front = frontApps();

        // 1. Screens that could switch this app off or remove it.
        boolean strictRule = Rules.anyStrict(this);
        boolean guarded = Rules.guardLeft(this) > 0;
        for (Map.Entry<String, AccessibilityNodeInfo> app : front.entrySet()) {
            if (!Apps.PROTECTED.contains(app.getKey())) continue;
            if (s.protects() || ((strictRule || guarded) && mentions(app.getValue(), "FocusLock"))
                    || (strictRule && removesStrictApp(app.getValue()))) {
                goHome();
                if (s.locksApps()) panel.showSession(true);
                else toast(guarded ? "Uninstall protection is on" : "Locked by strict mode");
                return;
            }
        }
        // 2. Uninstall pop-ups on the home screen and in the Play Store.
        for (Map.Entry<String, AccessibilityNodeInfo> app : front.entrySet()) {
            if ((launchers.contains(app.getKey()) || "com.android.vending".equals(app.getKey()))
                    && removesStrictApp(app.getValue())) {
                goHome();
                toast("Locked by strict mode");
                return;
            }
        }
        if (guarded) {
            for (Map.Entry<String, AccessibilityNodeInfo> app : front.entrySet()) {
                if (launchers.contains(app.getKey()) && mentions(app.getValue(), "Uninstall")
                        && mentions(app.getValue(), "FocusLock")) {
                    goHome();
                    toast("Uninstall protection is on");
                    return;
                }
            }
        }
        if (s.active) {
            for (Map.Entry<String, AccessibilityNodeInfo> app : front.entrySet()) {
                if (launchers.contains(app.getKey()) && mentions(app.getValue(), "Uninstall")
                        && Engine.now() - lastBackOut > 1500) {
                    lastBackOut = Engine.now();
                    performGlobalAction(GLOBAL_ACTION_BACK);
                    toast("Apps cannot be removed during a session");
                }
            }
        }
        // 3. Focus session: only the selected apps. The home screen stays usable.
        if (s.locksApps()) {
            Set<String> allowed = StudyTube.usableApps(this, s);
            boolean bad = s.strict && splitScreen();
            for (String pkg : front.keySet()) {
                if (essentials.contains(pkg) || launchers.contains(pkg)) continue;
                if (Apps.PROTECTED.contains(pkg) || !allowed.contains(pkg)) bad = true;
            }
            if (bad) {
                Store.addStat(this, "blocked", 1);
                goHome();
                panel.showSession(true);
                return;
            }
        }
        // 4. Limits on whole apps.
        for (String pkg : front.keySet()) {
            if (essentials.contains(pkg) || launchers.contains(pkg)) continue;
            if (studying && pkg.equals(FeedBlocker.YOUTUBE)) {
                // Study videos neither use up a YouTube limit nor are locked by it.
                if (passed > 0) Store.addStat(this, "study", passed);
                continue;
            }
            Rule rule = Rules.get(this, pkg);
            if (rule == null) continue;
            if (rule.blocked(Rules.now(this))) {
                Store.addStat(this, "blocked", 1);
                goHome();
                panel.showRule(pkg);
                return;
            }
            if (passed > 0) Rules.use(this, rule, passed);
        }
        // YouTube in the browser would get around both the limit and the channel filter.
        AccessibilityNodeInfo chrome = front.get(FeedBlocker.CHROME);
        if (chrome != null && feeds.onYouTube(chrome)) {
            Rule limit = Rules.get(this, FeedBlocker.YOUTUBE);
            if (s.locksApps() || (limit != null && limit.blocked(Rules.now(this)))) {
                feeds.leave("YouTube is locked in the browser too");
                return;
            }
            if (limit != null && passed > 0) Rules.use(this, limit, passed);
        }
        // 5. Study mode: in YouTube only the chosen channels, and never Shorts.
        AccessibilityNodeInfo tube = front.get(FeedBlocker.YOUTUBE);
        if (tube != null && studying) {
            if (feeds.detect(FeedBlocker.YOUTUBE, tube) != null) feeds.leave();
            else study.check(tube);
            return;
        }
        // 6. Short-video feeds.
        for (Map.Entry<String, AccessibilityNodeInfo> app : front.entrySet()) {
            String feed = feeds.detect(app.getKey(), app.getValue());
            if (feed == null) continue;
            boolean bySession = s.blocksFeeds() && Store.flag(this, toggle(feed), true);
            Rule rule = Rules.get(this, feed);
            boolean byRule = rule != null && rule.blocked(Rules.now(this));
            if (bySession || byRule) {
                if (!bySession && rule.passesLeft() > 0) {
                    // Go Home first: a Back press could land on the panel instead of the video.
                    Store.addStat(this, "reels", 1);
                    goHome();
                    panel.showRule(feed);
                    return;
                }
                feeds.leave();
            } else if (rule != null && passed > 0) {
                Rules.use(this, rule, passed);
            }
        }
    }

    /**
     * A video shrunk into a floating window stays on screen after Home, so it is paused
     * if it should be locked, and counted against its limit if not.
     */
    private void holdFloating(Session s, AudioManager audio, long passed) {
        if (!s.locksApps() && Rules.all(this).isEmpty()) return;
        for (AccessibilityWindowInfo w : getWindows()) {
            if (!w.isInPictureInPictureMode()) continue;
            AccessibilityNodeInfo root = w.getRoot();
            if (root == null || root.getPackageName() == null) continue;
            String pkg = root.getPackageName().toString();
            boolean studyVideo = pkg.equals(FeedBlocker.YOUTUBE) && StudyTube.on(this, s);
            Rule rule = Rules.get(this, pkg);
            boolean locked = studyVideo ? !study.approved()
                    : (s.locksApps() && !essentials.contains(pkg) && !StudyTube.usableApps(this, s).contains(pkg))
                    || (rule != null && rule.blocked(Rules.now(this)));
            if (!audio.isMusicActive()) continue;
            if (locked) {
                study.pause();
                if (Engine.now() - lastFloating > 5000) {
                    lastFloating = Engine.now();
                    toast("Locked. Close the floating video window.");
                }
            } else if (!studyVideo && rule != null && passed > 0) {
                Rules.use(this, rule, passed);
            }
        }
    }

    /** An uninstall button, or the app info page, of an app under strict mode. */
    private boolean removesStrictApp(AccessibilityNodeInfo root) {
        // "Force stop" marks the app info page, where an app can also be disabled.
        if (!mentions(root, "Uninstall") && !mentions(root, "Force stop")) return false;
        long now = Rules.now(this);
        for (Rule r : Rules.all(this)) {
            if (r.strictNow(now) && !r.target.startsWith("feed:")
                    && mentions(root, Apps.targetName(this, r.target))) return true;
        }
        return false;
    }

    static String toggle(String feed) {
        if (Apps.SHORTS.equals(feed)) return "block_youtube";
        return Apps.REELS.equals(feed) ? "block_instagram" : "block_snapchat";
    }

    /** Every app on screen, including split-screen and floating windows. */
    private Map<String, AccessibilityNodeInfo> frontApps() {
        Map<String, AccessibilityNodeInfo> apps = new LinkedHashMap<>();
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || w.isInPictureInPictureMode()) continue;
            AccessibilityNodeInfo root = w.getRoot();
            if (root != null && root.getPackageName() != null) apps.put(root.getPackageName().toString(), root);
        }
        // The window in use can be missing above while it is still opening, so ask for it too.
        AccessibilityNodeInfo active = getRootInActiveWindow();
        if (active != null && active.getPackageName() != null) {
            AccessibilityWindowInfo w = active.getWindow();
            boolean appWindow = w != null && w.getType() == AccessibilityWindowInfo.TYPE_APPLICATION
                    && !w.isInPictureInPictureMode();
            if (appWindow || apps.isEmpty()) apps.put(active.getPackageName().toString(), active);
        }
        return apps;
    }

    private static boolean mentions(AccessibilityNodeInfo root, String text) {
        List<AccessibilityNodeInfo> found = root.findAccessibilityNodeInfosByText(text);
        for (AccessibilityNodeInfo n : found) {
            if (n.isVisibleToUser()) return true;
        }
        return false;
    }

    private boolean splitScreen() {
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER) return true;
        }
        return false;
    }

    private void goHome() {
        if (Engine.now() - lastHome < 800) return;
        lastHome = Engine.now();
        performGlobalAction(GLOBAL_ACTION_HOME);
    }

    private void toast(String text) { Toast.makeText(this, text, Toast.LENGTH_SHORT).show(); }

    /** The panel's "Home screen" button. */
    void showHome() {
        panel.hide();
        graceUntil = Engine.now() + 800;
        performGlobalAction(GLOBAL_ACTION_HOME);
    }

    void openPanel() {
        bubble.hide();
        panel.showSession(false);
    }

    /** Called by the panel when an app is tapped. */
    void open(Intent intent) {
        graceUntil = Engine.now() + 1500;
        panel.hide();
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
        handler.removeCallbacks(recheck);
        running = false;
        stopForeground(true);
        guarding = false;
        if (panel != null) panel.hide();
        if (bubble != null) bubble.hide();
        return super.onUnbind(intent);
    }
}
