package com.cinnamley.pawisland;

import android.graphics.*;

/** A short reflected streak, drawing only behind the advancing front. */
final class PulseTrail {
    private final BeatHistory hits=new BeatHistory();
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape=new Path();
    void draw(Canvas c,int w,int h,float energy,long now,int tint){
        hits.sample(now,energy);
        for(int i=0;i<hits.count;i++){
            float t=(now-hits.times[i])/480f;
            if(t>=1)break;
            float alpha=(1-t)*hits.levels[i];
            float travel=h*.48f*t*(1.35f-.35f*t);
            float tail=Math.min(travel,h*.09f);
            for(int sign=-1;sign<=1;sign+=2){
                float y=h*.5f+sign*travel,back=y-sign*tail;
                shape.rewind();shape.moveTo(0,back);
                shape.quadTo(w*.16f*alpha,y-sign*tail*.24f,0,y);shape.close();
                pen.setColor(tint);pen.setAlpha((int)(alpha*226));c.drawPath(shape,pen);
            }
        }
    }
}
