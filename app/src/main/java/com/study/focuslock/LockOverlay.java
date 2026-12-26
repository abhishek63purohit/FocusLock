package com.study.focuslock;

import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The full-screen lock screen shown over everything that is not allowed. */
final class LockOverlay {
    private final BlockerService service;
    private final WindowManager windows;
    private View view;
    private TextView time, phase;
    private Button pause, add5, add15, stop;

    LockOverlay(BlockerService service) {
        this.service = service;
        windows = (WindowManager) service.getSystemService(Context.WINDOW_SERVICE);
    }

    boolean isShowing() { return view != null; }

    void show() {
        if (view != null) return;
        LinearLayout box = Ui.column(service);
        box.setPadding(Ui.dp(service, 24), Ui.dp(service, 56), Ui.dp(service, 24), Ui.dp(service, 32));

        phase = Ui.text(service, "", 16, Ui.MUTED);
        phase.setGravity(Gravity.CENTER);
        time = Ui.text(service, "", 56, Ui.TEXT);
        time.setGravity(Gravity.CENTER);
        box.addView(phase);
        box.addView(time);

        add5 = Ui.button(service, "+5 min", new Runnable() {
            public void run() { Engine.addMinutes(service, 5); refresh(); }
        });
        add15 = Ui.button(service, "+15 min", new Runnable() {
            public void run() { Engine.addMinutes(service, 15); refresh(); }
        });
        pause = Ui.button(service, "Pause", new Runnable() {
            public void run() { Engine.pauseOrResume(service); refresh(); }
        });
        box.addView(Ui.row(service, add5, add15, pause));
        stop = Ui.button(service, "Stop session", new Runnable() {
            public void run() { Engine.stop(service); hide(); }
        });
        box.addView(stop);

        box.addView(Ui.heading(service, "Your allowed apps"));
        for (final String pkg : Apps.selectable(service)) {
            if (!Store.allowed(service).contains(pkg)) continue;
            box.addView(Ui.button(service, Apps.label(service, pkg), new Runnable() {
                public void run() {
                    Intent launch = service.getPackageManager().getLaunchIntentForPackage(pkg);
                    if (launch != null) service.open(launch);
                }
            }));
        }
        box.addView(Ui.heading(service, "Always available"));
        box.addView(Ui.button(service, "Phone", new Runnable() {
            public void run() { service.open(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:"))); }
        }));
        box.addView(Ui.button(service, "Timer and insights", new Runnable() {
            public void run() { service.open(new Intent(service, MainActivity.class)); }
        }));

        ScrollView scroll = new ScrollView(service);
        scroll.setBackgroundColor(Ui.BACKGROUND);
        scroll.addView(box);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE);
        windows.addView(scroll, lp);
        view = scroll;
        refresh();
    }

    void refresh() {
        if (view == null) return;
        Session s = Engine.sync(service);
        time.setText(Engine.clock(s.remainingMs));
        phase.setText((s.strict ? "Strict mode" : "Focus") + "  ·  round " + s.round + " of " + s.rounds
                + (s.paused ? "  ·  paused" : ""));
        pause.setText(s.paused ? "Resume" : "Pause");
        stop.setVisibility(s.strict ? View.GONE : View.VISIBLE);
    }

    void hide() {
        if (view == null) return;
        windows.removeView(view);
        view = null;
    }
}
