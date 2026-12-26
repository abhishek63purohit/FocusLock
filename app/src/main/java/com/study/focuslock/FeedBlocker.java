package com.study.focuslock;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.util.List;

/**
 * Spots Reels / Shorts / Spotlight by the internal names of their video screens, then presses Back.
 * These names are chosen by YouTube, Instagram and Snapchat and can change in an app update.
 * If blocking stops working, this is the file to edit.
 */
final class FeedBlocker {
    static final String YOUTUBE = "com.google.android.youtube";
    static final String INSTAGRAM = "com.instagram.android";
    static final String SNAPCHAT = "com.snapchat.android";
    private static final String CHROME = "com.android.chrome";

    private static final String[] SHORTS = {"reel_recycler", "reel_player_page_container", "reel_watch_fragment_root"};
    private static final String[] REELS = {"clips_viewer_view_pager"};
    private static final String[] SPOTLIGHT = {"spotlight_container"};

    private final AccessibilityService service;
    private long lastBack, firstBack;
    private int backs;

    FeedBlocker(AccessibilityService service) { this.service = service; }

    void check(String pkg, AccessibilityNodeInfo root) {
        if (root == null) return;
        boolean found;
        if (YOUTUBE.equals(pkg)) found = on("block_youtube") && visible(root, pkg, SHORTS);
        else if (INSTAGRAM.equals(pkg)) found = on("block_instagram") && visible(root, pkg, REELS);
        else if (SNAPCHAT.equals(pkg)) found = on("block_snapchat") && visible(root, pkg, SPOTLIGHT);
        else if (CHROME.equals(pkg)) found = shortsUrl(root);
        else return;
        if (found) leave();
    }

    private boolean on(String key) { return Store.flag(service, key, true); }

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

    private boolean shortsUrl(AccessibilityNodeInfo root) {
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId(CHROME + ":id/url_bar")) {
            CharSequence text = n.getText();
            if (text == null || n.isFocused()) continue;
            String url = text.toString();
            if (url.contains("youtube.com/shorts") || url.contains("instagram.com/reel")) return true;
        }
        return false;
    }

    /** Back first. If the feed is still there after two tries, go Home. */
    private void leave() {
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
            Store.addStat((Context) service, "reels", 1);
            Toast.makeText(service, "Short videos are blocked", Toast.LENGTH_SHORT).show();
        }
    }
}
