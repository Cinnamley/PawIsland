package com.cinnamley.pawisland;
import android.graphics.*;

/** Two tapered horizontal cuts. Only the moving cut reveals inverted pixels. */
final class SlashPainter {
    private final Path mask=new Path();
    private final Matrix tilt=new Matrix();
    private final RectF band=new RectF();
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint rim=new Paint(Paint.ANTI_ALIAS_FLAG);
    SlashPainter(){
        ink.setColorFilter(InvertColor.FILTER);
    }
    void draw(Canvas c,SlashCapture.Frame f,int w,int h,long now){
        if(f==null)return;
        band.set(0,f.top*h,w,f.bottom*h);
        paint(c,f.pixels,band,w,h,f.hit,(now-f.start)/(float)f.hit.life);
    }
    void coverage(Canvas c){c.drawPath(mask,inkMask);}
    private final Paint inkMask=new Paint();
    void paint(Canvas c,Bitmap image,RectF bounds,int w,int h,SlashBeat.Hit hit,float t){
        if(t<0||t>=1)return;
        float y=h*hit.center,dy=Math.min(h*.022f,w*.034f);
        float head=w*Math.min(1,t*2.4f),tail=w*Math.max(0,(t-.42f)/.58f);
        float dir=hit.reverse?-1:1;
        if(hit.reverse){head=w-head;tail=w-tail;}
        float mid=tail+(head-tail)*.56f;
        mask.rewind();mask.moveTo(tail,y+dy*.65f);
        mask.lineTo(mid,y-dy*.86f);mask.lineTo(head,y-dy*.68f);
        mask.lineTo(mid,y+dy*.53f);mask.close();
        mask.moveTo(tail,y+dy*1.38f);mask.lineTo(mid,y+dy*.72f);
        mask.lineTo(head,y+dy*.27f);mask.lineTo(mid,y+dy*1.12f);mask.close();
        float slope=hit.slope*h/w;
        if(slope!=0){
            mask.moveTo(tail,y-dy*1.7f);mask.lineTo(mid,y-dy*1.55f);
            mask.lineTo(head,y-dy*1.2f);mask.lineTo(mid,y-dy*1.23f);mask.close();
            tilt.setSkew(0,slope,w*.5f,y);mask.transform(tilt);
        }
        int save=c.save();
        c.clipPath(mask);
        ink.setAlpha((int)(255*Math.min(1,(1-t)*2)));
        c.drawBitmap(image,null,bounds,ink);
        c.restoreToCount(save);
        rim.setColor(0xffffdda2);rim.setAlpha((int)(200*(1-t)));
        rim.setStrokeWidth(Math.max(1,dy*.065f));
        c.drawLine(mid,y-dy*.86f+slope*(mid-w*.5f),head+dir*dy*.15f,y-dy*.68f+slope*(head-w*.5f),rim);
    }
}
