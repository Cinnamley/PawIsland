package com.cinnamley.pawisland;

import android.graphics.*;

final class StageStats {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private long start;
    private int frames;
    private String label="";
    void draw(Canvas c,int w,int h,long now,int bpm,long delay,float l,float r,float drop){
        if(start==0||now-start>1500){start=now;frames=0;label="";}
        frames++;
        if(now-start>=500){
            int fps=Math.round(frames*1000f/(now-start));
            label=fps+" FPS   "+bpm+" BPM   "+(delay<0?"–":delay)+" ms   L "+Math.round(l*100)+"  R "+Math.round(r*100);
            start=now;frames=0;
        }
        if(label.isEmpty())return;
        float s=Math.min(w,h)/32f;
        paint.setTypeface(Typeface.MONOSPACE);
        paint.setTextSize(s);
        float length=paint.measureText(label),x=(w-length)*.5f,y=h*.145f;
        paint.setColor(0xe61a1927);
        c.drawRoundRect(x-s,y-s*1.38f,x+length+s,y+s*.6f,s,s,paint);
        paint.setColor(drop>.15f?0xffffba60:0xffa2fff0);
        c.drawText(label,x,y,paint);
    }
}
