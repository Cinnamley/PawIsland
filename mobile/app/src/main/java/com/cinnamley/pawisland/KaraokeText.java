package com.cinnamley.pawisland;

import android.content.Context;
import android.graphics.*;
import android.text.Layout;
import android.text.TextPaint;
import android.widget.TextView;

/** A single accessible line. Keep the sung word in view even for long captions. */
final class KaraokeText extends TextView {
    private final Matrix shift=new Matrix();
    private final LinearGradient ink;
    private final boolean centered;
    private float progress=-1;
    KaraokeText(Context context,int color,float feather,boolean centered){
        super(context);
        this.centered=centered;
        ink=new LinearGradient(-feather,0,feather,0,color,0xff99a2ba,Shader.TileMode.CLAMP);
    }
    void highlight(Lrc.Line line,long position){
        float next=line==null?-1:line.progress(position);
        if(next!=progress){progress=next;invalidate();}
    }
    @Override protected void onDraw(Canvas c){
        Layout layout=getLayout();
        int len=length();
        if(layout==null||len==0)return;
        TextPaint paint=getPaint();
        paint.setColor(getCurrentTextColor());
        int width=getWidth()-getPaddingLeft()-getPaddingRight();
        float span=layout.getLineWidth(0),left=layout.getLineLeft(0);
        float x=0;
        if(progress>=0){
            int at=Math.min(len,(int)progress);
            x=layout.getPrimaryHorizontal(at);
            if(at<len)x+=(layout.getPrimaryHorizontal(at+1)-x)*(progress-at);
            shift.setScale(layout.getParagraphDirection(0),1);
            shift.postTranslate(x,0);ink.setLocalMatrix(shift);paint.setShader(ink);
        }
        float origin=span<width&&centered?(width-span)*.5f:0;
        if(span>width)origin=-Math.min(span-width,Math.max(0,x-left-width*.53f));
        c.save();
        c.translate(getPaddingLeft()+getScrollX(),getScrollY());
        c.clipRect(0,0,width,getHeight());
        c.translate(origin-left,(getHeight()-layout.getHeight())*.5f);
        layout.draw(c);c.restore();
        paint.setShader(null);
    }
}
