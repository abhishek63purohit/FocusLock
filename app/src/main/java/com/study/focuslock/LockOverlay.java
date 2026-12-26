package com.study.focuslock;

import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The full-screen panel. Either the session panel (timer, allowed apps, emergency)
 * or the notice that an app has reached its limit.
 */
final class LockOverlay {
    private final BlockerService service;
    private final WindowManager windows;
    private View view;
    private String target;       // null for the session panel
    private boolean automatic;   // shown because something was blocked
    private RingView ring;
    private TextView state, emergency, pause;
    private LinearLayout addRow;
    private View stop;

    LockOverlay(BlockerService service) {
        this.service = service;
        windows = (WindowManager) service.getSystemService(Context.WINDOW_SERVICE);
    }

    boolean isShowing() { return view != null; }

    boolean isSessionPanel() { return view != null && target == null; }

    /** Has the reason for showing this panel gone away? */
    boolean isStale(Session s) {
        if (target != null) {
            Rule r = Rules.get(service, target);
            return r == null || !r.blocked(Rules.now(service));
        }
        // A panel you opened yourself stays until you close it or the session ends.
        return !s.active || (automatic && !s.locksApps());
    }

    void showSession(boolean blocked) {
        if (view != null) return;
        target = null;
        automatic = blocked;
        LinearLayout box = Ui.page(service);

        ring = new RingView(service);
        box.addView(ring);
        state = Ui.text(service, "", 14, Ui.MUTED);
        state.setGravity(Gravity.CENTER);
        box.addView(state);

        emergency = Ui.button(service, "", Ui.WARN, new Runnable() {
            public void run() {
                boolean starting = !Engine.sync(service).emergency;
                Engine.toggleEmergency(service);
                if (starting) service.showHome();
                else refresh();
            }
        });
        Ui.add(box, emergency);

        LinearLayout apps = Ui.card(service);
        apps.addView(Ui.heading(service, "Your study apps"));
        apps.addView(Ui.appGrid(service, Store.allowed(service), new Ui.AppTap() {
            public void tap(String pkg) {
                Intent launch = service.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null) service.open(launch);
            }
        }));
        Ui.add(box, apps);

        Ui.add(box, Ui.button(service, "Go to home screen", Ui.ACCENT, new Runnable() {
            public void run() { service.showHome(); }
        }));
        addRow = Ui.row(service, add(5), add(15));
        pause = Ui.button(service, "Pause", Ui.CARD, new Runnable() {
            public void run() { Engine.pauseOrResume(service); refresh(); }
        });
        addRow.addView(pause, Ui.weight(service));
        Ui.add(box, addRow);
        stop = Ui.button(service, "Stop session", Ui.BAD, new Runnable() {
            public void run() { Engine.stop(service); hide(); }
        });
        Ui.add(box, stop);
        Ui.add(box, Ui.row(service,
                Ui.button(service, "Phone", Ui.CARD, new Runnable() {
                    public void run() { service.open(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:"))); }
                }),
                Ui.button(service, "Open FocusLock", Ui.CARD, new Runnable() {
                    public void run() { service.open(new Intent(service, MainActivity.class)); }
                })));
        attach(box);
    }

    void showRule(final String what) {
        if (view != null) return;
        target = what;
        automatic = true;
        Rule r = Rules.get(service, what);
        if (r == null) return;
        LinearLayout box = Ui.page(service);
        TextView title = Ui.text(service, Apps.targetName(service, what), 30, Ui.TEXT);
        title.setGravity(Gravity.CENTER);
        TextView why = Ui.text(service, (r.limitMs == 0 ? "Blocked completely." : "Today's limit is used up.")
                + "\n" + Ui.left(r.endsAt - Rules.now(service)) + " left on this rule"
                + (r.strict ? " (strict)." : "."), 16, Ui.MUTED);
        why.setGravity(Gravity.CENTER);
        box.addView(title);
        box.addView(why);
        if (r.passesLeft() > 0) {
            Ui.add(box, Ui.button(service, "Emergency pass: " + (r.passMs / Session.MINUTE) + " min  ("
                    + r.passesLeft() + " left today)", Ui.WARN, new Runnable() {
                public void run() {
                    if (!Rules.usePass(service, what)) return;
                    Intent launch = what.startsWith("feed:") ? null
                            : service.getPackageManager().getLaunchIntentForPackage(what);
                    if (launch != null) service.open(launch);
                    else service.showHome();
                }
            }));
        }
        Ui.add(box, Ui.button(service, "Go to home screen", Ui.ACCENT, new Runnable() {
            public void run() { service.showHome(); }
        }));
        attach(box);
    }

    private TextView add(final int minutes) {
        return Ui.button(service, "+" + minutes + " min", Ui.CARD, new Runnable() {
            public void run() { Engine.addMinutes(service, minutes); refresh(); }
        });
    }

    private void attach(LinearLayout box) {
        ScrollView scroll = new ScrollView(service);
        scroll.setFillViewport(true);
        scroll.setBackground(Ui.backdrop(target == null ? Ui.ACCENT : Ui.BAD));
        scroll.addView(box);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        windows.addView(scroll, lp);
        view = scroll;
        Ui.enter(box);
        refresh();
    }

    void refresh() {
        if (view == null || target != null) return;
        Session s = Engine.sync(service);
        ring.set(s);
        state.setText((s.strict ? "Strict mode  ·  " : "") + "round " + s.round + " of " + s.rounds);
        emergency.setText(s.emergency ? "End emergency and lock again"
                : "Emergency use  ·  " + Engine.clock(s.emergencyLeftMs) + " left");
        emergency.setVisibility(s.emergency || s.canEmergency() ? View.VISIBLE : View.GONE);
        addRow.setVisibility(s.inBreak ? View.GONE : View.VISIBLE);
        pause.setText(s.paused ? "Resume" : "Pause");
        pause.setVisibility(s.paused || s.canPause() ? View.VISIBLE : View.GONE);
        stop.setVisibility(s.strict ? View.GONE : View.VISIBLE);
    }

    void hide() {
        if (view == null) return;
        windows.removeView(view);
        view = null;
    }
}
