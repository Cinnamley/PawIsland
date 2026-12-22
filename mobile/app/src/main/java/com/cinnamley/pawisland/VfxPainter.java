package com.cinnamley.pawisland;

import android.graphics.*;

/** Contour light shares the low-frequency level of the corresponding speaker. */
final class VfxPainter {
    // A camera ring and a mini island can be present in the same display list.
    private final Bloom ring=new Bloom(),rim=new Bloom();
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path contour=new Path(),part=new Path(),beam=new Path();
    private final PathMeasure measure=new PathMeasure();
    private final WaterSurface water=new WaterSurface();
    private int cached;
    private Shader feather;
    private final Matrix matrix=new Matrix();
    private float pan;
    private long last=-1;
    private void ink(int color,float opacity,float width){
        pen.setShader(null);pen.setColor(color);pen.setAlpha(Math.round(255*Math.max(0,Math.min(1,opacity))));
        pen.setStyle(width>0?Paint.Style.STROKE:Paint.Style.FILL);pen.setStrokeWidth(width);
        pen.setStrokeCap(Paint.Cap.ROUND);
    }
    private void light(Canvas c,float y,float span,float width,int color,float power){
        if(power<=.003f||width<=0)return;
        if(feather==null||cached!=color){
            cached=color;feather=new RadialGradient(0,0,1,color,color&0xffffff,Shader.TileMode.CLAMP);
        }
        matrix.setScale(width,span);matrix.postTranslate(0,y);feather.setLocalMatrix(matrix);
        ink(color,power*.88f,0);pen.setShader(feather);c.drawRect(0,y-span,width,y+span,pen);
        float core=Math.max(1,width*.105f);
        beam.rewind();beam.moveTo(0,y-span*.82f);
        beam.quadTo(core*1.4f,y,0,y+span*.82f);beam.close();
        ink(0xffedffff,power,0);c.drawPath(beam,pen);
    }
    void edge(Canvas c,float w,float h,int a,int b,Vfx cfg,long now,boolean right,
              float bass,float mid,float high,float balance,boolean stereo,float charge){
        edge(c,w,h,a,b,cfg,now,right,bass,balance,stereo,charge,bass);
    }
    void edge(Canvas c,float w,float h,int a,int b,Vfx cfg,long now,boolean right,
              float bass,float balance,boolean stereo,float charge,float sub){
        float dt=last<0||now<last||now-last>300?1000:now-last;
        last=now;
        pan+=(balance-pan)*(1-(float)Math.exp(-dt*cfg.flow.speed/70));
        float drive=stereo?cfg.flow.value(bass):0;
        float center=.5f-.19f*pan*drive;
        light(c,h*center,h*(.115f+.27f*bass),w*Math.min(1,.22f+.52f*bass+.19f*drive*cfg.flow.width),
            right?b:a,bass);
        if(cfg.shock.on||cfg.bands.on||(!cfg.chevrons&&cfg.dust.on)){
            float broad=cfg.shock.value(sub),fine=cfg.bands.value(sub),drops=cfg.chevrons?0:cfg.dust.value(sub);
            Vfx.Effect main=cfg.shock.on?cfg.shock:cfg.bands.on?cfg.bands:cfg.dust;
            water.chevrons=cfg.chevrons;
            water.refraction=cfg.refraction;
            water.field.sensitivity=cfg.waterGain;
            water.field.advance(now,Math.max(broad,Math.max(fine*.68f,drops)),0,
                main.speed,drops,cfg.dust.width);
            if(water.field.energy>0){
                float depth=w*Math.min(.49f,(cfg.shock.on?.365f:.17f)*main.width);
                c.save();
                if(cfg.chevrons){
                    c.translate(w*.5f,h);c.rotate(-90);
                }else{
                    c.translate(depth,0);c.rotate(90);
                }
                water.draw(c,h,depth,a,b,(float)Math.sqrt(water.field.energy));
                if(!cfg.chevrons&&fine>0&&cfg.shock.on){
                    c.translate(0,depth*.37f);
                    c.scale(1,.38f*cfg.bands.width);
                    water.draw(c,h,depth,b,a,fine*.52f);
                }
                c.restore();
            }
        }else water.field.clear();
        if(charge>=0&&charge<1)
            light(c,h*(1.1f-1.32f*charge),h*.17f,w*.87f,0xff72e6bb,Math.min(1,(1-charge)*5));
    }
    private void section(Canvas c,float start,float stop,int tint,float alpha,float width){
        part.rewind();
        if(!measure.getSegment(Math.max(0,start),Math.min(stop,measure.getLength()),part,true))return;
        ink(tint,alpha*.21f,width*3.6f);c.drawPath(part,pen);
        ink(tint,alpha,width);c.drawPath(part,pen);
    }
    void aura(Canvas c,float x,float y,float w,float h,float radius,int a,int b,Vfx cfg,
              float left,float right,float balance,boolean stereo,long now){
        if(w<4||h<4||Math.max(left,right)<=.002f)return;
        if(!cfg.aura.on&&!(stereo&&cfg.flow.on))return;
        Bloom filter=w==h?ring:rim;
        float band=Math.min(h,Math.min(radius,h/2)+3);
        Canvas layer=filter.begin(c,cfg.bloom,x-8,y+h-band-8,w+16,band+16,3.6f);
        try{drawAura(layer,x,y,w,h,radius,a,b,cfg,left,right,balance,stereo);}
        finally{filter.end(c,layer);}
    }
    private void drawAura(Canvas c,float x,float y,float w,float h,float radius,int a,int b,Vfx cfg,
                          float left,float right,float balance,boolean stereo){
        float pad=Math.min(1.5f,h*.07f),r=Math.max(.1f,Math.min(radius,Math.min(w,h)/2)-pad);
        float l=x+pad,t=y+pad,end=x+w-pad,base=y+h-pad;
        contour.rewind();
        contour.arcTo(l,base-2*r,l+2*r,base,180,-90,true);
        contour.lineTo(end-r,base);
        contour.arcTo(end-2*r,base-2*r,end,base,90,-90,false);
        measure.setPath(contour,false);
        float len=measure.getLength();
        if(cfg.aura.on){
            float u=cfg.aura.value(left),v=cfg.aura.value(right);
            float size=Math.max(.62f,cfg.aura.width*1.42f);
            float span=.12f+.35f*Math.min(1,cfg.aura.speed);
            if(u>.005f)section(c,0,len*(.06f+span*u),a,u,size);
            if(v>.005f)section(c,len*(.94f-span*v),len,b,v,size);
        }
        float flow=stereo?cfg.flow.value(Math.max(left,right)):0;
        if(flow>.005f){
            float center=len*(.5f+.39f*balance),range=len*.075f*cfg.flow.width;
            section(c,center-range,center+range,balance<0?a:b,flow,2.3f);
            section(c,center-range*.36f,center+range*.36f,Color.WHITE,flow,1f);
        }
    }
}
