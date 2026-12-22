package com.cinnamley.pawisland;

import android.graphics.*;
import android.text.*;

/** Typography is measured when the line or viewport changes. Only the highlight moves per frame. */
final class DockScore {
    private final TextPaint face=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint note=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Rect crop=new Rect();
    private final RectF cover=new RectF();
    private final Path clip=new Path();
    private final Matrix shift=new Matrix();
    private final LinearGradient ink=new LinearGradient(-4,0,4,0,0xffffffff,0xff9eaabd,Shader.TileMode.CLAMP);
    private final LinearGradient shade=new LinearGradient(0,0,0,95,new int[]{0x00050910,0xcb050910,0xde050910,0x00050910},
        new float[]{0,.29f,.72f,1},Shader.TileMode.CLAMP);
    private StaticLayout layout;
    private String old="",oldNote="";
    private CharSequence detail="";
    private int oldWidth;
    private float oldSize;
    private boolean oldCover,oldTimed;
    private long changed;
    DockScore(){
        face.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        note.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
        face.setShadowLayer(1.15f,0,1,0xdd000000);note.setShadowLayer(1,0,1,0xde000000);
        note.setTextSize(12.5f);note.setColor(0xffc2ccdc);
        p.setStrokeCap(Paint.Cap.ROUND);
    }
    void draw(Canvas c,float width,float bottom,long now,String words,String next,Bitmap art,
              float sung,float progress,int accent,int size,int lift,boolean animate){
        if(words.isEmpty()||width<80)return;
        boolean photo=art!=null&&!art.isRecycled()&&width>=185;
        int area=Math.max(36,(int)Math.min(440,width-40-(photo?52:0)));
        if(!words.equals(old)||!next.equals(oldNote)||area!=oldWidth||size!=oldSize||photo!=oldCover||oldTimed!=(sung>=0)){
            if(!words.equals(old))changed=now;
            old=words;oldNote=next;oldWidth=area;oldSize=size;oldCover=photo;
            face.setTextSize(size);
            boolean timed=oldTimed=sung>=0;
            CharSequence display=timed?words:TextUtils.ellipsize(words,face,area,TextUtils.TruncateAt.END);
            int lineWidth=Math.max(area,(int)Math.ceil(face.measureText(display,0,display.length()))+4);
            layout=StaticLayout.Builder.obtain(display,0,display.length(),face,lineWidth)
                .setIncludePad(false).setMaxLines(1).setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE).build();
            detail=TextUtils.ellipsize(next,note,area,TextUtils.TruncateAt.END);
        }
        float u=animate?Math.max(0,1-(now-changed)/160f):0;
        float block=photo?Math.min(area,Math.max(layout.getLineWidth(0),note.measureText(detail,0,detail.length())))+52:area;
        float start=(width-block)*.5f;
        c.save();c.translate(0,bottom-lift-101);
        p.setShader(shade);p.setAlpha(255);c.drawRect(0,0,width,95,p);p.setShader(null);
        if(photo){
            int side=Math.min(art.getWidth(),art.getHeight());
            int x=(art.getWidth()-side)/2,y=(art.getHeight()-side)/2;
            crop.set(x,y,x+side,y+side);cover.set(start,26,start+41,67);
            clip.rewind();clip.addRoundRect(cover,6,6,Path.Direction.CW);
            c.save();c.clipPath(clip);c.drawBitmap(art,crop,cover,p);c.restore();start+=52;
        }
        float left=layout.getLineLeft(0),span=layout.getLineWidth(0);
        float x=photo?0:Math.max(0,(area-span)*.5f);
        face.setShader(null);face.setColor(Color.WHITE);
        if(sung>=0){
            int len=layout.getText().length(),index=Math.min(len,(int)sung);
            float cursor=layout.getPrimaryHorizontal(index);
            if(index<len)cursor+=(layout.getPrimaryHorizontal(index+1)-cursor)*(sung-index);
            shift.setScale(layout.getParagraphDirection(0),1);shift.postTranslate(cursor,0);
            ink.setLocalMatrix(shift);face.setShader(ink);
            if(span>area)x=-Math.min(span-area,Math.max(0,cursor-left-area*.56f));
        }
        face.setAlpha(255-(int)(95*u));
        c.save();c.clipRect(start,14,start+area,68);
        c.translate(start+x-left,(detail.length()==0?46:36)-layout.getHeight()*.5f+4*u*u);
        layout.draw(c);c.restore();face.setShader(null);
        if(detail.length()>0){
            note.setTextAlign(photo?Paint.Align.LEFT:Paint.Align.CENTER);
            c.drawText(detail,0,detail.length(),photo?start:width*.5f,62,note);
        }
        if(progress>=0){
            float half=Math.min(86,width*.28f),center=width*.5f,tip=center-half+2*half*Math.min(1,progress);
            p.setStrokeWidth(1.25f);p.setColor(0x60ffffff);c.drawLine(center-half,73,center+half,73,p);
            p.setColor(accent);c.drawLine(center-half,73,tip,73,p);
            p.setColor(Color.WHITE);c.drawCircle(tip,73,1.65f,p);
        }
        c.restore();
    }
}
