package com.shixing.app;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;

final class Ui {
    static final int PAPER = 0xfff1f5ff, SOFT = 0xffb4c5dd, MINT = 0xff9ce5db,
            INK = 0xff092537, GOLD = 0xffffe1a9, GLASS = 0xb5172540;

    static int dp(Context c, float n) {
        return Math.round(n * c.getResources().getDisplayMetrics().density);
    }

    static String clock(int minutes) {
        return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    static GradientDrawable shape(Context c, int fill, float radius, int border) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(c, radius));
        if (border != 0) bg.setStroke(dp(c, 1), border);
        return bg;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static TextView label(Context c, String title, float size, int color, boolean strong) {
        TextView t = new TextView(c);
        t.setText(title);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(strong ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(dp(c, 3), 1);
        return t;
    }

    static TextView action(Context c, String title, boolean main, Runnable onClick) {
        TextView t = label(c, title, 16, main ? INK : PAPER, true);
        t.setMinHeight(dp(c, 52));
        t.setPadding(dp(c, 12), dp(c, 11), dp(c, 12), dp(c, 11));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x4488acbb),
                shape(c, main ? MINT : GLASS, 18, main ? 0 : 0x2649bdcf), null));
        t.setFocusable(true);
        t.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host,
                    android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
        t.setOnClickListener(v -> onClick.run());
        return t;
    }

    static void append(LinearLayout box, View item, int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(box.getContext(), margin);
        box.addView(item, lp);
    }

    private Ui() {}
}
