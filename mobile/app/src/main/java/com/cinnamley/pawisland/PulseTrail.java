package com.cinnamley.pawisland;

import android.graphics.*;

/** Two tapered trails travel away from a bass hit inside each edge window. */
final class PulseTrail {
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private long start=-1000,last=-1;
    private float baseline,peak;
    void draw(Canvas c,int w,int h,float energy,long now,int tint){
        if(last<0||now-last>400)baseline=0;
        float rise=energy-baseline;
        baseline+=(energy-baseline)*(1-(float)Math.exp(-Math.max(1,Math.min(140,now-last))/110.));
        last=now;
        if(rise>.075f&&energy>.13f&&now-start>=200){
            start=now;peak=energy;
        }
        float t=(now-start)/560f;
        if(t>=1||t<0)return;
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
