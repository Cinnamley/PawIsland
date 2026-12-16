package com.cinnamley.pawisland;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.widget.SeekBar;

/** A wide touch area around a fine, rounded track. Keep SeekBar's accessibility actions. */
final class Timeline extends SeekBar {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float unit;
    private final int color;
    private boolean cancelled;
    Timeline(Context c,float scale,int accent){
        super(c);
        unit=scale;color=accent;
        setMax(1000);setPadding(0,0,0,0);setThumb(null);setBackground(null);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        setContentDescription("Tua nhạc");
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        cancelled=e.getActionMasked()==MotionEvent.ACTION_CANCEL;
        return super.onTouchEvent(e);
    }
    boolean cancelled(){return cancelled;}
    @Override protected void onDraw(Canvas c){
        float y=getHeight()*.5f,r=unit*(isPressed()?3.8f:2.5f);
        float x=r+(getWidth()-2*r)*getProgress()/getMax();
        p.setStrokeWidth(2*r);p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0x36ffffff);c.drawLine(r,y,getWidth()-r,y,p);
        p.setColor(color);c.drawLine(r,y,x,y,p);
        if(isEnabled()){
            p.setColor(0xfffafaff);c.drawCircle(x,y,unit*(isPressed()?8:4),p);
        }
    }
}
