package com.study.focuslock;

import android.app.Activity;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.Toast;

/** Avatar sections that open after rewarded ads the user chooses to watch. Saved on this phone. */
final class Shop {
    private final Activity a;
    private final Runnable unlocked;
    private final LinearLayout box;

    /** How many ads open a whole section of the editor. 0 means it is always open. */
    private static int needed(int layer) {
        return layer == AvatarView.HAIR ? 1 : layer == AvatarView.BACK ? 2 : 0;
    }

    private static String key(int layer) { return layer == AvatarView.HAIR ? "shop_hair" : "shop_back"; }

    private static int watched(Context c, int layer) { return Store.prefs(c).getInt(key(layer), 0); }

    static boolean locked(Context c, int layer) {
        return needed(layer) > 0 && watched(c, layer) < needed(layer);
    }

    /** The words on a locked section: what to do and what you get. */
    static String offer(int layer) {
        return layer == AvatarView.HAIR ? "Watch 1 ad to unlock all hair styles"
                : "Watch 2 ads to unlock all backgrounds";
    }

    /** "unlocked" runs each time something changes, so the screen underneath can redraw. */
    static void show(Activity a, Runnable unlocked) {
        if (Engine.sync(a).active) {
            say(a, "The Shop opens after your session.");
            return;
        }
        new Shop(a, unlocked);
    }

    private Shop(Activity activity, Runnable changed) {
        a = activity;
        unlocked = changed;
        box = Ui.column(a);
        Ui.sheet(a, box);
        load();
        fill();
    }

    private void load() { Ads.loadRewarded(a, this::fill); }

    private static void say(Context c, String words) { Toast.makeText(c, words, Toast.LENGTH_LONG).show(); }

    private void fill() {
        box.removeAllViews();
        box.addView(Ui.bold(a, "Shop", 20, Ui.TEXT));
        box.addView(Ui.text(a, "Unlocks stay on this phone.", 13, Ui.MUTED));
        item(AvatarView.HAIR, "Hair styles");
        item(AvatarView.BACK, "Backgrounds");
    }

    private void item(int layer, String name) {
        LinearLayout card = Ui.card(a);
        card.addView(Ui.heading(a, name));
        if (!locked(a, layer)) {
            card.addView(Ui.text(a, "Unlocked", 13, Ui.GOOD));
            Ui.add(box, card);
            return;
        }
        int done = watched(a, layer), all = needed(layer);
        card.addView(Ui.text(a, offer(layer) + "." + (all > 1 ? " " + done + " of " + all + " watched." : ""),
                13, Ui.MUTED));
        if (Ads.online(a) && Ads.rewardReady()) {
            Ui.add(card, Ui.button(a, all > 1 ? "Watch ad " + (done + 1) + " of " + all : "Watch ad",
                    Ui.ACCENT, () -> watch(layer)), 10);
        } else if (Ads.rewardLoading()) {
            Ui.add(card, Ui.ghost(a, "Loading ad…", Ui.MUTED, () -> { }), 10);
        } else {
            Ui.add(card, Ui.ghost(a, Ads.online(a) ? "No ad right now. Tap to try again"
                    : "You are offline. Tap to try again", Ui.MUTED, () -> {
                load();
                fill();
            }), 10);
        }
        Ui.add(box, card);
    }

    private void watch(int layer) {
        final boolean[] counted = {false};
        Ads.showRewarded(a, () -> {
            counted[0] = true;
            Store.prefs(a).edit().putInt(key(layer), watched(a, layer) + 1).apply();
        }, () -> {
            if (!counted[0]) say(a, "That ad did not count.");
            load();
            fill();
            unlocked.run();
        });
    }
}
