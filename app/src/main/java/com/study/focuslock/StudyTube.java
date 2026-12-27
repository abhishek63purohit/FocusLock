package com.study.focuslock;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Strict sessions: only videos from the chosen YouTube channels may play.
 * The channel is read from the "@handle" line under the video, so YouTube must be
 * in English, and a YouTube update can break this. Main thread only.
 */
final class StudyTube {
    private static final Pattern HANDLE = Pattern.compile("@[\\p{L}\\p{M}\\p{N}._-]+");

    private final AccessibilityService service;
    private boolean approved, blocked;
    private long lastPause;
    private long unknownSince, lastAction, lastCheck;

    StudyTube(AccessibilityService service) { this.service = service; }

    static Set<String> channels(Context c) {
        return new HashSet<>(Store.prefs(c).getStringSet("channels", new HashSet<String>()));
    }

    static void setChannels(Context c, Set<String> set) {
        Store.prefs(c).edit().putStringSet("channels", new HashSet<>(set)).apply();
    }

    static boolean on(Context c, Session s) {
        return s.strict && s.locksApps() && !channels(c).isEmpty();
    }

    /** The study apps, plus YouTube while the channel filter is guarding it. */
    static Set<String> usableApps(Context c, Session s) {
        Set<String> set = Store.allowed(c);
        if (on(c, s)) set.add(FeedBlocker.YOUTUBE);
        return set;
    }

    /** Was the last video seen from a study channel? */
    boolean approved() { return approved; }

    /** Forgets the last video, so one session's approval does not carry into the next. */
    void reset() {
        approved = blocked = false;
        unknownSince = 0;
    }

    void check(AccessibilityNodeInfo root) {
        if (Engine.now() - lastCheck < 800) return;
        lastCheck = Engine.now();
        List<AccessibilityNodeInfo> nodes = new ArrayList<>();
        collect(root, nodes, 0);
        boolean watching = false, good = false, other = false;
        AccessibilityNodeInfo closeMini = null;
        Set<String> wanted = channels(service);
        for (AccessibilityNodeInfo n : nodes) {
            String id = String.valueOf(n.getViewIdResourceName());
            String text = (n.getText() + " " + n.getContentDescription()).toLowerCase(Locale.ROOT);
            if (id.endsWith(":id/watch_player") || text.contains("like this video")) watching = true;
            if (text.contains("close miniplayer")) closeMini = n;
            if (id.contains("miniplayer_close") || id.contains("floaty_close")) closeMini = n;
            // Under the video, the channel's handle is a line of its own.
            String line = String.valueOf(n.getText()).trim().toLowerCase(Locale.ROOT);
            if (HANDLE.matcher(line).matches()) {
                if (wanted.contains(line)) good = true;
                else other = true;
            }
        }
        // Handles count only beside the Like button, not in an open comments list.
        boolean info = false;
        for (AccessibilityNodeInfo n : nodes) {
            if (String.valueOf(n.getContentDescription()).toLowerCase(Locale.ROOT).contains("like this video")) info = true;
        }
        if (!info) good = other = false;
        long now = Engine.now();
        if (good && (watching || !blocked)) {
            blocked = false;
            approved = true;
            unknownSince = 0;
            return;
        }
        if (!watching && !other) {
            // Browsing or searching. A video that was not approved must not keep playing in the corner.
            if (blocked) {
                pause();   // the blocked video may still be in the miniplayer
                if (closeMini != null) closeMini.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            }
            approved = false;
            unknownSince = 0;
            return;
        }
        if (other) approved = false;
        else if (approved) return;   // full screen or comments hide the channel line
        else {
            if (unknownSince == 0) unknownSince = now;
            if (now - unknownSince < 6000) return;
        }
        blocked = true;
        pause();
        if (now - lastAction < 1500) return;
        lastAction = now;
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);
        Toast.makeText(service, "Not a study channel", Toast.LENGTH_SHORT).show();
    }

    void pause() {
        if (Engine.now() - lastPause < 700) return;
        lastPause = Engine.now();
        android.media.AudioManager audio =
                (android.media.AudioManager) service.getSystemService(Context.AUDIO_SERVICE);
        audio.dispatchMediaKeyEvent(new android.view.KeyEvent(
                android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE));
        audio.dispatchMediaKeyEvent(new android.view.KeyEvent(
                android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE));
    }

    private static void collect(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> out, int depth) {
        if (n == null || depth > 40 || out.size() > 600) return;
        if (n.isVisibleToUser()) out.add(n);
        for (int i = 0; i < n.getChildCount(); i++) collect(n.getChild(i), out, depth + 1);
    }
}
