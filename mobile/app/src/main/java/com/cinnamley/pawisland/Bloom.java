package com.cinnamley.pawisland;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * Approximate a soft blur of the emitting paths before drawing their sharp cores.
 * Only light sources enter this pass. No offscreen screen-sized buffer or readback.
 */
final class Bloom {
    private final Paint glow=new Paint(Paint.ANTI_ALIAS_FLAG);
    Bloom(){
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeCap(Paint.Cap.ROUND);
        glow.setStrokeJoin(Paint.Join.ROUND);
    }

    static float response(Vfx.Effect fx,float light){
        if(fx==null||!fx.on||light<=0||fx.gain<=0)return 0;
        float gate=Math.max(.04f,.46f-.28f*fx.sense);
        float x=(Math.min(1,light)-gate)/(1-gate);
        if(x<=0)return 0;
        // Soft knee, continuous even when an attack crosses the threshold repeatedly.
        return Math.min(1.75f,fx.gain*x*x*(2-x));
    }

    void stroke(Canvas c,Path path,Vfx.Effect fx,int color,float light,float core,float radius){
        float power=response(fx,light);
        if(power<.01f)return;
        float spread=radius*fx.width;
        glow.setColor(color);
        // Wide, faint outer lobes first. All sizes are local to the emitter.
        pass(c,path,core+2*spread,15*power);
        pass(c,path,core+1.4f*spread,24*power);
        pass(c,path,core+.86f*spread,39*power);
        pass(c,path,core+.43f*spread,62*power);
    }
    private void pass(Canvas c,Path path,float width,float alpha){
        glow.setStrokeWidth(width);
        glow.setAlpha(Math.round(alpha));
        c.drawPath(path,glow);
    }
}
