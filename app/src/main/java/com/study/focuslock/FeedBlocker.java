package com.study.focuslock;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.util.List;

/**
 * Spots Reels / Shorts / Spotlight by the internal names of their video screens.
 * These names are chosen by YouTube, Instagram and Snapchat and can change in an app update.
 * If blocking stops working, this is the file to edit.
 */
final class FeedBlocker {
    static final String YOUTUBE = "com.google.android.youtube";
    static final String INSTAGRAM = "com.instagram.android";
    static final String SNAPCHAT = "com.snapchat.android";
    static final String CHROME = "com.android.chrome";

    private static final String[] SHORTS = {"reel_recycler", "reel_player_page_container", "reel_watch_fragment_root"};
    private static final String[] REELS = {"clips_viewer_view_pager"};
    private static final String[] SPOTLIGHT = {"spotlight_container"};

    private final AccessibilityService service;
    private long lastBack, firstBack;
    private int backs;

    FeedBlocker(AccessibilityService service) { this.service = service; }

    /** Which short-video feed is on screen: an Apps.SHORTS / REELS / SPOTLIGHT id, or null. */
    String detect(String pkg, AccessibilityNodeInfo root) {
        if (root == null) return null;
        if (YOUTUBE.equals(pkg)) return visible(root, pkg, SHORTS) ? Apps.SHORTS : null;
        if (INSTAGRAM.equals(pkg)) return visible(root, pkg, REELS) ? Apps.REELS : null;
        if (SNAPCHAT.equals(pkg)) return visible(root, pkg, SPOTLIGHT) ? Apps.SPOTLIGHT : null;
        if (CHROME.equals(pkg)) return fromUrl(root);
        return null;
    }

    private boolean visible(AccessibilityNodeInfo root, String pkg, String[] ids) {
        int screen = service.getResources().getDisplayMetrics().heightPixels;
        Rect box = new Rect();
        for (String id : ids) {
            List<AccessibilityNodeInfo> nodes = root.findAccessibilityNodeInfosByViewId(pkg + ":id/" + id);
            for (AccessibilityNodeInfo n : nodes) {
                n.getBoundsInScreen(box);
                // Only a large, on-screen player counts, not a thumbnail shelf or a preloaded page.
                if (n.isVisibleToUser() && box.height() > screen / 2) return true;
            }
        }
        return false;
    }

    private String fromUrl(AccessibilityNodeInfo root) {
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId(CHROME + ":id/url_bar")) {
            CharSequence text = n.getText();
            if (text == null || n.isFocused()) continue;
            String url = text.toString();
            if (url.contains("youtube.com/shorts")) return Apps.SHORTS;
            if (url.contains("instagram.com/reel")) return Apps.REELS;
        }
        return null;
    }

    /** Is Chrome showing a YouTube page? */
    boolean onYouTube(AccessibilityNodeInfo root) {
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId(CHROME + ":id/url_bar")) {
            CharSequence text = n.getText();
            if (text != null && !n.isFocused() && Links.isYouTube(text.toString())) return true;
        }
        return false;
    }

    void leave() { leave("Short videos are blocked", true); }

    void leave(String message) { leave(message, false); }

    /** Back first. If the page is still there after two tries, go Home. */
    private void leave(String message, boolean isShort) {
        long now = Engine.now();
        if (now - lastBack < 900) return;
        if (now - firstBack > 5000) {
            firstBack = now;
            backs = 0;
        }
        lastBack = now;
        backs++;
        service.performGlobalAction(backs > 2
                ? AccessibilityService.GLOBAL_ACTION_HOME : AccessibilityService.GLOBAL_ACTION_BACK);
        if (backs == 1) {
            if (isShort) Store.addStat(service, "reels", 1);
            Toast.makeText(service, message, Toast.LENGTH_SHORT).show();
        }
    }
}
