package com.cinnamley.pawisland;

import android.graphics.*;

/** Draw in the local coordinate system of a single edge or the island. */
final class VfxPainter {
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path rim=new Path();
    private final Path lower=new Path();
    private final PathMeasure length=new PathMeasure();
    private final Path part=new Path();
    private final RectF rect=new RectF();
    private long last=-1;
    private final WaterSurface water=new WaterSurface();
    private float pan;
    private void color(int color,float alpha){
        pen.setColor(color);pen.setAlpha(Math.round(255*Math.max(0,Math.min(1,alpha))));
    }
    void edge(Canvas c,float w,float h,int a,int b,Vfx cfg,long now,boolean right,
              float bass,float mid,float high,float balance,boolean stereo,float charge){
        edge(c,w,h,a,b,cfg,now,right,bass,mid,high,balance,stereo,charge,bass,balance);
    }
    void edge(Canvas c,float w,float h,int a,int b,Vfx cfg,long now,boolean right,
              float bass,float mid,float high,float balance,boolean stereo,float charge,float sub,float direction){
        if(last<0||now<last||now-last>350)pan=balance;
        float dt=Math.max(0,Math.min(100,now-last));
        last=now;
        pan+=(balance-pan)*(1-(float)Math.exp(-dt*cfg.flow.speed/78));

        pen.setStyle(Paint.Style.FILL);

        if(stereo&&cfg.flow.on){
            float energy=cfg.flow.value(Math.max(bass,Math.max(mid,high)*.75f));
            float level=energy*(.64f+.36f*(right?pan:-pan));
            if(level>.005f){
                float cy=h*(.5f-.34f*pan);
                for(int i=5;i>=1;i--){
                    float rx=w*cfg.flow.width*(.043f+i*i*.021f);
                    float ry=h*(.038f+i*.019f);
                    color(i==1?Color.WHITE:right?b:a,level*(i==1?.91f:.47f/i));
                    c.drawOval(-rx,cy-ry,rx,cy+ry,pen);
                }
            }
        }
        if(cfg.shock.on||cfg.bands.on||cfg.dust.on){
            float hit=cfg.shock.value(sub),spray=cfg.dust.value(sub);
            float lows=Math.max(hit,Math.max(spray,cfg.bands.value(sub)*.65f));
            int active=(cfg.shock.on?1:0)+(cfg.bands.on?1:0)+(cfg.dust.on?1:0);
            float width=((cfg.shock.on?cfg.shock.width:0)+(cfg.bands.on?cfg.bands.width:0)
                +(cfg.dust.on?cfg.dust.width:0))/active;
            float speed=((cfg.shock.on?cfg.shock.speed:0)+(cfg.bands.on?cfg.bands.speed:0)
                +(cfg.dust.on?cfg.dust.speed:0))/active;
            water.refraction=cfg.refraction;
            water.field.sensitivity=cfg.waterGain;
            water.field.advance(now,lows,stereo?direction:0,speed,spray,cfg.dust.width);
            float depth=w*Math.min(.49f,.445f*width);
            c.save();c.translate(depth,0);c.rotate(90);
            water.draw(c,h,depth,a,b,(float)Math.sqrt(water.field.energy));
            c.restore();
        }else if(water.field.energy>0)water.field.clear();
        if(charge>=0&&charge<1){
            float y=h*(1.1f-1.32f*charge);
            for(int i=6;i>=1;i--){
                float width=w*(.046f+i*i*.014f);
                color(i==1?0xffd5fff1:0xff62f6bd,(i==1?.92f:.67f/i)*Math.min(1,(1-charge)*6));
                c.drawOval(-width,y-h*.042f,width,y+h*(.16f+i*.019f),pen);
            }
        }
    }
    void aura(Canvas c,float x,float y,float w,float h,float radius,int a,int b,Vfx cfg,
              float left,float right,float balance,boolean stereo,long now){
        float level=cfg.aura.value(Math.max(left,right));
        float flow=stereo?cfg.flow.value(Math.max(left,right)):0;
        if(level+flow<=.005f||w<4||h<4)return;
        float pad=Math.min(1.4f,h*.05f);
        rect.set(x+pad,y+pad,x+w-pad,y+h-pad);
        rim.rewind();rim.addRoundRect(rect,radius-pad,radius-pad,Path.Direction.CW);
        pen.setStrokeCap(Paint.Cap.ROUND);pen.setStyle(Paint.Style.STROKE);
        if(level>0){
            float pulse=.89f+.11f*(float)Math.sin(now*.009*cfg.aura.speed);
            for(int i=4;i>0;i--){
                pen.setStrokeWidth(Math.max(.6f,cfg.aura.width*(.52f+i*i*.68f*level*pulse)));
                color(left>=right?a:b,level*(i==1?.84f:.26f/i));
                c.drawPath(rim,pen);
            }
        }
        if(flow>0){
            // The luminous point follows the real stereo image along the bottom contour.
            float r=radius-pad;
            lower.rewind();
            lower.arcTo(rect.left,rect.bottom-2*r,rect.left+2*r,rect.bottom,180,-90,true);
            lower.lineTo(rect.right-r,rect.bottom);
            lower.arcTo(rect.right-2*r,rect.bottom-2*r,rect.right,rect.bottom,90,-90,false);
            length.setPath(lower,false);
            float len=length.getLength(),center=len*(.5f+.36f*balance);
            float half=len*.09f*cfg.flow.width;
            part.rewind();length.getSegment(center-half,center+half,part,true);
            pen.setStrokeWidth(4*cfg.flow.width);color(balance<0?a:b,.58f*flow);c.drawPath(part,pen);
            pen.setStrokeWidth(1.25f);color(Color.WHITE,flow);c.drawPath(part,pen);
        }
        pen.setStyle(Paint.Style.FILL);
    }
}
