package com.cinnamley.pawisland;

import android.graphics.*;

/** Fixed particle pool. Position depends on elapsed time, never the number of frames. */
final class Embers {
    private final float[] dx=new float[48],dy=new float[48],vx=new float[48],vy=new float[48];
    private long previous,changed;
    private int startA,startB,targetA,targetB;
    private static int mix(int a,int b,float t){
        return Color.rgb(Math.round(Color.red(a)*(1-t)+Color.red(b)*t),
            Math.round(Color.green(a)*(1-t)+Color.green(b)*t),
            Math.round(Color.blue(a)*(1-t)+Color.blue(b)*t));
    }
    private float fade(long now){return Math.min(1,(now-changed)/450f);}
    void palette(long colors,int fallbackA,int fallbackB,long now){
        int a=colors==0?fallbackA:(int)(colors>>>32),b=colors==0?fallbackB:(int)colors;
        if(a==targetA&&b==targetB)return;
        startA=targetA==0?a:mix(startA,targetA,fade(now));
        startB=targetB==0?b:mix(startB,targetB,fade(now));
        targetA=a;targetB=b;changed=now;
    }
    int primary(long now){return mix(startA,targetA,fade(now));}
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] seeds=new float[48*5];
    Embers(){
        java.util.Random rng=new java.util.Random(413);
        for(int i=0;i<seeds.length;i++)seeds[i]=rng.nextFloat();
        paint.setStrokeCap(Paint.Cap.ROUND);
    }
    void draw(Canvas c,int w,int h,long ms,float pan,SlashBeat.Hit hit,float drop){
        float dt=Math.min(.04f,Math.max(0,(ms-previous)*.001f));previous=ms;
        int first=primary(ms),second=mix(startB,targetB,fade(ms));
        float unit=Math.min(w,h)/390f;
        for(int i=0;i<seeds.length;i+=5){
            int life=1500+(int)(1800*seeds[i]);
            float t=((ms+(int)(life*seeds[i+1]))%life)/(float)life;
            float drift=(float)Math.sin(t*7+seeds[i]*10);
            float x=w*(seeds[i+2]+t*(.045f*drift+.035f*pan));
            float y=h*(1.01f-(.12f+.32f*seeds[i+3])*t*(1.34f-.34f*t));
            int j=i/5;
            float wind=(pan*.05f-dx[j])*14-6*vx[j];
            float lift=-dy[j]*13-5*vy[j]-drop*.95f;
            if(hit!=null){
                float head=Math.min(1,(ms-hit.time)/(hit.life*.42f));
                float u=x/w-(hit.reverse?1-head:head);
                float v=y/h-hit.center-hit.slope*(x/w-.5f);
                float force=Math.max(0,1-6*Math.abs(u)-9*Math.abs(v));
                wind+=(hit.reverse?-1:1)*force*9;
                lift-=force*7;
            }
            vx[j]+=wind*dt;vy[j]+=lift*dt;
            dx[j]+=vx[j]*dt;dy[j]+=vy[j]*dt;
            x+=dx[j]*w;y+=dy[j]*h;
            float radius=unit*(.6f+1.5f*seeds[i+4])*(1-.6f*t)*(1+.5f*drop);
            float a=Math.min(1,t*12)*(1-t);
            int hue=mix(first,second,seeds[i+4]);
            paint.setColor(hue);paint.setAlpha((int)(54*a));
            c.drawCircle(x,y,3.6f*radius,paint);
            paint.setColor(mix(hue,Color.WHITE,.18f));paint.setAlpha((int)(250*a));
            paint.setStrokeWidth(radius*1.35f);
            c.drawLine(x,y,x-drift*radius,y+radius*3.5f,paint);
            paint.setColor(mix(hue,Color.WHITE,.68f));paint.setAlpha((int)(255*a));
            c.drawCircle(x,y,radius*.86f,paint);
        }
    }
}
