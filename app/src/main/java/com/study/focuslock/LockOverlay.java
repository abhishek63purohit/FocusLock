package com.study.focuslock;

import java.util.Calendar;
import android.widget.FrameLayout;
import android.graphics.drawable.GradientDrawable;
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
    private long askedStop;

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
        LinearLayout box = page();

        box.addView(Ui.centered(Ui.bold(service, "Stay with it", 22, Ui.TEXT)));
        ring = new RingView(service);
        Ui.add(box, ring, 4);
        state = Ui.text(service, "", 14, Ui.MUTED);
        state.setGravity(Gravity.CENTER);
        box.addView(state);

        emergency = Ui.primary(service, "", Ui.WARN, new Runnable() {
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
        apps.addView(Ui.appGrid(service, StudyTube.usableApps(service, Engine.sync(service)), new Ui.AppTap() {
            public void tap(String pkg) {
                Intent launch = service.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null) service.open(launch);
            }
        }));
        Ui.add(box, apps);

        Ui.add(box, Ui.primary(service, "Go to home screen", Ui.ACCENT, new Runnable() {
            public void run() { service.showHome(); }
        }));
        addRow = Ui.row(service, add(5), add(15));
        pause = Ui.button(service, "Pause", Ui.RAISED, new Runnable() {
            public void run() { Engine.pauseOrResume(service); refresh(); }
        });
        addRow.addView(pause, Ui.weight(service));
        Ui.add(box, addRow);
        askedStop = 0;
        stop = Ui.ghost(service, "Stop session", Ui.BAD, new Runnable() {
            public void run() {
                if (Engine.now() - askedStop > 5000) {   // ask first; a second tap stops
                    askedStop = Engine.now();
                    final TextView button = (TextView) stop;
                    button.setText("Are you sure? Tap again to stop");
                    button.postDelayed(new Runnable() {
                        public void run() { button.setText("Stop session"); }
                    }, 5000);
                } else if (Engine.now() - askedStop > 700) {
                    Engine.stop(service);
                    hide();
                }
            }
        });
        Ui.add(box, stop);
        Ui.add(box, Ui.row(service,
                Ui.ghost(service, "Phone", Ui.MUTED, new Runnable() {
                    public void run() { service.open(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:"))); }
                }),
                Ui.ghost(service, "Open FocusLock", Ui.MUTED, new Runnable() {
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
        LinearLayout box = page();
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout halo = new FrameLayout(service);
        GradientDrawable light = new GradientDrawable();
        light.setShape(GradientDrawable.OVAL);
        light.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        light.setGradientRadius(Ui.dp(service, 110));
        light.setColors(new int[]{Ui.alpha(Ui.ACCENT, 0x88), Ui.alpha(Ui.ACCENT, 0)});
        halo.setBackground(light);
        View circle = new View(service);
        circle.setBackground(Ui.outline(service, Ui.CARD, Ui.alpha(Ui.ACCENT, 0x99), 70));
        halo.addView(circle, new FrameLayout.LayoutParams(Ui.dp(service, 132), Ui.dp(service, 132), Gravity.CENTER));
        View picture = what.startsWith("feed:") ? Ui.badge(service, IconView.PLAY, Ui.BAD) : Ui.icon(service, what);
        halo.addView(picture, new FrameLayout.LayoutParams(Ui.dp(service, 72), Ui.dp(service, 72), Gravity.CENTER));
        box.addView(halo, Ui.fixed(service, 220, 220));

        boolean strict = r.strictNow(Rules.now(service));
        Ui.add(box, Ui.centered(Ui.bold(service, Apps.targetName(service, what) + " is locked", 26, Ui.TEXT)), 4);
        box.addView(Ui.centered(Ui.text(service, (r.limitMs == 0 ? "You blocked it completely"
                : "You’ve used today’s time") + (strict ? " (strict)" : ""), 15, Ui.MUTED)));
        if (r.limitMs > 0) {
            Calendar midnight = Calendar.getInstance();
            midnight.add(Calendar.DAY_OF_YEAR, 1);
            midnight.set(Calendar.HOUR_OF_DAY, 0);
            midnight.set(Calendar.MINUTE, 0);
            Ui.add(box, Ui.tag(service, "Opens again in "
                    + Ui.left(midnight.getTimeInMillis() - System.currentTimeMillis()), Ui.ACCENT), 12);
        }

        LinearLayout quote = Ui.card(service);
        TextView line = Ui.centered(Ui.text(service, Quotes.next(service), 17, Ui.TEXT));
        line.setLineSpacing(0, 1.25f);
        quote.addView(line);
        Ui.add(box, quote, 30);
        box.addView(new View(service), new LinearLayout.LayoutParams(1, 0, 1));

        if (r.passesLeft() > 0) {
            Ui.add(box, Ui.button(service, "Emergency pass: " + (r.passMs / Session.MINUTE) + " min ("
                    + r.passesLeft() + " left today)", Ui.RAISED, new Runnable() {
                public void run() {
                    if (!Rules.usePass(service, what)) return;
                    Intent launch = what.startsWith("feed:") ? null
                            : service.getPackageManager().getLaunchIntentForPackage(what);
                    if (launch != null) service.open(launch);
                    else service.showHome();
                }
            }), 16);
        }
        Ui.add(box, Ui.primary(service, "Go to home screen", Ui.ACCENT, new Runnable() {
            public void run() { service.showHome(); }
        }), 12);
        attach(box);
    }

    private LinearLayout page() {
        LinearLayout box = Ui.column(service);
        box.setPadding(Ui.dp(service, 18), Ui.dp(service, 44), Ui.dp(service, 18), Ui.dp(service, 28));
        return box;
    }

    private TextView add(final int minutes) {
        return Ui.button(service, "+" + minutes + " min", Ui.RAISED, new Runnable() {
            public void run() { Engine.addMinutes(service, minutes); refresh(); }
        });
    }

    private void attach(LinearLayout box) {
        ScrollView scroll = new ScrollView(service);
        scroll.setFillViewport(true);
        scroll.setBackground(Ui.backdrop(Ui.ACCENT));
        scroll.addView(box);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        Ui.clearOfBars(scroll);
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
