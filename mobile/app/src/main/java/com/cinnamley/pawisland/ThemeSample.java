package com.cinnamley.pawisland;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Show the actual sky, moon and ridge that will appear behind the pet. */
final class ThemeSample extends Drawable {
    private final NightSky sky=new NightSky();
    private final int[] colors;
    private final Path mask=new Path();
    private final Paint rim=new Paint(Paint.ANTI_ALIAS_FLAG);
    ThemeSample(Context c,int index){
        colors=NightSky.COLORS[index];
        int r=Ui.dp(c,19);
        setBounds(0,0,r*2,r*2);
        mask.addCircle(72,119,72,Path.Direction.CW);
        rim.setStyle(Paint.Style.STROKE);rim.setStrokeWidth(3);rim.setColor(0x70ffffff);
    }
    @Override public void draw(Canvas c){
        Rect b=getBounds();c.save();c.translate(b.left,b.top);
        c.scale(b.width()/144f,b.height()/144f);c.translate(0,-47);
        c.clipPath(mask);sky.draw(c,colors,true,266);
        c.drawCircle(72,119,71,rim);c.restore();
    }
    @Override public void setAlpha(int alpha){rim.setAlpha(alpha);}
    @Override public void setColorFilter(ColorFilter filter){rim.setColorFilter(filter);}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
