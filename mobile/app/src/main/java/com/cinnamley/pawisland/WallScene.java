package com.cinnamley.pawisland;

import android.graphics.*;
import android.text.*;
import java.nio.*;
import java.util.ArrayList;

/** Android shapes the script once. Rust composes every frame using the player clock. */
final class WallScene {

    private static native void frame(ByteBuffer input,ByteBuffer output,int count,float time,float duration,float bass);
    private final ArrayList<Rect> boxes=new ArrayList<>();
    private final ByteBuffer input,output;
    private final Bitmap mask;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint glow=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap background;
    private final RectF bounds=new RectF(),rect=new RectF();
    private final Paint fill=InvertColor.maskFill();
    private final float duration;
    private final int width,height,accent,style;
    private final boolean chorus;
    private final Matrix local=new Matrix(),perspective=new Matrix();
    private final Camera camera=new Camera();
    private boolean depth,exitFx;
    private float drop,cut;
    private int splitDir;
    private final Rect shard=new Rect();
    private final RectF target=new RectF();
    private static ByteBuffer buffer(int count){
        return ByteBuffer.allocateDirect(32*count).order(ByteOrder.nativeOrder());
    }
    WallScene(Lrc.Line line,Bitmap bg,int w,int h){
        System.loadLibrary("wallscene");
        width=w;height=h;setBackground(bg);
        duration=duration(line);
        TextPaint ink=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        ink.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));
        ink.setColor(Color.WHITE);
        StaticLayout layout;
        int count=line.chars.size();
        chorus=line.special;
        int seed=(line.text.hashCode()^(int)line.time)&0x7fffffff;
        style=count<=2?0:count>9?3:1+seed%3;
        accent=chorus?0xffffbf76:style==2?0xffffa7db:0xff88f5ea;
        float size=Math.min(w*(style==0?.225f:chorus?.166f:.145f),h*(style==0?.41f:.29f));
        int column=(int)(w*(style==3?.69f:.81f));
        do{
            ink.setTextSize(size);
            layout=StaticLayout.Builder.obtain(line.text,0,line.text.length(),ink,column)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(true)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE).build();
            size*=.89f;
        }while(layout.getHeight()>h*.76f&&size>4);
        int mw=layout.getWidth(),mh=layout.getHeight();
        mask=Bitmap.createBitmap(mw,mh,Bitmap.Config.ALPHA_8);
        layout.draw(new Canvas(mask));
        input=buffer(Math.min(4096,count+layout.getLineCount()+1));
        int k=0;
        for(int row=0;row<layout.getLineCount();row++){
            int start=layout.getLineStart(row),stop=layout.getLineEnd(row);
            while(start<stop&&boxes.size()<4096){
                while(k+1<count&&line.chars.get(k+1)<=start)k++;
                int end=k+1<count?Math.min(stop,line.chars.get(k+1)):stop;
                float a=layout.getPrimaryHorizontal(start);
                float b=end==stop?(layout.getParagraphDirection(row)>0?layout.getLineRight(row):layout.getLineLeft(row)):
                    layout.getPrimaryHorizontal(end);
                Rect box=new Rect(Math.max(0,Math.round(Math.min(a,b))),layout.getLineTop(row),
                    Math.min(mw,Math.round(Math.max(a,b))),layout.getLineBottom(row));
                if(!box.isEmpty()){
                    boxes.add(box);
                    input.putFloat(count==0?0:line.starts.get(k)-line.time)
                         .putFloat((k+1<count?line.starts.get(k+1):line.end)-line.time)
                         .putFloat(box.exactCenterX()-mw*.5f).putFloat(box.exactCenterY()-mh*.5f)
                         .putFloat(box.width()).putFloat(box.height()).putFloat(style).putFloat(chorus?1:0);
                }
                start=end;
            }
        }
        output=buffer(boxes.size()*2);
        glow.setStrokeCap(Paint.Cap.ROUND);
    }
    void setBackground(Bitmap bg){
        background=bg;
        float bh=width*bg.getHeight()/(float)bg.getWidth();
        bounds.set(0,(height-bh)*.5f,width,(height+bh)*.5f);
    }
    void coverage(Canvas c,float elapsed){
        drawWords(c,elapsed,false);
        drawWords(c,elapsed,true);
    }
    static long duration(Lrc.Line l){
        return Math.max(1,l.hideAt-l.time);
    }
    void draw(Canvas c,float elapsed,float bass,boolean depth,boolean exitFx,float drop,SlashBeat.Hit hit,long now){
        this.depth=depth;this.exitFx=exitFx;this.drop=drop;
        cut=0;splitDir=1;
        if(exitFx&&hit!=null&&Math.abs(hit.center-.5f)<.125f&&
            (elapsed>duration-460||drop>.2f)){
            float phase=Math.min(1,(now-hit.time)/(float)hit.life);
            cut=(float)Math.sin(Math.PI*phase);
            splitDir=hit.reverse?-1:1;
        }
        frame(input,output,boxes.size(),elapsed,duration,bass);
        drawWords(c,elapsed,false);
        // Build one glyph-only layer. Sample the background once in screen space,
        // after restoring the per-word camera transforms.
        int layer=c.saveLayer(0,0,width,height,null);
        drawWords(c,elapsed,true);
        c.drawBitmap(background,null,bounds,fill);
        c.restoreToCount(layer);
    }
    private void drawWords(Canvas c,float elapsed,boolean maskPass){
        float baseX=(width-mask.getWidth())*.5f,baseY=(height-mask.getHeight())*.5f;
        for(int i=0;i<boxes.size();i++){
            Rect box=boxes.get(i);
            int p=i*32;
            float alpha=output.getFloat(p+28);
            if(alpha<=0)continue;
            float z=output.getFloat(p+24),x=baseX+box.exactCenterX()+output.getFloat(p),
                y=baseY+box.exactCenterY()+output.getFloat(p+4);
            int save=c.save();
            float bounce=output.getFloat(p+20);
            local.setTranslate(-box.exactCenterX(),-box.exactCenterY());
            int q=boxes.size()*32+p;
            float exit=exitFx?output.getFloat(q+16):0;
            float direction=output.getFloat(q+20);
            if(depth){
                camera.save();
                camera.setLocation(0,0,-Math.max(8,width/90f));
                camera.rotateX(output.getFloat(q+4));
                camera.rotateY(output.getFloat(q));
                camera.rotateZ(output.getFloat(q+8));
                camera.getMatrix(perspective);
                camera.restore();
                local.postConcat(perspective);
                z*=output.getFloat(q+12)*(1+.045f*drop);
            }
            local.postScale(z,z);
            local.postRotate(style==1?6.55f:style==2?(float)Math.sin(i+elapsed*.002)*2.6f:0);
            local.postTranslate(x,y);
            c.concat(local);
            rect.set(box);
            if(maskPass){
                paint.setColor(Color.WHITE);
                paint.setAlpha(Math.round(255*Math.min(1f,alpha)));
                if(exit>.01f||cut>.01f){
                    int pieces=exit>.01f?6:2;
                    for(int j=0;j<pieces;j++){
                        int top=box.top+j*box.height()/pieces;
                        int end=box.top+(j+1)*box.height()/pieces;
                        if(top==end)continue;
                        shard.set(box.left,top,box.right,end);
                        target.set(shard);
                        float sign=j<pieces/2?-1:1;
                        target.offset(box.height()*(sign*.17f*cut*splitDir+direction*exit*(j-2.5f)*.20f),
                            box.height()*(sign*.09f*cut-exit*exit*(.3f+.1f*j)));
                        c.drawBitmap(mask,shard,target,paint);
                    }
                }else c.drawBitmap(mask,box,rect,paint);
                c.restoreToCount(save);
                continue;
            }
            if(exit>.01f||cut>.01f){
                float burst=Math.max(exit,cut);
                glow.setColor(accent);
                glow.setAlpha((int)(210*burst*(1-exit)));
                for(int k=0;k<10;k++){
                    float r=(k*37+i*17)%97/97f;
                    c.drawCircle(box.left+r*box.width()+direction*(r-.5f)*burst*box.height(),
                        box.centerY()-box.height()*burst*(.17f+r),Math.max(1,box.height()*.017f*(1-r)),glow);
                }
            }
            if(exit>.03f||cut>.04f){c.restoreToCount(save);continue;}
            paint.setColor(Color.BLACK);
            paint.setAlpha((int)(190*alpha));
            float shadow=box.height()*.036f;
            rect.offset(0,shadow);c.drawBitmap(mask,box,rect,paint);rect.set(box);
            if(chorus||style==0){
                paint.setColor(accent);paint.setAlpha((int)(alpha*(45+95*bounce)));
                rect.offset(-shadow*1.4f,shadow*1.5f);
                c.drawBitmap(mask,box,rect,paint);rect.set(box);
            }
            if(bounce>.04f){
                glow.setColor(accent);glow.setAlpha((int)(alpha*bounce*255));
                for(int j=0;j<5;j++){
                    float f=(j+1)*.17f;
                    float rise=box.height()*(.10f+.44f*bounce)*(j%2==0?1:.65f);
                    c.drawCircle(box.left+box.width()*f,box.top+box.height()*.17f-rise,
                        Math.max(1,box.height()*.018f),glow);
                }
            }
            float head=output.getFloat(p+8),tail=output.getFloat(p+12);
            if(head>tail){
                float y0=box.bottom-box.height()*.08f;
                float left=box.left+box.width()*tail,right=box.left+box.width()*head;
                glow.setColor(accent);glow.setAlpha((int)(60*alpha));
                glow.setStrokeWidth(box.height()*.085f);c.drawLine(left,y0,right,y0,glow);
                glow.setAlpha((int)(240*alpha));glow.setStrokeWidth(Math.max(1,box.height()*.025f));
                c.drawLine(left,y0,right,y0,glow);
            }
            c.restoreToCount(save);
        }
    }
}
