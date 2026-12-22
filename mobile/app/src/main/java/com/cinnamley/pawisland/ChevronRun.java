package com.cinnamley.pawisland;

import android.graphics.*;

/** A separate, strictly forward sweep per attack. Local +x is the direction of travel. */
final class ChevronRun {
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path v=new Path();

    ChevronRun(){
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeJoin(Paint.Join.ROUND);
        ink.setStrokeCap(Paint.Cap.ROUND);
    }
    static float tip(float t,float span,float unit){
        float u=Math.max(0,Math.min(1,t));
        return -unit+(span+4.5f*unit)*u*(1.14f-.14f*u);
    }
    void draw(Canvas c,WaterField field,float span,float half,int first,int second,float opacity,
              Bloom halo,Vfx.Effect bloom){
        if(span<4||half<=0||opacity<=0)return;
        c.save();c.clipRect(0,-half,span,half);
        for(int j=field.hits.count-1;j>=0;j--){
            float t=field.travel(j);
            if(t<0||t>=1)continue;
            float power=field.hits.levels[j];
            float size=Math.min(span*.16f,half*(.55f+.19f*power));
            float head=tip(t,span,size);
            float fade=Math.min(1,Math.min(t*18,(1-t)*12));
            float stroke=Math.max(.84f,size*.26f);
            for(int n=2;n>=0;n--){
                float x=head-n*size*1.32f;
                float alpha=opacity*fade*(.72f+.28f*power)*(1-n*.20f);
                v.rewind();
                v.moveTo(x-size*.78f,-size);v.lineTo(x,0);v.lineTo(x-size*.78f,size);
                int tint=n==2?second:first;
                halo.stroke(c,v,bloom,tint,alpha,stroke,size*.65f);
                ink.setColor(tint);
                ink.setStrokeWidth(stroke*2.45f);ink.setAlpha(Math.round(43*alpha));
                c.drawPath(v,ink);
                ink.setStrokeWidth(stroke);ink.setAlpha(Math.round(255*alpha));c.drawPath(v,ink);
                if(n==0){
                    ink.setColor(Color.WHITE);ink.setStrokeWidth(stroke*.54f);
                    ink.setAlpha(Math.round(230*alpha));c.drawPath(v,ink);
                }
            }
        }
        c.restore();
    }
}
