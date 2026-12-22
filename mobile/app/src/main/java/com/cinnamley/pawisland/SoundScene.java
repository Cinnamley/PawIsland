package com.cinnamley.pawisland;

import android.graphics.*;

/** Canvas effects in the island's design coordinates. No offscreen blur or screen capture. */
final class SoundScene {
    static final String[] FILTERS={"Gốc","Cực quang","Nắng","Tinh vân"};
    private static final int[][] LIGHTS={
        {0,0},{0xff62f6c8,0xff8192ff},{0xffffbb67,0xffff7694},{0xffd6a0ff,0xff67ceff}
    };
    private static final float[][] TONES={
        null,
        {.91f,0,0,0,0, 0,1.02f,0,0,5, 0,0,1.03f,0,3, 0,0,0,1,0},
        {1.05f,0,0,0,6, 0,.97f,0,0,0, 0,0,.89f,0,1, 0,0,0,1,0},
        {.98f,0,0,0,4, 0,.93f,0,0,0, 0,0,1.05f,0,8, 0,0,0,1,0}
    };
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);

    final Wave2D wave=new Wave2D();
    private long palette;
    private int filter=-1,first,second,theme;

    float kick,bass,voice,air,side,light;
    boolean dance=true;
    private Shader glow;
    ColorFilter tone;
    static int primary(int choice,int accent){return choice==0?accent:LIGHTS[choice][0];}
    static int secondary(int choice,int accent){return choice==0?accent:LIGHTS[choice][1];}
    int first(){return first;}
    int second(){return second;}
    void configure(int choice,int accent){
        configure(choice,accent,0);
    }
    void configure(int choice,int accent,long colors){
        if(choice==filter&&theme==accent&&palette==colors)return;
        palette=colors;
        filter=choice;theme=accent;
        first=colors==0?primary(choice,accent):(int)(colors>>>32);
        second=colors==0?secondary(choice,accent):(int)colors;
        tone=choice==0?null:new ColorMatrixColorFilter(TONES[choice]);
        glow=new RadialGradient(0,0,1,first,first&0xffffff,Shader.TileMode.CLAMP);

    }
    private static float ease(float from,float to,float dt){
        return from+(to-from)*(1-(float)Math.exp(-dt*(to>from?31:7)));
    }

    void update(Rhythm.Frame frame,long now,float dt,float gain,boolean motion,int glow){

        if(!motion||frame!=null&&!frame.fresh(now))frame=null;
        wave.motion.update(frame,now,dt,gain);
        boolean live=frame!=null&&gain>0;
        light=live?Math.min(1,frame.light(now,gain)*glow*.01f):0;
        bass=live?ease(bass,Math.min(1,frame.bass*gain),dt):0;
        voice=live?ease(voice,Math.min(1,frame.middle*gain),dt):0;
        air=live?ease(air,Math.min(1,frame.high*gain),dt):0;
        kick=live?Math.min(1,frame.impulse(now)*gain):0;
        side=live?((frame.count&1)==0?1:-1):0;
    }
    private void light(Canvas c,float x,float y,float rx,float ry,int alpha){
        c.save();c.translate(x,y);c.scale(rx,ry);
        p.setShader(glow);p.setAlpha(alpha);c.drawCircle(0,0,1,p);p.setShader(null);
        p.setAlpha(255);c.restore();
    }
    void clockLight(Canvas c,float x,float y,float width,float height){
        if(light>0)light(c,x,y,width,height,(int)(light*103));
    }
    void sky(Canvas c,float width,float height,boolean stars,boolean compact){
        if(filter==0||light<=.002f)return;
        if(compact){
            light(c,width*.64f,height,72+light*12,28,(int)(light*52));
            return;
        }
        float horizon=height*.51f;
        light(c,88,horizon,156+18*light,130,(int)(light*78));
        if(!stars)return;
        // Small, stationary reflections in the album-side margin. No background loop.
        p.setColor(first);
        for(int i=0;i<7;i++){
            float x=10+(i*53%162),y=22+(i*37%156);
            p.setAlpha((int)(150*light*(1-i*.09f)));
            c.drawCircle(x,y,.65f+.4f*light,p);
        }
        p.setAlpha(255);
    }
    void vinyl(Canvas c){
        if(light<=.002f)return;
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(.7f+light*1.45f);
        p.setColor(first);p.setAlpha((int)(light*205));
        float span=18+light*66;
        c.drawArc(14,65,166,217,180-span/2,span,false,p);
        p.setColor(second);p.setAlpha((int)(light*178));
        c.drawArc(14,65,166,217,-span/2,span,false,p);
        p.setStyle(Paint.Style.FILL);p.setAlpha(255);
    }
}
