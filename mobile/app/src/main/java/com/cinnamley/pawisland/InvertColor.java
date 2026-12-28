package com.cinnamley.pawisland;

import android.graphics.*;

/** Solve a * source + (1-a) * background = 255 - background.
 * Black/white extremes saturate because the overlay must remain touch-through. */
final class InvertColor {
    static final float OPACITY=.79f;
    static final ColorMatrixColorFilter FILTER=filter(OPACITY);
    static ColorMatrixColorFilter filter(float opacity){
        float m=1-2/opacity,b=255/opacity;
        return new ColorMatrixColorFilter(new float[]{
            m,0,0,0,b, 0,m,0,0,b, 0,0,m,0,b, 0,0,0,1,0});
    }
    static Paint maskFill(){
        Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);
        p.setColorFilter(FILTER);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        return p;
    }
    private InvertColor(){}
}
