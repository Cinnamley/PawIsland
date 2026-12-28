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
    private final int width,height;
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
        float size=Math.min(w*.15f,h*.32f);
        do{
            ink.setTextSize(size);
            layout=StaticLayout.Builder.obtain(line.text,0,line.text.length(),ink,(int)(w*.84f))
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(true)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE).build();
            size*=.89f;
        }while(layout.getHeight()>h*.76f&&size>4);
        int mw=layout.getWidth(),mh=layout.getHeight();
        mask=Bitmap.createBitmap(mw,mh,Bitmap.Config.ALPHA_8);
        layout.draw(new Canvas(mask));
        int count=line.chars.size();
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
                         .putFloat(box.width()).putFloat(box.height()).putFloat(0).putFloat(0);
                }
                start=end;
            }
        }
        output=buffer(boxes.size());
        glow.setStrokeCap(Paint.Cap.ROUND);
    }
    static long duration(Lrc.Line l){
        return Math.max(1,Math.min(l.hideAt-l.time,Math.max(1450,l.end-l.time+620)));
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
            c.translate(x,y);c.scale(z,z);c.translate(-box.exactCenterX(),-box.exactCenterY());
            rect.set(box);
            paint.setShader(null);paint.setColorFilter(null);paint.setColor(Color.BLACK);
            paint.setAlpha((int)(190*alpha));
            float shadow=box.height()*.036f;
            rect.offset(0,shadow);c.drawBitmap(mask,box,rect,paint);rect.set(box);
            // Undo the word's local camera motion so the background stays screen-aligned.
            uv.setScale(scale/z,scale/z);
            uv.postTranslate(box.exactCenterX()+((width-bgWidth)*.5f-x)/z,
                box.exactCenterY()+((height-bgHeight)*.5f-y)/z);
            negative.setLocalMatrix(uv);
            paint.setColor(Color.WHITE);paint.setShader(negative);paint.setColorFilter(inverse);
            paint.setAlpha((int)(255*alpha));c.drawBitmap(mask,box,rect,paint);
            float head=output.getFloat(p+8),tail=output.getFloat(p+12);
            if(head>tail){
                float y0=box.bottom-box.height()*.08f;
                float left=box.left+box.width()*tail,right=box.left+box.width()*head;
                glow.setColor(0xff88f5ea);glow.setAlpha((int)(60*alpha));
                glow.setStrokeWidth(box.height()*.085f);c.drawLine(left,y0,right,y0,glow);
                glow.setAlpha((int)(240*alpha));glow.setStrokeWidth(Math.max(1,box.height()*.025f));
                c.drawLine(left,y0,right,y0,glow);
            }
            c.restoreToCount(save);
        }
    }
}
