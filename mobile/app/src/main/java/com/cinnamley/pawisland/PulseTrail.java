package com.cinnamley.pawisland;

import android.graphics.*;

/** Two tapered trails travel away from a bass hit inside each edge window. */
final class PulseTrail {
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final BeatHistory beats=new BeatHistory();
    void draw(Canvas c,int w,int h,float energy,long now,int tint){
        beats.sample(now,energy);
        for(int k=beats.count-1;k>=0;k--){
            float t=(now-beats.times[k])/560f;
            if(t>=0&&t<1)drawHit(c,w,h,beats.levels[k],t,tint);
        }
    }
    private void drawHit(Canvas c,int w,int h,float peak,float t,int tint){
        float fade=peak*(1-t)*(1-t);
        pen.setStrokeCap(Paint.Cap.ROUND);
        for(int direction=-1;direction<=1;direction+=2){
            for(int i=0;i<14;i++){
                float u=t-i*.012f;
                if(u<0)break;
                float y=h*(.5f+direction*(.025f+.44f*u*(2-u)));
                float x=w*(.076f+.17f*(float)Math.sin(u*Math.PI));
                float a=(1-i/14f)*fade;
                pen.setColor(tint);pen.setAlpha((int)(95*a));
                c.drawCircle(x,y,w*(.09f+.11f*a),pen);
                pen.setColor(i<2?0xfff4ffff:tint);pen.setAlpha((int)(250*a));
                c.drawCircle(x,y,Math.max(1,w*.058f*(1-i/17f)),pen);
            }
        }
    }
}
