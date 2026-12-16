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
    private final Path ribbon=new Path();
    final float[] bars=new float[24];
    private int filter=-1,first,second,theme;
    private float t;
    float kick,bass,voice,air,side;
    private Shader glow,veil;
    ColorFilter tone;
    static int primary(int choice,int accent){return choice==0?accent:LIGHTS[choice][0];}
    static int secondary(int choice,int accent){return choice==0?accent:LIGHTS[choice][1];}
    int first(){return first;}
    int second(){return second;}
    void configure(int choice,int accent){
        if(choice==filter&&theme==accent)return;
        filter=choice;theme=accent;
        first=primary(choice,accent);
        second=secondary(choice,accent);
        tone=choice==0?null:new ColorMatrixColorFilter(TONES[choice]);
        glow=new RadialGradient(0,0,1,first,first&0xffffff,Shader.TileMode.CLAMP);
        veil=new LinearGradient(0,0,0,130,second,second&0xffffff,Shader.TileMode.CLAMP);
    }
    private static float ease(float from,float to,float dt){
        return from+(to-from)*(1-(float)Math.exp(-dt*(to>from?31:7)));
    }
    private static float sin(float x){return (float)Math.sin(x);}
    void update(Rhythm.Frame frame,long now,float dt,float gain,boolean motion){
        if(motion)t=(t+dt)%6283.185f;
        for(int i=0;i<bars.length;i++)
            bars[i]=motion?ease(bars[i],frame==null?0:frame.levels[i]/100f,dt):0;
        boolean live=motion&&frame!=null&&gain>0;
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
    void sky(Canvas c,float width,float height,boolean stars,boolean compact){
        if(compact){
            if(filter!=0||kick>0)light(c,207,23,92+kick*30,44,22+(int)(kick*55));
            return;
        }
        if(filter==0)return;
        light(c,70+sin(.5f*t)*27,96,168+kick*20,164,48+(int)(voice*42));
        if(filter==1){
            for(int i=0;i<2;i++){
                float y=77+24*i+9*sin(t*.9f+i),rise=25+voice*33;
                ribbon.rewind();ribbon.moveTo(0,y);
                ribbon.cubicTo(92,y-rise,128,y+rise,260,y-33*sin(t*.6f+i));
                ribbon.quadTo(350,y-34,width,y+12);
                ribbon.lineTo(width,0);ribbon.lineTo(0,0);ribbon.close();
                p.setShader(veil);p.setAlpha(37+i*12);c.drawPath(ribbon,p);p.setShader(null);
            }
        }else if(filter==2){
            light(c,111+sin(t*.35f)*15,height-20,216,160,71+(int)(bass*38));
        }else{
            light(c,width-52,27,205,128,56+(int)(air*44));
        }
        if(!stars)return;
        for(int i=0;i<27;i++){
            float phase=t*(.043f+.012f*(i%3))+i*.721f;
            phase-=(float)Math.floor(phase);
            float x=(i*137+29)%((int)width)+sin(phase*6.28f+i)*9;
            float y=height*(1-phase);
            float size=(.62f+.28f*(i%4))*(1+air*.9f);
            p.setColor(i%2==0?first:second);
            p.setAlpha((int)((80+air*90)*sin(phase*3.14159f)));
            if(filter==3&&i%3==0){
                c.drawOval(x-size*2,y-size*.4f,x+size*2,y+size*.4f,p);
                c.drawOval(x-size*.4f,y-size*2,x+size*.4f,y+size*2,p);
            }else c.drawCircle(x,y,size,p);
        }
    }
    void vinyl(Canvas c){
        if(voice+kick+air+bass<.015f)return;
        light(c,90,141,109+kick*16,109+kick*16,(int)(100+kick*120));
        c.save();c.translate(90,141);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(2.1f);
        for(int i=0;i<48;i++){
            float energy=bars[i<24?i:47-i];
            p.setColor(i<12||i>=36?first:second);
            p.setAlpha((int)(60+energy*128+kick*54));
            c.drawLine(0,-76,0,-77-energy*4-kick*3,p);
            c.rotate(7.5f);
        }
        c.restore();
    }
}
