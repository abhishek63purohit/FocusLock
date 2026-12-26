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
    private long unknownSince, lastAction;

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

    /** Outside sessions: remembers the channel of the open video, so the Apps tab can offer to add it. */
    static void noteChannel(Context c, AccessibilityNodeInfo root) {
        List<AccessibilityNodeInfo> nodes = new ArrayList<>();
        collect(root, nodes, 0);
        boolean info = false;
        String handle = null;
        for (AccessibilityNodeInfo n : nodes) {
            if (String.valueOf(n.getContentDescription()).toLowerCase(Locale.ROOT).contains("like this video")) info = true;
            String line = String.valueOf(n.getText()).trim().toLowerCase(Locale.ROOT);
            if (HANDLE.matcher(line).matches()) handle = line;
        }
        if (info && handle != null && !handle.equals(Store.prefs(c).getString("last_channel", null))) {
            Store.prefs(c).edit().putString("last_channel", handle).apply();
        }
    }

    void check(AccessibilityNodeInfo root) {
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
        remember(nodes);
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);
        Toast.makeText(service, "Not a study channel", Toast.LENGTH_SHORT).show();
    }

    private void pause() {
        if (Engine.now() - lastPause < 700) return;
        lastPause = Engine.now();
        android.media.AudioManager audio =
                (android.media.AudioManager) service.getSystemService(Context.AUDIO_SERVICE);
        audio.dispatchMediaKeyEvent(new android.view.KeyEvent(
                android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE));
        audio.dispatchMediaKeyEvent(new android.view.KeyEvent(
                android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE));
    }

    /** Keeps what was readable on the blocked screen, to repair detection. */
    private void remember(List<AccessibilityNodeInfo> nodes) {
        StringBuilder out = new StringBuilder();
        for (AccessibilityNodeInfo n : nodes) {
            if (n.getText() == null && n.getContentDescription() == null && n.getViewIdResourceName() == null) continue;
            out.append(n.getViewIdResourceName()).append(" | ").append(n.getText())
                    .append(" | ").append(n.getContentDescription()).append('\n');
            if (out.length() > 6000) break;
        }
        Store.prefs(service).edit().putString("screen", out.toString()).apply();
    }

    private static void collect(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> out, int depth) {
        if (n == null || depth > 40 || out.size() > 600) return;
        if (n.isVisibleToUser()) out.add(n);
        for (int i = 0; i < n.getChildCount(); i++) collect(n.getChild(i), out, depth + 1);
    }
}
