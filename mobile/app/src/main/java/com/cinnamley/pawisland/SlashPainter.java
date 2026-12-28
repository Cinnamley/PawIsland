package com.cinnamley.pawisland;

import android.graphics.*;

/** Paint after Bloom so the negative cannot bleed beyond the two tapered cuts. */
final class SlashPainter {
    private final Path mask=new Path();
    private final RectF target=new RectF();
    private final Paint negative=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final int[] location=new int[2];
    SlashPainter(){
        negative.setColorFilter(new ColorMatrixColorFilter(new float[]{
            -1,0,0,0,255, 0,-1,0,0,255, 0,0,-1,0,255, 0,0,0,1,0
        }));
    }
    void draw(EdgeLights.Strip view,Canvas canvas,SlashCapture.Frame frame,long now){
        if(frame==null)return;
        Bitmap pixels=view.right?frame.right:frame.left;
        if(pixels==null)return;
        view.getLocationOnScreen(location);
        float x=(view.right?frame.screenWidth-frame.span:0)-location[0];
        target.set(x,-location[1],x+frame.span,frame.screenHeight-location[1]);
        paint(canvas,pixels,target,view.getWidth(),view.getHeight(),view.right,
            frame.hit,(now-frame.start)/(float)SlashBeat.LIFE);
    }
    void paint(Canvas c,Bitmap pixels,RectF bounds,int w,int h,boolean right,SlashBeat.Hit hit,float t){
        float strength=right?hit.right:hit.left;
        if(t<0||t>=1||strength<=0)return;
        float direction=hit.upward?-1:1;
        float center=h*(hit.center+direction*(t-.35f)*.12f);
        float length=Math.min(h*.36f,w*(3.2f+strength*3));
        float reach=w*(.68f+.32f*strength)*(1-(float)Math.pow(1-Math.min(1,t*4+.24f),3));
        float width=w*(.17f+.19f*strength)*(1-t*t);
        mask.rewind();
        cut(right,w,center,reach,direction*length,width);
        cut(right,w,center-direction*length*.25f,reach*.64f,direction*length*.78f,width*.32f);
        negative.setAlpha(Math.round(255*Math.min(1,(1-t)*1.65f)));
        int save=c.save();
        c.clipPath(mask);
        c.drawBitmap(pixels,null,bounds,negative);
        c.restoreToCount(save);
    }
    private void cut(boolean right,int w,float y,float reach,float length,float width){
        float edge=right?w:0,dx=right?-1:1;
        mask.moveTo(edge,y-length*.5f);
        mask.lineTo(edge+dx*reach,y+length*.5f);
        mask.lineTo(edge+dx*(reach*.36f-width),y-length*.14f);
        mask.close();
    }
}
