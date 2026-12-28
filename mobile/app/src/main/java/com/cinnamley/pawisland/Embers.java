package com.cinnamley.pawisland;

import android.graphics.*;

/** Fixed particle pool. Position depends on elapsed time, never the number of frames. */
final class Embers {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] seeds=new float[48*5];
    Embers(){
        java.util.Random rng=new java.util.Random(413);
        for(int i=0;i<seeds.length;i++)seeds[i]=rng.nextFloat();
        paint.setStrokeCap(Paint.Cap.ROUND);
    }
    void draw(Canvas c,int w,int h,long ms,float pan){
        float unit=Math.min(w,h)/390f;
        for(int i=0;i<seeds.length;i+=5){
            int life=1500+(int)(1800*seeds[i]);
            float t=((ms+(int)(life*seeds[i+1]))%life)/(float)life;
            float drift=(float)Math.sin(t*7+seeds[i]*10);
            float x=w*(seeds[i+2]+t*(.045f*drift+.035f*pan));
            float y=h*(1.01f-(.12f+.32f*seeds[i+3])*t*(1.34f-.34f*t));
            float radius=unit*(.6f+1.5f*seeds[i+4])*(1-.6f*t);
            float a=Math.min(1,t*12)*(1-t);
            paint.setColor(0xffff5318);paint.setAlpha((int)(54*a));
            c.drawCircle(x,y,3.6f*radius,paint);
            paint.setColor(0xffff9935);paint.setAlpha((int)(250*a));
            paint.setStrokeWidth(radius*1.35f);
            c.drawLine(x,y,x-drift*radius,y+radius*3.5f,paint);
            paint.setColor(0xffffedac);paint.setAlpha((int)(255*a));
            c.drawCircle(x,y,radius*.86f,paint);
        }
    }
}
