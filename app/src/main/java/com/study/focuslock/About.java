package com.study.focuslock;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Build;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** "About me" and "Send feedback". */
final class About {
    private static final String MAIL = "abhishek63purohit@gmail.com";
    private static final String PRIVACY = "https://focuslock-app.pages.dev/privacy.html";

    static void show(Activity a) {
        final Dialog page = new Dialog(a, android.R.style.Theme_Material_NoActionBar);
        page.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 22), Ui.dp(a, 18), Ui.dp(a, 22), Ui.dp(a, 40));

        ImageView photo = new ImageView(a);
        photo.setImageResource(R.drawable.founder);
        photo.setAdjustViewBounds(true);
        photo.setContentDescription("Abhishek Purohit");
        photo.setOutlineProvider(new ViewOutlineProvider() {
            public void getOutline(View v, Outline o) {   // round the two lower corners only
                int r = Ui.dp(v.getContext(), 28);
                o.setRoundRect(0, -r, v.getWidth(), v.getHeight(), r);
            }
        });
        photo.setClipToOutline(true);
        TextView close = Ui.centered(Ui.text(a, "✕", 18, 0xFFFFFFFF));
        close.setBackground(Ui.round(a, 0x99000000, 20));
        close.setContentDescription("Close");
        close.setOnClickListener(v -> page.dismiss());
        FrameLayout hero = new FrameLayout(a);
        hero.addView(photo, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40),
                Gravity.TOP | Gravity.END);
        corner.setMargins(0, Ui.dp(a, 14), Ui.dp(a, 14), 0);
        hero.addView(close, corner);

        Ui.add(box, Ui.bold(a, "Abhishek Purohit", 26, Ui.TEXT), 0);
        box.addView(Ui.text(a, "Founder of FocusLock", 14, Ui.ACCENT));
        ImageView sign = new ImageView(a);
        sign.setImageResource(R.drawable.signature);
        sign.setColorFilter(Ui.TEXT);
        sign.setScaleType(ImageView.ScaleType.FIT_START);
        sign.setContentDescription("Signature of Abhishek Purohit");
        LinearLayout.LayoutParams narrow = Ui.fixed(a, 150, 58);
        narrow.topMargin = Ui.dp(a, 8);
        box.addView(sign, narrow);

        Ui.add(box, Ui.bold(a, "Hi, thanks for being a part of FocusLock!", 22, Ui.TEXT), 26);
        paragraph(a, box, "I’m Abhishek, the founder of this app. I built it together with Claude.");
        Ui.add(box, Ui.bold(a, "Why I built FocusLock", 18, Ui.TEXT), 24);
        paragraph(a, box, "A phone can teach you almost anything. It can also take a whole evening, one "
                + "video at a time. Students don’t need less technology. They need technology that stays on "
                + "their side.");
        paragraph(a, box, "So I made FocusLock: it keeps the lecture open and closes the rest, so the hours "
                + "you planned to study stay yours.");
        paragraph(a, box, "You don’t have to be perfect. Start one session today. That is how it begins.");

        point(a, box, IconView.CHECK, "Every feature is free", "No payments and no premium. Ads help pay for it.");
        point(a, box, IconView.LOCK, "Private by design",
                "Blocking works offline. If you join Groups, your nickname, avatar and focus minutes "
                        + "are sent online. When you are online, Google shows ads after sessions and in the Shop, "
                        + "and gets some data about your phone. FocusLock never sends app names, channels or "
                        + "your screen.");
        Ui.add(box, Ui.ghost(a, "Privacy policy", Ui.ACCENT, () -> {
            try {
                a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY)));
            } catch (ActivityNotFoundException none) {
                android.widget.Toast.makeText(a, PRIVACY, android.widget.Toast.LENGTH_LONG).show();
            }
        }), 12);
        point(a, box, IconView.PLAY, "Made for students", "Study channels, daily limits and strict mode.");

        Ui.add(box, Ui.text(a, "Keep going.", 15, Ui.MUTED), 24);

        Ui.add(box, Ui.text(a, "Avatar drawings: Open Peeps by Pablo Stanley (CC0).", 12, Ui.MUTED), 16);

        // Hold this line to switch test ads on or off for this phone only.
        TextView version = Ui.text(a, versionLine(a), 12, Ui.MUTED);
        version.setOnLongClickListener(v -> {
            Ads.setTesting(a, !Ads.testing(a));
            version.setText(versionLine(a));
            android.widget.Toast.makeText(a, Ads.testing(a) ? "Test ads are ON for this phone"
                    : "Test ads are OFF. Do not tap real ads.", android.widget.Toast.LENGTH_LONG).show();
            return true;
        });
        Ui.add(box, version, 16);

        ScrollView scroll = new ScrollView(a);
        scroll.setBackground(Ui.backdrop(Ui.ACCENT));
        LinearLayout all = Ui.column(a);
        all.addView(hero);
        all.addView(box);
        scroll.addView(all);
        Ui.clearOfBars(scroll);
        page.setContentView(scroll);
        page.show();
    }

    private static String version(Activity a) {
        try {
            return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            return "?";   // our own package is always there
        }
    }

    private static String versionLine(Activity a) {
        return "Version " + version(a) + (Ads.testing(a) ? "  ·  test ads on" : "");
    }

    private static void paragraph(Activity a, LinearLayout box, String words) {
        TextView t = Ui.text(a, words, 15, Ui.MUTED);
        t.setLineSpacing(0, 1.3f);
        Ui.add(box, t, 10);
    }

    private static void point(Activity a, LinearLayout box, int shape, String name, String about) {
        LinearLayout card = Ui.card(a);
        LinearLayout line = Ui.line(a);
        line.addView(Ui.badge(a, shape, Ui.ACCENT), Ui.fixed(a, 42, 42));
        LinearLayout words = Ui.column(a);
        words.setPadding(Ui.dp(a, 14), 0, 0, 0);
        words.addView(Ui.heading(a, name));
        words.addView(Ui.text(a, about, 13, Ui.MUTED));
        line.addView(words, Ui.grow());
        card.addView(line);
        Ui.add(box, card, 12);
    }

    static void feedback(Activity a) {
        LinearLayout box = Ui.column(a);
        Dialog sheet = Ui.sheet(a, box);
        box.addView(Ui.bold(a, "Send feedback", 20, Ui.TEXT));
        box.addView(Ui.text(a, "An idea, a bug or anything else.", 13, Ui.MUTED));
        final String[] kinds = {"Idea", "Bug", "Other"};
        final int[] kind = {0};
        Ui.add(box, Ui.segmented(a, kinds, 0, Ui.ACCENT, i -> kind[0] = i), 14);
        EditText words = new EditText(a);
        words.setHint("Tell me what’s on your mind");
        words.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        words.setMinLines(5);
        words.setGravity(Gravity.TOP);
        words.setTextColor(Ui.TEXT);
        words.setHintTextColor(Ui.MUTED);
        words.setBackground(Ui.round(a, Ui.CARD, 12));
        words.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        Ui.add(box, words, 12);
        Ui.add(box, Ui.primary(a, "Send by email", Ui.ACCENT, () -> {
            String text = words.getText().toString().trim();
            if (text.isEmpty()) return;
            String subject = "FocusLock " + kinds[kind[0]].toLowerCase(java.util.Locale.ROOT);
            String body = text + "\n\nFocusLock " + version(a) + ", " + Build.MODEL + ", Android " + Build.VERSION.RELEASE;
            Intent mail = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + MAIL
                    + "?subject=" + Uri.encode(subject) + "&body=" + Uri.encode(body)));
            mail.putExtra(Intent.EXTRA_EMAIL, new String[]{MAIL});
            mail.putExtra(Intent.EXTRA_SUBJECT, subject);
            mail.putExtra(Intent.EXTRA_TEXT, body);
            try {
                a.startActivity(mail);
                sheet.dismiss();
            } catch (ActivityNotFoundException none) {
                android.widget.Toast.makeText(a, "No email app. Write to " + MAIL,
                        android.widget.Toast.LENGTH_LONG).show();
            }
        }), 16);
        Ui.add(box, Ui.centered(Ui.text(a, "Opens your email app. You press send there.", 12, Ui.MUTED)), 8);
    }
}
