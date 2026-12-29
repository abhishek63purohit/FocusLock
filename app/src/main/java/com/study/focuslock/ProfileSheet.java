package com.study.focuslock;

import android.app.Dialog;
import android.text.InputFilter;
import android.view.Gravity;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

/** Nickname and avatar, opened from Settings (or from Groups the first time). */
final class ProfileSheet {
    private final MainActivity a;
    private final LinearLayout box;
    private final Dialog sheet;
    private final int[] parts;
    private final EditText name;
    private final CheckBox agreed;
    private int layer;

    static void show(MainActivity a) { new ProfileSheet(a); }

    private ProfileSheet(MainActivity activity) {
        a = activity;
        box = Ui.column(a);
        parts = AvatarView.decode(Cloud.avatar(a));
        name = new EditText(a);
        name.setHint("Nickname (not your real name)");
        name.setText(Cloud.nick(a));
        name.setSingleLine(true);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});
        name.setTextColor(Ui.TEXT);
        name.setHintTextColor(Ui.MUTED);
        name.setBackground(Ui.round(a, Ui.CARD, 20));
        name.setPadding(Ui.dp(a, 18), Ui.dp(a, 14), Ui.dp(a, 18), Ui.dp(a, 14));
        agreed = new CheckBox(a);
        agreed.setText("I am 18 or older, or my parent or guardian has said yes.");
        agreed.setTextColor(Ui.TEXT);
        agreed.setChecked(!Cloud.nick(a).isEmpty());
        sheet = Ui.sheet(a, box);
        fill();
    }

    private void fill() {
        box.removeAllViews();
        box.addView(Ui.bold(a, "Your profile", 20, Ui.TEXT));
        FrameLayout preview = new FrameLayout(a);
        preview.addView(new AvatarView(a, AvatarView.encode(parts)),
                new FrameLayout.LayoutParams(Ui.dp(a, 128), Ui.dp(a, 128), Gravity.CENTER));
        Ui.add(box, preview, 12);
        Ui.add(box, name, 14);

        LinearLayout tabs = new LinearLayout(a);
        for (int i = 0; i < AvatarView.LAYERS.length; i++) {
            final int which = i;
            tabs.addView(Ui.chip(a, AvatarView.LAYERS[i], i == layer, Ui.ACCENT, () -> {
                layer = which;
                fill();
            }));
        }
        HorizontalScrollView across = new HorizontalScrollView(a);
        across.addView(tabs);
        Ui.add(box, across, 14);

        LinearLayout choices = new LinearLayout(a);
        for (int i = 0; i < AvatarView.SIZES[layer]; i++) {
            final int which = i;
            int[] trial = parts.clone();
            trial[layer] = i;
            FrameLayout ring = new FrameLayout(a);
            ring.setBackground(Ui.outline(a, 0, i == parts[layer] ? Ui.ACCENT : 0, 34));
            ring.addView(new AvatarView(a, AvatarView.encode(trial)),
                    new FrameLayout.LayoutParams(Ui.dp(a, 56), Ui.dp(a, 56), Gravity.CENTER));
            ring.setOnClickListener(v -> {
                parts[layer] = which;
                fill();
            });
            choices.addView(ring, new LinearLayout.LayoutParams(Ui.dp(a, 68), Ui.dp(a, 68)));
        }
        HorizontalScrollView options = new HorizontalScrollView(a);
        options.addView(choices);
        Ui.add(box, options, 10);

        if (Cloud.nick(a).isEmpty()) Ui.add(box, agreed, 12);
        Ui.add(box, Ui.primary(a, "Save", Ui.ACCENT, () -> {
            String nick = name.getText().toString().trim();
            if (!nick.matches(Cloud.NICK)) a.toast("Use 2 to 12 letters. No numbers or symbols.");
            else if (!agreed.isChecked()) a.toast("Ask your parent or guardian first, then tick the box.");
            else {
                Cloud.profile(a, nick, AvatarView.encode(parts));
                SyncJob.schedule(a);
                sheet.dismiss();
                a.render();
            }
        }), 16);
        if (!Cloud.nick(a).isEmpty()) {
            Ui.add(box, Ui.ghost(a, "Delete my Groups data", Ui.BAD, () -> a.confirm("Delete your Groups data?",
                    "You leave your group, a group you made is deleted, and your online entry is removed. "
                            + "Your focus history stays on this phone.", "Delete", () -> {
                        sheet.dismiss();
                        Cloud.run(() -> {
                            Cloud.deleteEverything(a);
                            return null;
                        }, (done, error) -> {
                            a.toast(error != null ? error : "Groups data deleted");
                            a.render();
                        });
                    })), 10);
        }
    }
}
