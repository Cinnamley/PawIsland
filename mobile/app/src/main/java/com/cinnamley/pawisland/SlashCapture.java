package com.cinnamley.pawisland;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.view.Display;
import java.nio.ByteBuffer;

/** One virtual display per explicit Slash grant. Attach its surface only for a hit. */
@android.annotation.TargetApi(29)
final class SlashCapture {
    static final class Frame {
        final Bitmap left,right;
        final SlashBeat.Hit hit;
        final int screenWidth,screenHeight;
        final float span;
        final long start=SystemClock.elapsedRealtime();
        Frame(Bitmap left,Bitmap right,SlashBeat.Hit hit,int w,int h,float span){
            this.left=left;this.right=right;this.hit=hit;screenWidth=w;screenHeight=h;this.span=span;
        }
    }
    private final WindowManager windows;
    private final MediaProjection projection;
    private final HandlerThread thread=new HandlerThread("paw-slash");
    private final Handler worker,ui=new Handler(Looper.getMainLooper());
    private final Runnable failure;
    private final SlashBeat beat=new SlashBeat();
    private final Runnable expire=()->frame=null;
    private volatile int generation;
    private volatile boolean closed;
    private Frame frame;

    SlashCapture(Context context,MediaProjection projection,Runnable failure){
        this.projection=projection;this.failure=failure;
        if(Build.VERSION.SDK_INT>=30){
            Display screen=context.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
            context=context.createDisplayContext(screen).createWindowContext(
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,null);
        }
        windows=context.getSystemService(WindowManager.class);
        thread.start();worker=new Handler(thread.getLooper());
    }
    private volatile java.util.function.Consumer<Bitmap> caption;
    void caption(java.util.function.Consumer<Bitmap> listener){
        caption=listener;
        if(listener==null||closed)return;
        int id=generation;
        worker.post(()->{
            if(pending==null&&caption==listener)
                request(id,new SlashBeat.Hit(SystemClock.elapsedRealtime(),0,0,0),1);
        });
    }
    Frame tick(long now,int edgeWidth,float sensitivity){
        if(closed)return null;
        SlashBeat.Hit next=beat.poll(StereoService.latest,now,sensitivity);
        if(next!=null&&caption==null){
            int ticket=++generation;
            worker.post(()->request(ticket,next,edgeWidth));
        }
        return frame;
    }
    void hide(){
        caption=null;
        generation++;
        ui.removeCallbacks(expire);
        frame=null;
        if(!closed)worker.post(this::detach);
    }
    void close(){
        if(closed)return;
        closed=true;hide();
        worker.post(()->{
            worker.removeCallbacksAndMessages(null);
            if(display!=null)display.release();
            if(reader!=null)reader.close();
            thread.quitSafely();
        });
    }

    // Below this point only the capture worker touches the display and image queue.
    private VirtualDisplay display;
    private ImageReader reader;
    private int screenW,screenH,edge,ticket;
    private SlashBeat.Hit pending;
    private final Runnable timeout=this::detach;
    private void request(int id,SlashBeat.Hit hit,int edgeWidth){
        if(closed||id!=generation||SystemClock.elapsedRealtime()-hit.time>SlashBeat.WAIT)return;
        try{
            DisplayMetrics metrics=new DisplayMetrics();
            windows.getDefaultDisplay().getRealMetrics(metrics);
            int w=metrics.widthPixels,h=metrics.heightPixels;
            if(Build.VERSION.SDK_INT>=30){
                Rect bounds=windows.getMaximumWindowMetrics().getBounds();
                w=bounds.width();h=bounds.height();
            }
            if(w<=0||h<=0)return;
            if(reader==null||w!=screenW||h!=screenH){
                if(reader!=null)reader.close();
                screenW=w;screenH=h;
                float scale=Math.min(1f,960f/Math.max(w,h));
                int cw=Math.max(1,Math.round(w*scale)),ch=Math.max(1,Math.round(h*scale));
                int dpi=Math.max(1,Math.round(metrics.densityDpi*scale));
                reader=ImageReader.newInstance(cw,ch,PixelFormat.RGBA_8888,3);
                reader.setOnImageAvailableListener(this::receive,worker);
                if(display==null){
                    display=projection.createVirtualDisplay("PawIsland Slash",cw,ch,dpi,
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,null,null,worker);
                    if(display==null)throw new IllegalStateException();
                }else display.resize(cw,ch,dpi);
            }
            // Discard any buffer queued while the previous surface was detaching.
            try(Image old=reader.acquireLatestImage()){}
            pending=hit;ticket=id;edge=edgeWidth;
            display.setSurface(reader.getSurface());
            worker.postDelayed(timeout,SlashBeat.WAIT);
        }catch(RuntimeException error){fail();}
    }
    private void detach(){
        worker.removeCallbacks(timeout);
        if(pending==null)return;
        pending=null;
        try{display.setSurface(null);}catch(RuntimeException error){fail();}
    }
    private void fail(){
        if(!closed)ui.post(()->{if(!closed)failure.run();});
    }
    private void receive(ImageReader source){
        if(closed||reader!=source)return;
        try(Image image=source.acquireLatestImage()){
            if(image==null||pending==null)return;
            SlashBeat.Hit hit=pending;
            int id=ticket;
            detach();
            if(id!=generation||SystemClock.elapsedRealtime()-hit.time>SlashBeat.WAIT)return;
            Image.Plane plane=image.getPlanes()[0];
            int w=image.getWidth(),h=image.getHeight();
            int columns=Math.min(w,Math.max(1,(int)Math.ceil(edge*(double)w/screenW)));
            java.util.function.Consumer<Bitmap> listener=caption;
            if(listener!=null){
                int top=h/3;
                ByteBuffer pixels=plane.getBuffer().duplicate();
                pixels.position(pixels.position()+top*plane.getRowStride());
                Bitmap band=Bitmap.createBitmap(w,h-2*top,Bitmap.Config.ARGB_8888);
                band.copyPixelsFromBuffer(crop(pixels,plane.getRowStride(),0,w,h-2*top));
                ui.post(()->{
                    if(!closed&&id==generation&&caption==listener){
                        caption=null;
                        listener.accept(band);
                    }
                });
            }
            if(hit.left==0&&hit.right==0)return;
            Bitmap a=hit.left>0?strip(plane,0,columns,h):null;
            Bitmap b=hit.right>0?strip(plane,w-columns,columns,h):null;
            Frame result=new Frame(a,b,hit,screenW,screenH,columns*(float)screenW/w);
            ui.post(()->{
                if(closed||id!=generation||SystemClock.elapsedRealtime()-hit.time>SlashBeat.WAIT)return;
                frame=result;
                ui.removeCallbacks(expire);
                ui.postDelayed(expire,SlashBeat.LIFE);
            });
        }catch(RuntimeException error){fail();}
    }
    private static Bitmap strip(Image.Plane plane,int x,int width,int height){
        if(plane.getPixelStride()!=4)throw new IllegalStateException();
        ByteBuffer bytes=crop(plane.getBuffer(),plane.getRowStride(),x,width,height);
        Bitmap slice=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        slice.copyPixelsFromBuffer(bytes);
        return slice;
    }
    static ByteBuffer crop(ByteBuffer input,int rowStride,int x,int width,int height){
        ByteBuffer row=input.duplicate();
        ByteBuffer out=ByteBuffer.allocate(width*height*4);
        for(int y=0;y<height;y++){
            int start=input.position()+y*rowStride+x*4;
            row.limit(start+width*4).position(start);
            out.put(row);
        }
        out.flip();
        return out;
    }
}
