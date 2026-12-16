package com.cinnamley.pawisland;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.*;

final class Ui {
    static final int BG = 0xff090d19, PANEL = 0xff161d30, INK = 0xfff6f4f9,
            MUTED = 0xffa9b3ca, ACCENT = 0xffa9e9e1;
    static int dp(Context c, float n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }
    static GradientDrawable surface(Context c, int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(c, radius));
        if (stroke != 0) d.setStroke(dp(c, 1), stroke);
        return d;
    }
    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(android.view.Gravity.CENTER_VERTICAL); return l;
    }
    static TextView text(Context c, String value, int sp, int color, boolean bold) {
        TextView t = new TextView(c); t.setText(value); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }
    static TextView button(Context c, String label, Runnable onClick) {
        TextView b = text(c, label, 14, ACCENT, true); b.setGravity(android.view.Gravity.CENTER);
        b.setMinHeight(dp(c, 48)); b.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        b.setBackground(surface(c, 0xff24314a, 14, 0xff34415c));
        b.setClickable(true); b.setFocusable(true); b.setOnClickListener(v -> onClick.run()); return b;
    }
    static void gap(LinearLayout l, int size) {
        View v = new View(l.getContext());
        int n = dp(l.getContext(), size);
        l.addView(v, l.getOrientation() == LinearLayout.VERTICAL
                ? new LinearLayout.LayoutParams(1, n) : new LinearLayout.LayoutParams(n, 1));
    }
    static void fill(LinearLayout row, View v) {
        row.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
    }
}
