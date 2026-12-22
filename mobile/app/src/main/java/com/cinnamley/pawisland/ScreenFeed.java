package com.cinnamley.pawisland;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.os.*;
import android.view.WindowManager;
import java.nio.ByteBuffer;

/** The reader, reusable reduced-size buffer and Canvas are all owned by the main looper. */
@android.annotation.TargetApi(29)
final class ScreenFeed {
    private final Context context;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable failure;
    private VirtualDisplay display;
    private ImageReader reader;
    private long copied=-1;
    private boolean pending;
    private final Runnable drain=()->{
        pending=false;
        if(!this.closed&&reader!=null)receive(reader);
    };
    private Bitmap frame;
    int width,height;
    private boolean closed;

    ScreenFeed(Context c,Runnable failure){
        context=c;this.failure=failure;
    }
    void start(MediaProjection projection){
        resizeForDisplay();
        display=projection.createVirtualDisplay("PawIsland Screen FX",width,height,density(),
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,main);
        if(display==null)throw new IllegalStateException();
    }
    private int density(){return context.getResources().getDisplayMetrics().densityDpi;}
    void resizeForDisplay(){
        Point p=new Point();
        context.getSystemService(WindowManager.class).getDefaultDisplay().getRealSize(p);
        resize(p.x,p.y);
    }
    void resize(int w,int h){
        if(closed||w<=0||h<=0)return;
        float scale=Math.min(1f,1440f/Math.max(w,h));
        int newW=Math.max(16,Math.round(w*scale/16f)*16);
        int newH=Math.max(2,Math.round(h*scale/2f)*2);
        if(newW==width&&newH==height)return;
        ImageReader next=ImageReader.newInstance(newW,newH,PixelFormat.RGBA_8888,3);
        try{
            next.setOnImageAvailableListener(source->{
                if(closed||source!=reader||pending)return;
                long delay=copied<0?0:copied+30-SystemClock.elapsedRealtime();
                if(delay<=0)receive(source);
                else{pending=true;main.postDelayed(drain,delay);}
            },main);
            if(display!=null){
                display.resize(newW,newH,density());
                display.setSurface(next.getSurface());
            }
        }catch(RuntimeException bad){next.close();throw bad;}
        if(reader!=null)reader.close();
        width=newW;height=newH;
        frame=null;copied=-1;reader=next;
    }
    private void receive(ImageReader source){
        if(closed||source!=reader)return;
        try(Image image=source.acquireLatestImage()){
            if(image==null||!StereoService.contentVisible)return;
            long now=SystemClock.elapsedRealtime();

            Image.Plane plane=image.getPlanes()[0];
            ByteBuffer buffer=plane.getBuffer();
            int stride=plane.getRowStride(),row=width*4;
            if(plane.getPixelStride()!=4||stride<row)throw new IllegalStateException();
            if(frame==null)frame=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
            if(stride==row)frame.copyPixelsFromBuffer(buffer);
            else{
                if(packed==null||packed.capacity()!=row*height)packed=ByteBuffer.allocateDirect(row*height);
                packed.clear();
                int end=buffer.limit();
                for(int y=0;y<height;y++){
                    buffer.limit(end);buffer.position(y*stride);buffer.limit(y*stride+row);
                    packed.put(buffer);
                }
                packed.flip();
                frame.copyPixelsFromBuffer(packed);
            }
            copied=now;
        }catch(RuntimeException e){failure.run();}
    }
    private ByteBuffer packed;
    void clear(){frame=null;copied=-1;packed=null;}
    Bitmap current(){return closed?null:frame;}
    void close(){
        if(closed)return;
        closed=true;main.removeCallbacks(drain);
        if(display!=null)display.release();
        if(reader!=null)reader.close();
        reader=null;display=null;frame=null;packed=null;
    }
}
