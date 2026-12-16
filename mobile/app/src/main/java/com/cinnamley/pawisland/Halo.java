package com.cinnamley.pawisland;

import android.graphics.*;

/** Layered strokes give the halo a soft edge without a per-frame bitmap or blur pass. */
final class Halo {
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix spin=new Matrix();
    private final Path outline=new Path(),trail=new Path();
    private final PathMeasure measure=new PathMeasure();
    private final float[] point=new float[2];
    private final RectF frame=new RectF();
    private SweepGradient sweep;
    private int a,b;
    private float clock,energy,level;
    private long touched=-2000;
    private float tx,ty;
    void touch(float x,float y,long now){tx=x;ty=y;touched=now;}
    void step(SoundScene s,float dt,int glow,boolean motion){
        if(sweep==null||a!=s.first()||b!=s.second()){
            a=s.first();b=s.second();
            sweep=new SweepGradient(0,0,new int[]{a,0xffefffff,b,a,b,a},new float[]{0,.09f,.28f,.51f,.76f,1});
        }
        if(motion)clock=(clock+dt*(.125f+.10f*s.voice+.14f*s.kick))%1;
        energy=.54f*s.kick+.28f*s.bass+.18f*s.air;
        level=glow*.01f;
    }
    private void colors(float x,float y){
        spin.setRotate(clock*360);spin.postTranslate(x,y);sweep.setLocalMatrix(spin);
        pen.setShader(sweep);pen.setStyle(Paint.Style.STROKE);pen.setStrokeCap(Paint.Cap.ROUND);
    }
    private void stroke(Canvas c,Path path,float width,float alpha){
        pen.setStrokeWidth(width);pen.setAlpha(Math.min(255,(int)(alpha*level)));
        c.drawPath(path,pen);
    }
    void border(Canvas c,float x,float y,float w,float h,float round,boolean compact){
        if(level<=0)return;
        colors(x+w/2,y+h/2);
        float pad=compact?1:1.55f;
        outline.rewind();
        frame.set(x+pad,y+pad,x+w-pad,y+h-pad);
        outline.addRoundRect(frame,round-pad,round-pad,Path.Direction.CW);
        float width=compact?.72f:1.2f;
        // Narrow layers near the luminous core, wide falloff around the rim.
        for(int i=8;i>=1;i--){
            float blur=width*(1.25f+i*i*(.24f+energy*.066f));
            stroke(c,outline,blur,(1.4f+energy*1.8f)*(9-i));
        }
        stroke(c,outline,width,(compact?101:44)+121*energy);
        measure.setPath(outline,false);
        float len=measure.getLength();
        for(int i=0;i<2;i++){
            float end=(clock+i*.5f)%1*len;
            float start=end-len*(.045f+.05f*energy);
            trail.rewind();
            if(start<0)measure.getSegment(len+start,len,trail,true);
            measure.getSegment(Math.max(0,start),end,trail,true);
            stroke(c,trail,width*3,36+55*energy);
            stroke(c,trail,width*1.3f,compact?174:68+100*energy);
            measure.getPosTan(end,point,null);
            pen.setStyle(Paint.Style.FILL);
            c.drawCircle(point[0],point[1],width*(1.2f+energy),pen);
            pen.setStyle(Paint.Style.STROKE);
        }
        pen.setShader(null);
    }
    void lens(Canvas c,CameraDock dock,float cx,float amount,SoundScene music,boolean mini,int backing){
        float cy=dock.cy,r=dock.radius+1.65f,half=r+(dock.wing-r)*amount;
        pen.setStyle(Paint.Style.FILL);pen.setColor(backing);
        c.drawRoundRect(cx-half,cy-r,cx+half,cy+r,r,r,pen);
        if(amount>.02f){
            border(c,cx-half,cy-r,2*half,2*r,r,true);
            pen.setStyle(Paint.Style.FILL);
            for(int i=0;i<6;i++){
                float x=r+2+(half-r-4)*i/5;
                float h=.8f+music.bars[i*4]*(r-3);
                pen.setColor(i<3?a:b);
                pen.setAlpha((int)(210*Math.max(0,Math.min(1,amount*2-1))));
                for(int sign=-1;sign<=1;sign+=2)
                    c.drawRoundRect(cx+sign*x-.7f,cy-h,cx+sign*x+.7f,cy+h,.7f,.7f,pen);
            }
        }
        pen.setColor(Color.BLACK);c.drawCircle(cx,cy,r-.3f,pen);
        if(level>0){
            colors(cx,cy);
            outline.rewind();outline.addCircle(cx,cy,r,Path.Direction.CW);
            for(int i=8;i>=1;i--)
                stroke(c,outline,1.5f+i*i*(.2f+.06f*energy),(2.6f+energy*3)*(9-i));
            stroke(c,outline,1.3f,218);
            pen.setStrokeWidth(1.5f);pen.setAlpha(Math.min(255,(int)(230*level)));
            c.drawArc(cx-r,cy-r,cx+r,cy+r,clock*720,49+energy*65,false,pen);
            pen.setShader(null);
        }else{
            pen.setStyle(Paint.Style.STROKE);pen.setColor(0x88596172);pen.setStrokeWidth(.8f);
            c.drawCircle(cx,cy,r,pen);
        }
        if(!mini||amount<.55f){
            pen.setStyle(Paint.Style.FILL);pen.setColor(backing);
            float y=dock.upper;
            c.drawRoundRect(cx-21,y-3,cx+21,y+16,10,10,pen);
            border(c,cx-21,y-3,42,19,10,true);
            chevron(c,cx,y+7,false);
        }
    }
    void chevron(Canvas c,float x,float y,boolean up){
        pen.setColor(0xffe5efff);pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(1.6f);
        pen.setStrokeCap(Paint.Cap.ROUND);
        float d=up?-2:2;
        c.drawLine(x-5,y-d,x,y+d,pen);c.drawLine(x,y+d,x+5,y-d,pen);
    }
    void sparks(Canvas c,long now){
        float life=(now-touched)/740f;
        if(life<0||life>=1)return;
        pen.setStyle(Paint.Style.FILL);
        for(int i=0;i<11;i++){
            float f=1-(1-life)*(1-life);
            double angle=(i*.62);
            float x=tx+(float)Math.cos(angle)*f*(23+i%4*5);
            float y=ty-(float)Math.sin(angle)*f*18-47*life+13*life*life;
            float r=(1-life)*(1.4f+i%3);
            pen.setColor(i%2==0?a:0xffffe5ea);pen.setAlpha((int)(240*(1-life)));
            c.drawOval(x-r*1.7f,y-r*.4f,x+r*1.7f,y+r*.4f,pen);
            c.drawOval(x-r*.4f,y-r*1.7f,x+r*.4f,y+r*1.7f,pen);
        }
    }
}
