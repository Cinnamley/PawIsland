package com.cinnamley.pawisland;

import android.graphics.*;

/** Same pixel coordinates, timing and paints for the overlay and the scaled phone. */
final class EdgeRenderer {
    private final PulseTrail trail=new PulseTrail();
    private final VfxPainter painter=new VfxPainter();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader low,high;
    private int first,second;
    void colors(int a,int b){
        if(first==a&&second==b)return;
        first=a;second=b;
        low=new RadialGradient(0,0,1,a,a&0xffffff,Shader.TileMode.CLAMP);
        high=new RadialGradient(0,0,1,b,b&0xffffff,Shader.TileMode.CLAMP);
    }
    private void bloom(Canvas c,float y,float width,float length,Shader color,float alpha){
        c.save();c.translate(0,y);c.scale(width,length);
        paint.setShader(color);paint.setAlpha(Math.min(255,Math.round(alpha*255)));
        c.drawCircle(0,0,1,paint);
        c.restore();
    }
    boolean ready(){return low!=null;}
    void draw(Canvas c,int w,int h,Vfx config,long now,boolean right,float light,
              float mid,float air,float pan,boolean stereo,float charge,boolean trails,float sub,float direction){
        if(light>0){
            c.save();
            if(right){c.translate(w,0);c.scale(-1,1);}
            float center=h*(.57f-.12f*light);
            bloom(c,center,w*(.39f+.61f*light),h*(.36f+.33f*light),low,light);
            bloom(c,h-center,w*.79f,h*.41f,high,light*.68f);
            bloom(c,center,w*.23f,h*.52f,high,light);
            c.restore();
        }
        c.save();
        if(right){c.translate(w,0);c.scale(-1,1);}
        painter.edge(c,w,h,first,second,config,now,right,light,mid,air,
            pan,stereo,charge,sub,direction);
        c.restore();
        if(trails){
            c.save();
            if(right){c.translate(w,0);c.scale(-1,1);}
            trail.draw(c,w,h,light,now,second);c.restore();
        }
    }
}
