package com.study.focuslock;

import android.content.Context;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

/** The small floating timer. Tap for allowed apps and emergency time; drag to move it. */
final class Bubble {
    private final BlockerService service;
    private final WindowManager windows;
    private TextView view;
    private WindowManager.LayoutParams lp;
    private int x, y, lastColor;

    Bubble(BlockerService service) {
        this.service = service;
        windows = (WindowManager) service.getSystemService(Context.WINDOW_SERVICE);
        x = Ui.dp(service, 12);
        y = Ui.dp(service, 90);
    }

    void show(Session s) {
        int color = Ui.stateColor(s);
        String text = s.emergency ? "SOS " + Engine.clock(s.emergencyLeftMs) : Engine.clock(s.remainingMs);
        if (view == null) {
            view = Ui.bold(service, text, 15, Ui.on(color));
            view.setPadding(Ui.dp(service, 16), Ui.dp(service, 10), Ui.dp(service, 16), Ui.dp(service, 10));
            view.setBackground(Ui.pill(service, color));
            lastColor = color;
            view.setOnTouchListener(new View.OnTouchListener() {
                private float downX, downY;
                private int startX, startY;
                private boolean moved;

                @Override
                public boolean onTouch(View v, MotionEvent e) {
                    if (e.getAction() == MotionEvent.ACTION_DOWN) {
                        downX = e.getRawX();
                        downY = e.getRawY();
                        startX = lp.x;
                        startY = lp.y;
                        moved = false;
                    } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                        if (Math.abs(dx) > Ui.dp(service, 8) || Math.abs(dy) > Ui.dp(service, 8)) moved = true;
                        if (moved && view != null) {
                            x = lp.x = startX + (int) dx;
                            y = lp.y = startY + (int) dy;
                            windows.updateViewLayout(view, lp);
                        }
                    } else if (e.getAction() == MotionEvent.ACTION_UP && !moved) {
                        service.openPanel();
                    }
                    return true;
                }
            });
            lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = x;
            lp.y = y;
            windows.addView(view, lp);
            return;
        }
        view.setText(text);
        view.setTextColor(Ui.on(color));
        if (color != lastColor) {
            view.setBackground(Ui.pill(service, color));
            lastColor = color;
        }
    }

    void hide() {
        if (view == null) return;
        windows.removeView(view);
        view = null;
    }
}
