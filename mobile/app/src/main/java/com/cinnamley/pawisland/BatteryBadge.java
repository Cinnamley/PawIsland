package com.cinnamley.pawisland;

import android.graphics.*;

final class BatteryBadge {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path bolt=new Path();
    private String text="";
    private int shown=-1;
    BatteryBadge(){
        p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        p.setTextAlign(Paint.Align.LEFT);
        bolt.moveTo(4,-6);bolt.lineTo(-2,1);bolt.lineTo(1,1);
        bolt.lineTo(-1,6);bolt.lineTo(6,-2);bolt.lineTo(3,-2);bolt.close();
    }
    void compact(Canvas c,DeviceState state,float x,float y,int accent){
        if(shown!=state.percent){shown=state.percent;text=shown+"%";}
        p.setStyle(Paint.Style.FILL);p.setTextSize(11);
        p.setColor(state.charging?0xff76f7be:shown<=15?0xffff868b:0xfff8fbff);
        c.drawText(text,x-p.measureText(text)*.5f,y+3.3f,p);
        p.setColor(accent);c.drawRoundRect(x-13,y+5.4f,x-13+26*shown/100f,y+6.5f,.5f,.5f,p);
    }
    void beats(Canvas c,float x,float y,float r,float left,float right,int first,int second){
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<2;i++){
            float level=i==0?left:right;
            if(level<.02f)continue;
            float span=142*level,dist=r+1.8f*level;
            p.setColor(i==0?first:second);
            p.setStrokeWidth(2.8f);p.setAlpha(Math.round(68*level));
            c.drawArc(x-dist,y-dist,x+dist,y+dist,(i==0?180:0)-span/2,span,false,p);
            p.setStrokeWidth(1.1f);p.setAlpha(Math.round(244*level));
            c.drawArc(x-dist,y-dist,x+dist,y+dist,(i==0?180:0)-span/2,span,false,p);
        }
    }
    void ring(Canvas c,DeviceState state,float x,float y,float r,int accent,long now,boolean animate){
        int color=state.charging||state.full?0xff76f7be:state.percent<=15?0xffff868b:accent;
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(1.1f);p.setColor(0x44ffffff);c.drawCircle(x,y,r,p);
        float sweep=3.6f*state.percent;
        p.setColor(color);c.drawArc(x-r,y-r,x+r,y+r,-90,sweep,false,p);
        if(animate&&state.charging){
            float phase=now%2200/2200f;
            p.setColor(0xe6ffffff);p.setStrokeWidth(1.7f);
            c.drawArc(x-r,y-r,x+r,y+r,-90+phase*360,15,false,p);
        }
    }
    void draw(Canvas c,DeviceState state,float x,float cy,float size,int color,long now,boolean animate){
        if(state.percent<0)return;
        if(shown!=state.percent){shown=state.percent;text=shown+"%";}
        int tint=state.charging||state.full?0xff76f7be:shown<=15?0xffff868b:color;
        c.save();c.translate(x,cy);c.scale(size,size);
        p.setStyle(Paint.Style.STROKE);p.setColor(tint);p.setStrokeWidth(1.35f);
        c.drawRoundRect(1,-6,23,6,3,3,p);
        p.setStyle(Paint.Style.FILL);c.drawRoundRect(24,-2.5f,26,2.5f,1,1,p);
        float fill=17*shown/100f;
        if(fill>0)c.drawRoundRect(3.5f,-3.6f,3.5f+fill,3.6f,1.5f,1.5f,p);
        if(state.charging){
            c.save();c.translate(30,0);
            if(animate)p.setAlpha(190+(int)(63*Math.cos(now*.004)));
            c.drawPath(bolt,p);c.restore();
        }
        p.setColor(0xfff8fbff);p.setTextSize(15);
        c.drawText(text,state.charging?39:31,5.3f,p);
        c.restore();
    }
}
