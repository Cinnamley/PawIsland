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
    private final BitmapShader negative;
    private final Matrix uv=new Matrix();
    private final RectF rect=new RectF();
    private final ColorMatrixColorFilter inverse=new ColorMatrixColorFilter(new float[]{
        -1,0,0,0,255, 0,-1,0,0,255, 0,0,-1,0,255, 0,0,0,1,0});
    private final float scale,duration,bgWidth,bgHeight;
    private final int width,height,accent,style;
    private final boolean chorus;
    private final Matrix local=new Matrix(),back=new Matrix();
    private static ByteBuffer buffer(int count){
        return ByteBuffer.allocateDirect(32*count).order(ByteOrder.nativeOrder());
    }
    WallScene(Lrc.Line line,Bitmap bg,int screenWidth,int w,int h){
        System.loadLibrary("wallscene");
        width=w;height=h;scale=screenWidth/(float)bg.getWidth();
        bgWidth=bg.getWidth()*scale;bgHeight=bg.getHeight()*scale;
        negative=new BitmapShader(bg,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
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
        output=buffer(boxes.size());
        glow.setStrokeCap(Paint.Cap.ROUND);
    }
    static long duration(Lrc.Line l){
        return Math.max(1,l.hideAt-l.time);
    }
    void draw(Canvas c,float elapsed,float bass){
        frame(input,output,boxes.size(),elapsed,duration,bass);
        float baseX=(width-mask.getWidth())*.5f,baseY=(height-mask.getHeight())*.5f;
        for(int i=0;i<boxes.size();i++){
            Rect box=boxes.get(i);
            int p=i*32;
            float alpha=output.getFloat(p+28);
            if(alpha<=0)continue;
            float z=output.getFloat(p+24),x=baseX+box.exactCenterX()+output.getFloat(p),
                y=baseY+box.exactCenterY()+output.getFloat(p+4);
            int save=c.save();
            float active=output.getFloat(p+16),bounce=output.getFloat(p+20);
            local.setTranslate(-box.exactCenterX(),-box.exactCenterY());
            local.postScale(z,z);
            local.postRotate(style==1?6.55f:style==2?(float)Math.sin(i+elapsed*.002)*2.6f:0);
            local.postTranslate(x,y);
            c.concat(local);
            rect.set(box);
            paint.setShader(null);paint.setColorFilter(null);paint.setColor(Color.BLACK);
            paint.setAlpha((int)(190*alpha));
            float shadow=box.height()*.036f;
            rect.offset(0,shadow);c.drawBitmap(mask,box,rect,paint);rect.set(box);
            // Undo the word's local camera motion so the background stays screen-aligned.
            uv.setScale(scale,scale);
            uv.postTranslate((width-bgWidth)*.5f,(height-bgHeight)*.5f);
            local.invert(back);uv.postConcat(back);
            if(chorus||style==0){
                paint.setColor(accent);paint.setAlpha((int)(alpha*(45+95*bounce)));
                rect.offset(-shadow*1.4f,shadow*1.5f);
                c.drawBitmap(mask,box,rect,paint);rect.set(box);
            }
            negative.setLocalMatrix(uv);
            paint.setColor(Color.WHITE);paint.setShader(negative);paint.setColorFilter(inverse);
            paint.setAlpha((int)(255*alpha));c.drawBitmap(mask,box,rect,paint);
            if(active>.02f){
                paint.setShader(null);paint.setColorFilter(null);paint.setColor(accent);
                paint.setAlpha((int)(active*alpha*90));
                c.drawBitmap(mask,box,rect,paint);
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
