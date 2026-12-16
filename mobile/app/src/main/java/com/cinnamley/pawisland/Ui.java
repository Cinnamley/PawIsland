package com.cinnamley.pawisland;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.*;

final class Ui {
    static final String[] THEMES={"Sakura","Mint","Peach","Moon"};
    static final int BG = 0xff101215, PANEL = 0xff23272c, INK = 0xfff6f4f9,
            MUTED = 0xffa6aeb9, ACCENT = 0xffb5d7ff;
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
        b.setBackground(ripple(c,0,8));
        b.setClickable(true); b.setFocusable(true); b.setOnClickListener(v -> onClick.run()); return b;
    }
    static RippleDrawable ripple(Context c,int color,int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x28ffffff),surface(c,color,radius,0),surface(c,-1,radius,0));
    }
    static void rule(LinearLayout l) {
        View v=new View(l.getContext());v.setBackgroundColor(0x20ffffff);
        l.addView(v,-1,Math.max(1,dp(l.getContext(),.5f)));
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
