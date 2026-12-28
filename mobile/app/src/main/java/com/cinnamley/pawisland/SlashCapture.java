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

/** One virtual display per explicit Slash grant. Sample while an inverted element is visible. */
@android.annotation.TargetApi(29)
final class SlashCapture {
    static final class Frame {
        final Bitmap pixels;
        final SlashBeat.Hit hit;
        final float top,bottom;
        final long start;
        Frame(Bitmap pixels,SlashBeat.Hit hit,float top,float bottom){
            this.start=hit.time;this.pixels=pixels;this.hit=hit;this.top=top;this.bottom=bottom;
        }
    }
    private final WindowManager windows;
    private final MediaProjection projection;
    private final HandlerThread thread=new HandlerThread("paw-slash");
    private final Handler worker,ui=new Handler(Looper.getMainLooper());
    private final Runnable failure;
    private final SlashBeat beat=new SlashBeat();
    private SlashBeat.Hit active;
    private long strokeIndex;
    long captureDelay=-1;
    SlashBeat.Hit current(){return active;}
    private volatile LiveInvert wanted;
    private final LiveInvert.Samples samples=new LiveInvert.Samples();
    private LiveInvert previous;
    private volatile boolean streaming;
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
    private java.util.function.Consumer<Bitmap> caption;
    private Lrc.Line line;
    void caption(Lrc.Line cue,java.util.function.Consumer<Bitmap> listener){
        line=cue;caption=listener;
    }
    Frame tick(long now,int bpm,boolean auto,float pan,boolean v2){
        if(closed)return null;
        SlashBeat.Hit next=auto?beat.follow(now,bpm,StereoService.tempo):beat.poll(now,bpm);
        if(next!=null){
            active=v2?new SlashBeat.Hit(now,strokeIndex++,next.life,pan,true):next;
            frame=null;
        }
        if(active!=null&&now-active.time>=active.life){active=null;frame=null;}
        return frame;
    }
    boolean needsSample(long now){
        LiveInvert old=wanted;
        if(line==null&&active==null){
            if(old!=null){
                wanted=null;
                worker.removeCallbacks(idle);
                worker.postDelayed(idle,180);
            }
            return false;
        }
        return old==null||LiveInvert.due(now,old.time,old.line!=line||old.hit!=active);
    }
    private final Runnable idle=()->{if(wanted==null)detach();};
    void sample(int width,int height,byte[] mask,long now){
        if(closed)return;
        wanted=new LiveInvert(width,height,mask,now,line,active);
        if(!streaming){
            int id=generation;
            worker.post(()->attach(id));
        }
    }
    void hide(){
        caption=null;
        generation++;
        wanted=null;active=null;line=null;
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
    private int screenW,screenH,ticket;
    private LiveInvert processed;
    private void attach(int id){
        if(closed||id!=generation||wanted==null||streaming)return;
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
                float scale=Math.min(1f,640f/Math.max(w,h));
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
            ticket=id;
            display.setSurface(reader.getSurface());
            streaming=true;
        }catch(RuntimeException error){fail();}
    }
    private void detach(){
        previous=null;processed=null;
        if(!streaming)return;
        streaming=false;
        try{display.setSurface(null);}catch(RuntimeException error){fail();}
        if(wanted!=null&&!closed)attach(generation);
    }
    private void fail(){
        if(!closed)ui.post(()->{if(!closed)failure.run();});
    }
    private void receive(ImageReader source){
        if(closed||reader!=source)return;
        try(Image image=source.acquireLatestImage()){
            LiveInvert map=wanted;
            int id=ticket;
            if(image==null||!streaming||map==null||map==processed||id!=generation)return;
            long now=SystemClock.elapsedRealtime();
            if(now-map.time>LiveInvert.MAX_AGE)return;
            Image.Plane plane=image.getPlanes()[0];
            if(plane.getPixelStride()!=4)return;
            int w=image.getWidth(),h=image.getHeight(),stride=plane.getRowStride();
            ByteBuffer data=plane.getBuffer();
            LiveInvert prior=previous!=null&&map.time-previous.time<=120?previous:null;
            processed=map;previous=map;
            Bitmap band=map.line==null?null:samples.band(data,stride,w,h,h/3,h-h/3,map,prior);
            Frame stroke=null;
            if(map.hit!=null&&now-map.hit.time<map.hit.life){
                float half=.05f+Math.abs(map.hit.slope)*.5f;
                int top=Math.max(0,(int)((map.hit.center-half)*h));
                int bottom=Math.min(h,(int)Math.ceil((map.hit.center+half)*h));
                Bitmap row=samples.band(data,stride,w,h,top,bottom,map,prior);
                stroke=new Frame(row,map.hit,top/(float)h,bottom/(float)h);
            }
            Frame next=stroke;
            ui.post(()->{
                if(closed||id!=generation||SystemClock.elapsedRealtime()-map.time>LiveInvert.MAX_AGE)return;
                captureDelay=SystemClock.elapsedRealtime()-map.time;
                if(band!=null&&line==map.line&&caption!=null)caption.accept(band);
                if(next!=null&&map.hit==active)frame=next;
            });
        }catch(RuntimeException error){fail();}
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
