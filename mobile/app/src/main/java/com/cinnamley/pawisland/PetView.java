package com.cinnamley.pawisland;

import android.content.Context;
import android.graphics.*;
import android.view.View;

// Compact, native mobile mascot; independent of the desktop Canvas rig.
final class PetView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean dancing;
    private long happyUntil;
    PetView(Context c) {
        super(c); setContentDescription("Pet mèo mũ cá mập");
        setOnClickListener(v -> { happyUntil = android.os.SystemClock.uptimeMillis() + 1600; invalidate(); });
    }
    void setDancing(boolean value) { if (value != dancing) { dancing = value; invalidate(); } }
    private void oval(Canvas c, float x, float y, float w, float h, int color) {
        p.setColor(color); c.drawOval(x, y, x+w, y+h, p);
    }
    private void triangle(Canvas c, int color, float... a) {
        Path path = new Path(); path.moveTo(a[0], a[1]); path.lineTo(a[2], a[3]); path.lineTo(a[4], a[5]); path.close();
        p.setColor(color); c.drawPath(path, p);
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        long now = android.os.SystemClock.uptimeMillis();
        boolean happy = now < happyUntil;
        float scale = Math.min(getWidth(), getHeight()) / 64f;
        c.save(); c.translate((getWidth()-64*scale)/2, (getHeight()-64*scale)/2);
        c.scale(scale, scale);
        if (dancing || happy) c.translate(0, (float)Math.sin(now / 135.0)*2);
        oval(c, 4, 9, 56, 49, 0xff546c9e);
        triangle(c, 0xff546c9e, 14, 17, 23, 1, 37, 16);
        triangle(c, 0xff546c9e, 43, 20, 55, 8, 58, 31);
        oval(c, 11, 20, 42, 35, 0xfffbdfc5);
        triangle(c, 0xfffbdfc5, 16, 28, 17, 12, 29, 26);
        triangle(c, 0xfffbdfc5, 36, 26, 48, 12, 49, 29);
        oval(c, 20, 33, 5, happy ? 3 : 7, 0xff18223a);
        oval(c, 39, 33, 5, happy ? 3 : 7, 0xff18223a);
        oval(c, 15, 42, 8, 4, 0xffe7aeb1); oval(c, 41, 42, 8, 4, 0xffe7aeb1);
        oval(c, 30, 40, 4, 3, 0xff765c71);
        c.restore();
        if (happy || dancing) postInvalidateDelayed(60);
    }
}
