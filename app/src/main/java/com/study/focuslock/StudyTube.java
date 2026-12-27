package com.study.focuslock;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Focus sessions: only videos from the chosen YouTube channels may play.
 * The channel is read from the "@handle" line under the video, so YouTube must be
 * in English, and a YouTube update can break this. Main thread only.
 */
final class StudyTube {
    private static final Pattern SUBSCRIBERS = Pattern.compile(
            "^(.+?)\\s+[\\d.,]+\\s*(?:lakh|crore|thousand|million|billion|[kmb])?\\s+subscribers?\\b");
    private static final Pattern SUBSCRIBE = Pattern.compile("^(?:subscribe to|unsubscribe from) (.+?)\\.?$");
    private static final Pattern HANDLE = Pattern.compile("@[\\p{L}\\p{M}\\p{N}._-]+");

    private final AccessibilityService service;
    private boolean approved, blocked;
    private long lastPause, lastRestart;
    private String told = "";
    private long unknownSince, lastAction, lastCheck;

    StudyTube(AccessibilityService service) { this.service = service; }

    static Set<String> channels(Context c) {
        return new HashSet<>(Store.prefs(c).getStringSet("channels", new HashSet<String>()));
    }

    static void setChannels(Context c, Set<String> set) {
        Store.prefs(c).edit().putStringSet("channels", new HashSet<>(set)).apply();
    }

    static boolean on(Context c, Session s) {
        return s.locksApps() && Store.flag(c, "yt_study", true) && !channels(c).isEmpty();
    }

    /** The study apps. In a session YouTube is usable only through the channel filter. */
    static Set<String> usableApps(Context c, Session s) {
        Set<String> set = Store.allowed(c);
        if (on(c, s)) set.add(FeedBlocker.YOUTUBE);
        else if (s.locksApps()) set.remove(FeedBlocker.YOUTUBE);
        return set;
    }

    /** Was the last video seen from a study channel? */
    boolean approved() { return approved; }

    /** Forgets the last video, so one session's approval does not carry into the next. */
    void reset() {
        approved = blocked = false;
        told = "";
        unknownSince = 0;
    }

    void check(AccessibilityNodeInfo root) {
        if (Engine.now() - lastCheck < 800) return;
        lastCheck = Engine.now();
        List<AccessibilityNodeInfo> nodes = new ArrayList<>();
        collect(root, nodes, 0);
        boolean watching = false, good = false, other = false;
        String seen = null;
        AccessibilityNodeInfo closeMini = null;
        Set<String> wanted = channels(service);
        for (AccessibilityNodeInfo n : nodes) {
            String id = String.valueOf(n.getViewIdResourceName());
            String text = (n.getText() + " " + n.getContentDescription()).toLowerCase(Locale.ROOT);
            if (id.endsWith(":id/watch_player") || text.contains("like this video")) watching = true;
            if (text.contains("close miniplayer")) closeMini = n;
            if (id.contains("miniplayer_close") || id.contains("floaty_close")) closeMini = n;
            // Under the video: the "@handle" on its own line, and the channel's name by Subscribe.
            String line = String.valueOf(n.getText()).trim().toLowerCase(Locale.ROOT);
            if (HANDLE.matcher(line).matches()) {
                if (listed(wanted, line)) { good = true; seen = line; }
                else { other = true; if (seen == null) seen = line; }
            }
            String spoken = String.valueOf(n.getContentDescription()).trim().toLowerCase(Locale.ROOT);
            for (Pattern p : new Pattern[]{SUBSCRIBERS, SUBSCRIBE}) {
                Matcher m = p.matcher(spoken);
                if (!m.find()) continue;
                if (listed(wanted, m.group(1))) { good = true; seen = m.group(1); }
                else { other = true; if (seen == null) seen = m.group(1); }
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
            if (watching && !seen.equals(told)) {
                told = seen;
                toast("Study video: " + seen);
            }
            return;
        }
        if (blocked) pause();   // never let a blocked video play while we decide what to do
        if (!watching && !other) {
            // Browsing or searching. A video that was not approved must not keep playing in the corner.
            if (blocked && closeMini != null) closeMini.performAction(AccessibilityNodeInfo.ACTION_CLICK);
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
        toast("Not a study channel" + (seen == null ? "" : ": " + seen));
        if (now - lastRestart > 8000) {
            // Start YouTube afresh: this closes the video completely, miniplayer included.
            lastRestart = now;
            Intent home = service.getPackageManager().getLaunchIntentForPackage(FeedBlocker.YOUTUBE);
            if (home != null) {
                try {
                    service.startActivity(home.addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                    blocked = false;
                    unknownSince = 0;
                    return;
                } catch (RuntimeException ignored) {
                    // fall through to Back
                }
            }
        }
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);
    }

    private void toast(String message) {
        Toast.makeText(service, message, Toast.LENGTH_SHORT).show();
    }

    /** An entry can be an @handle or a channel name; spaces and punctuation are ignored in names. */
    private static boolean listed(Set<String> wanted, String found) {
        if (wanted.contains(found)) return true;
        String name = plain(found);
        for (String w : wanted) {
            if (!name.isEmpty() && plain(w).equals(name)) return true;
        }
        return false;
    }

    private static String plain(String s) {
        return s.replaceAll("[^\\p{L}\\p{M}\\p{N}]", "");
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
