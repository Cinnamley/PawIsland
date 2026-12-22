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
        energy=s.light;
        if(motion)clock=(clock+dt*.48f*energy)%1;
        level=glow*.01f;
    }
    private void colors(float x,float y){
        spin.setRotate(clock*360);spin.postTranslate(x,y);sweep.setLocalMatrix(spin);
        pen.setShader(sweep);pen.setStyle(Paint.Style.STROKE);pen.setStrokeCap(Paint.Cap.ROUND);
    }
    private void stroke(Canvas c,Path path,float width,float alpha){
        pen.setStrokeWidth(width);pen.setAlpha(Math.min(255,(int)alpha));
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
        if(energy>0)for(int i=5;i>=1;i--){
            float blur=width*(1.4f+i*i*(.31f+energy*.36f));
            stroke(c,outline,blur,energy*(6-i)*5.5f);
        }
        stroke(c,outline,width,(compact?48:30)*level+181*energy);
        if(energy<=.01f){pen.setShader(null);return;}
        measure.setPath(outline,false);
        float len=measure.getLength();
        for(int i=0;i<2;i++){
            float end=(clock+i*.5f)%1*len;
            float start=end-len*(.045f+.05f*energy);
            trail.rewind();
            if(start<0)measure.getSegment(len+start,len,trail,true);
            measure.getSegment(Math.max(0,start),end,trail,true);
            stroke(c,trail,width*3,100*energy);
            stroke(c,trail,width*1.3f,224*energy);
            measure.getPosTan(end,point,null);
            pen.setStyle(Paint.Style.FILL);
            c.drawCircle(point[0],point[1],width*(1.2f+energy),pen);
            pen.setStyle(Paint.Style.STROKE);
        }
        pen.setShader(null);
    }
    void lens(Canvas c,CameraDock dock,float cx,float amount,SoundScene music,boolean mini,int backing){
        float cy=dock.cy,r=dock.radius+1.65f;
        float rest=music.wave.motion.level>0?Math.min(26,dock.wing):r;
        float half=rest+(dock.wing-rest)*amount;
        pen.setStyle(Paint.Style.FILL);pen.setColor(backing);
        c.drawRoundRect(cx-half,cy-r,cx+half,cy+r,r,r,pen);
        // The cutout stays clear. Mirror the same contour on both sides.
        if(half>r+1){
            border(c,cx-half,cy-r,2*half,2*r,r,true);
            float span=half-r-4;
            if(span>=4){
                c.save();c.translate(cx,cy);
                music.wave.draw(c,r+1.5f,0,span,r*.70f,music);
                c.scale(-1,1);
                music.wave.draw(c,r+1.5f,0,span,r*.70f,music);
                c.restore();
            }
        }
        if(level>0){
            colors(cx,cy);
            outline.rewind();outline.addCircle(cx,cy,r,Path.Direction.CW);
            if(energy>0)for(int i=5;i>=1;i--)
                stroke(c,outline,1.2f+i*i*(.22f+.37f*energy),energy*7*(6-i));
            stroke(c,outline,.9f+.65f*energy,78*level+158*energy);
            pen.setStrokeWidth(1.5f);pen.setAlpha(Math.min(255,(int)(248*energy)));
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
    // Call after the handle, mini panel and touch effects. Their outer strokes
    // reach back into the bottom of the cutout, particularly on a loud kick.
    void maskLens(Canvas c,CameraDock dock,float cx){
        pen.setShader(null);pen.setStyle(Paint.Style.FILL);pen.setColor(Color.BLACK);
        c.drawCircle(cx,dock.cy,dock.radius+.75f,pen);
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
