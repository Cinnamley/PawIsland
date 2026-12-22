package com.cinnamley.pawisland;

import android.graphics.*;
import android.view.View;

/** A strip can sample the shared frame but cannot paint outside its edge window. */
final class ScreenGlitch {
    private final Paint paint=new Paint(0);
    private final Rect dest=new Rect();
    private final int[] xy=new int[2];
    private final Point screen=new Point();
    void draw(Canvas c,View strip,GlitchMotion motion,int side,Bitmap frame){
        float power=motion.strength(side);
        if(frame==null||power<=0||strip.getDisplay()==null)return;
        strip.getDisplay().getRealSize(screen);
        strip.getLocationOnScreen(xy);
        dest.set(-xy[0],-xy[1],screen.x-xy[0],screen.y-xy[1]);
        int w=strip.getWidth(),h=strip.getHeight();
        int layers=3+(int)(power*5);
        c.save();
        c.clipRect(0,0,w,h);
        for(int i=0;i<layers;i++){
            int y=Math.round(h*(.06f+.87f*(i+.12f+.74f*motion.lane(side,i))/layers));
            int thick=Math.max(2,Math.round(Math.min(h*.019f,w*.52f)*(.32f+power)*(.4f+.6f*motion.lane(side,10+i))));
            int length=Math.round(w*(.64f+.36f*motion.lane(side,20+i)));
            int x=side==0?0:w-length;
            int shift=motion.offsetPx(side,i,w);
            // Move the complete strip as a unit, with one integer offset for every channel.
            c.save();
            c.clipRect(x,y,x+length,y+thick);
            c.translate(shift,0);
            c.drawBitmap(frame,null,dest,paint);
            c.restore();
        }
        c.restore();
    }
}
