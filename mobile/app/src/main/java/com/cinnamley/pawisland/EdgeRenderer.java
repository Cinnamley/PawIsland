package com.cinnamley.pawisland;

import android.graphics.*;

/** One edge in local coordinates. The right side mirrors x only. */
final class EdgeRenderer {
    private final Bloom bloom=new Bloom();
    private final VfxPainter painter=new VfxPainter();
    private final PulseTrail trail=new PulseTrail();
    private int first,second;
    private boolean initialized;
    void colors(int a,int b){first=a;second=b;initialized=true;}
    boolean ready(){return initialized;}
    void draw(Canvas c,int w,int h,Vfx config,long now,boolean right,float light,
              float pan,boolean stereo,float charge,boolean trails,float sub){
        c.save();
        if(right){c.translate(w,0);c.scale(-1,1);}
        Canvas layer=bloom.begin(c,config.bloom,0,0,w,h,w*.135f);
        try{
            painter.edge(layer,w,h,first,second,config,now,right,light,pan,stereo,charge,sub);
            if(trails)trail.draw(layer,w,h,sub,now,second);
        }finally{bloom.end(c,layer);}
        c.restore();
    }
}
