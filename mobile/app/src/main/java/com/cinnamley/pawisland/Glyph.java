package com.cinnamley.pawisland;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Shared line work for the floating window and settings, in a 24-unit box. */
final class Glyph extends Drawable {
    enum Mark { BACK, UP, DOWN, MORE, WORDS, CLOCK, RAIN, MIX, POWER, CAMERA, IMPORT, RESET, NOTE, PHONE, WAVE, PALETTE }
    private final Mark mark;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    Glyph(Mark mark,int color,int size){
        this.mark=mark;
        p.setColor(color);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.85f);
        setBounds(0,0,size,size);
    }
    private void line(Canvas c,float x,float y,float u,float v){c.drawLine(x,y,u,v,p);}
    @Override public void draw(Canvas c){
        Rect b=getBounds();c.save();c.translate(b.left,b.top);c.scale(b.width()/24f,b.height()/24f);
        switch(mark){
            case BACK:
                line(c,14,5,7,12);line(c,7,12,14,19);break;
            case UP:case DOWN:
                if(mark==Mark.DOWN)c.rotate(180,12,12);
                line(c,5,15,12,8);line(c,12,8,19,15);break;
            case MORE:
                p.setStyle(Paint.Style.FILL);
                for(int i=5;i<=19;i+=7)c.drawCircle(i,12,1.85f,p);break;
            case WORDS:
                line(c,3,6,21,6);line(c,3,12,17,12);line(c,3,18,12,18);break;
            case CLOCK:
                c.drawCircle(12,13.5f,8,p);line(c,12,13.5f,15,10);line(c,9,2,15,2);line(c,18,7,20,5);break;
            case RAIN:
                c.drawArc(2,4,22,23,180,180,false,p);line(c,2,13.5f,22,13.5f);
                line(c,7,17,6,19);line(c,12,17,10,21);line(c,17,17,16,19);break;
            case MIX:
                line(c,3,7,6,7);line(c,12,7,21,7);c.drawCircle(9,7,3,p);
                line(c,3,17,12,17);line(c,18,17,21,17);c.drawCircle(15,17,3,p);break;
            case POWER:
                c.drawArc(3,3,21,21,-55,290,false,p);line(c,12,2,12,11);break;
            case PHONE:
                c.drawRoundRect(5,2,19,22,3,3,p);line(c,10,18.7f,14,18.7f);break;
            case WAVE:
                for(int i=0;i<5;i++){
                    int h=new int[]{3,7,10,5,2}[i];line(c,4+i*4,12-h,4+i*4,12+h);
                }break;
            case PALETTE:
                c.drawCircle(12,12,9,p);p.setStyle(Paint.Style.FILL);
                c.drawCircle(8,10,1.6f,p);c.drawCircle(13,7.9f,1.6f,p);
                c.drawCircle(16.5f,12,1.6f,p);c.drawCircle(10.2f,15.8f,2.3f,p);break;
            case CAMERA:
                c.drawCircle(12,12,9,p);c.drawCircle(12,12,4,p);break;
            case IMPORT:
                line(c,12,2,12,15);line(c,7,10,12,15);line(c,12,15,17,10);
                line(c,3,15,3,20);line(c,3,20,21,20);line(c,21,20,21,15);break;
            case RESET:
                c.drawArc(3.5f,3.5f,20.5f,20.5f,215,285,false,p);
                line(c,4,3,4,9);line(c,4,9,10,9);break;
            case NOTE:
                line(c,9,17,9,6);line(c,9,6,20,3);line(c,20,3,20,14);
                c.drawOval(3,15,9,20,p);c.drawOval(14,12,20,17,p);break;
        }
        c.restore();
    }
    @Override public void setAlpha(int a){p.setAlpha(a);}
    @Override public void setColorFilter(ColorFilter filter){p.setColorFilter(filter);}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
