package com.cinnamley.pawisland;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;
import java.io.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowBuild;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CameraTest {
    @Test public void cameraWaveKeepsCenterClearAndRespectsReducedMotion()throws Exception{
        CameraDock d=new CameraDock(945,2.5f,88,472,47,42,0,0);
        SoundScene s=new SoundScene();s.configure(1,0xff87caff);
        byte[] fft=new byte[1024];fft[4]=98;
        Rhythm.Frame f=new Rhythm().sample(fft,48000,1000);
        s.update(f,1000,.016f,1,true,100);
        assertTrue(s.light>.9f);assertTrue(s.wave.motion.level>.9f);
        Halo h=new Halo();h.step(s,.016f,100,true);
        Bitmap b=Bitmap.createBitmap(280,5*d.height(false,false),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.scale(5,5);
        h.lens(c,d,28,0,s,false,0xff13182d);
        h.maskLens(c,d,28);
        File images=new File("build/island-previews");images.mkdirs();
        try(FileOutputStream out=new FileOutputStream(new File(images,"camera-wave.png"))){
            b.compress(Bitmap.CompressFormat.PNG,100,out);
        }
        int y=Math.round(d.cy*5);
        int inner=(int)(d.radius*5)-2;
        for(int i=-inner;i<=inner;i++)for(int j=-inner;j<=inner;j++)
            if(i*i+j*j<=inner*inner)assertEquals("inside lens "+i+","+j,Color.BLACK,b.getPixel(140+i,y+j));
        for(int x:new int[]{45,235}){
            int brightest=0;
            for(int i=x-13;i<=x+13;i++)for(int j=y-22;j<=y+22;j++)
                brightest=Math.max(brightest,Color.green(b.getPixel(i,j)));
            assertTrue("wave on both sides",brightest>120);
        }
        s.update(f,1016,.016f,1,false,100);
        assertEquals(0,s.light,0);assertEquals(0,s.wave.motion.level,0);
    }
    @Test public void lensOriginAndStatusBar(){
        ShadowBuild.setModel("SM-A566B");
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        SharedPreferences prefs=a.getSharedPreferences("placement",0);
        assertTrue(OverlayWindow.enabled(prefs));
        assertNotNull(OverlayWindow.camera(a,prefs));
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams();
        assertTrue(OverlayWindow.fit(lp,true));
        assertEquals(0,lp.getFitInsetsTypes());
        assertEquals(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS,lp.layoutInDisplayCutoutMode);
        assertTrue((lp.flags&WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)!=0);
        assertFalse(OverlayWindow.fit(lp,true));
        assertTrue(OverlayWindow.fit(lp,false));
        assertEquals(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout(),lp.getFitInsetsTypes());
        assertEquals(0,lp.flags&WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
        prefs.edit().putBoolean("cameraDock",false).apply();
        assertNull(OverlayWindow.camera(a,prefs));
    }
    @Test public void overlayAttachmentKeepsLensOnTheSamePixel(){
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        SharedPreferences prefs=a.getSharedPreferences("placement",0);
        prefs.edit().putBoolean("cameraDock",true).putInt("y",94).putInt("cameraGap",32).apply();
        IslandView v=new IslandView(a,false,null);
        WindowManager wm=a.getWindowManager();
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(300,100,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.LEFT;
        OverlayWindow.fit(lp,true);
        wm.addView(v,lp);
        try{
            idle(350);
            CameraDock d=OverlayWindow.camera(a,prefs);
            WindowManager.LayoutParams placed=(WindowManager.LayoutParams)v.getLayoutParams();
            assertEquals(0,placed.y);assertEquals(d.cx,placed.x+placed.width/2,1);
            int width=placed.width;
            child(v,"Mở mini").performClick();idle(450);
            assertTrue(placed.width>width);assertEquals(0,placed.y);
            assertEquals(d.cx,placed.x+placed.width/2,1);
            child(v,"Mở đảo").performClick();idle(450);
            assertNotEquals(0,placed.getFitInsetsTypes());
            long now=SystemClock.uptimeMillis();
            for(int i=0;i<=2;i++){
                MotionEvent e=MotionEvent.obtain(now,now+50*i,i==0?MotionEvent.ACTION_DOWN:
                    i==1?MotionEvent.ACTION_MOVE:MotionEvent.ACTION_UP,v.getWidth()*.35f,v.getHeight()*(.16f-.07f*i),0);
                v.dispatchTouchEvent(e);e.recycle();
            }
            idle(300);assertTrue(v.atCamera());
            child(v,"Mở mini").performClick();idle(450);
            child(v,"Mở đảo").performClick();idle(450);
            v.alignCamera();idle(250);
            assertEquals(0,placed.getFitInsetsTypes());assertEquals(width,placed.width);
        }finally{wm.removeViewImmediate(v);v.destroy();}
    }
    @Test public void screenshotAndReportedCutout(){
        CameraDock fallback=new CameraDock(945,2.5f,88,0,0,0,0,0);
        assertEquals(472,fallback.cx);
        assertEquals(47,fallback.cy*fallback.density,2);
        assertTrue(fallback.upper*fallback.density>=87);
        assertTrue(fallback.body(false)*fallback.density<145);
        CameraDock known=new CameraDock(1080,2.75f,102,538,55,45,0,0);
        assertEquals(55,known.cy*known.density,1);
        assertEquals(22.5f,known.radius*known.density,.1f);
        assertTrue(known.upper>=known.bar);
        for(float scale:new float[]{2,2.25f,2.625f,2.75f,3,3.5f})
        for(int trim:new int[]{-14,0,14})
        for(int radius:new int[]{-4,0,5})
        for(boolean mini:new boolean[]{false,true})
        for(boolean caption:new boolean[]{false,true}){
            CameraDock d=new CameraDock(1080,scale,101,540,54,43,trim,radius);
            int width=d.width(mini,caption);
            assertTrue(d.x(width)>=0);
            assertTrue(d.x(width)+width*scale<=1081);
            assertEquals(d.cx,d.x(width)+width*scale/2,1);
            assertTrue(d.cy>=d.radius+2);
            assertTrue(d.upper>=d.cy+d.radius);
            assertTrue(d.height(mini,caption)>d.upper);
        }
    }
    private static View child(IslandView view,String name){
        for(int i=0;i<view.getChildCount();i++)
            if(name.equals(view.getChildAt(i).getContentDescription()))return view.getChildAt(i);
        throw new AssertionError("Missing "+name);
    }
    private static void idle(int ms){
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);
    }
    private static void render(IslandView view,String name)throws Exception{
        Bitmap b=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(b));
        for(int i=0;i<view.getChildCount();i++){
            View v=view.getChildAt(i);
            assertTrue(name+" element "+i,v.getLeft()>=0&&v.getRight()<=view.getWidth()+1
                &&v.getTop()>=0&&v.getBottom()<=view.getHeight()+1);
        }
        assertTrue(Color.alpha(b.getPixel(view.getWidth()/2,view.getHeight()-22))>0);
        File dir=new File("build/island-previews");dir.mkdirs();
        try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){
            b.compress(Bitmap.CompressFormat.PNG,100,out);
        }
    }
    @Test public void reducedMotionAndCaptionStayCentered()throws Exception{
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        a.getSharedPreferences("placement",0).edit().putBoolean("cameraDock",true).apply();
        a.getSharedPreferences("island",0).edit().putBoolean("reduced",true).apply();
        IslandView v=new IslandView(a,true,null);
        FrameLayout host=new FrameLayout(a);a.setContentView(host);
        host.addView(v,new FrameLayout.LayoutParams(-1,600));
        try{
            idle(180);
            var battery=IslandView.class.getDeclaredField("device");
            battery.setAccessible(true);
            ((DeviceState)battery.get(v)).update(100,100,true,true,false);
            for(String field:new String[]{"position","playing","lyrics"}){
                var f=IslandView.class.getDeclaredField(field);f.setAccessible(true);
                if(field.equals("position")){f.set(v,1300L);clock(v,1300L,false);}
                else if(field.equals("playing"))f.set(v,true);
                else ((TrackLyrics)f.get(v)).lines=Lrc.parse("[00:01]Gió ngang qua");
            }
            child(v,"Thu gọn").performClick();idle(60);
            child(v,"Mở mini").performClick();idle(60);
            assertEquals(v.getWidth()/2,child(v,"Tạm dừng").getLeft()+child(v,"Tạm dừng").getWidth()/2,2);
            assertEquals(v.getWidth()/2,child(v,"Xem lời bài hát").getLeft()+child(v,"Xem lời bài hát").getWidth()/2,2);
            render(v,"mini-caption");child(v,"Thu về camera").performClick();idle(60);
            render(v,"camera-caption");child(v,"Xem lời bài hát").performClick();idle(60);
            assertFalse(v.atCamera());
        }finally{v.destroy();}
    }
    @Test public void edgesFadeOnStaleAudio(){
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        EdgeLights.Strip strip=new EdgeLights.Strip(a,false,new EdgeLights(a));
        strip.layout(0,0,54,1024);strip.colors(0xff62f6c8,0xff8192ff);
        Bitmap frame=Bitmap.createBitmap(54,1024,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(frame);
        long now=SystemClock.elapsedRealtime();
        try{
            OutputSpectrum.latest=new Rhythm.Frame(now,now,1,1,1,1,new int[24]);
            strip.draw(c);
            assertTrue(Color.alpha(frame.getPixel(1,512))>0);
            frame.eraseColor(Color.TRANSPARENT);
            OutputSpectrum.latest=new Rhythm.Frame(now,now,1,0,1,1,new int[24]);
            strip.draw(c);
            assertEquals(0,Color.alpha(frame.getPixel(1,512)));
            OutputSpectrum.latest=new Rhythm.Frame(now-350,now-350,1,1,1,1,new int[24]);
            strip.draw(c);
            assertEquals(0,Color.alpha(frame.getPixel(1,512)));
        }finally{OutputSpectrum.latest=null;}
    }
    @Test public void idlePreviewHasClockInsteadOfInactivePlayback()throws Exception{
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        a.getSharedPreferences("placement",0).edit().putBoolean("cameraDock",true).apply();
        IslandView v=new IslandView(a,true,null);a.setContentView(v);
        try{
            idle(100);child(v,"Tiện ích").performClick();idle(300);
            child(v,"Thử mini").performClick();idle(450);
            assertTrue(v.atCamera());render(v,"idle-mini");
            for(int i=0;i<v.getChildCount();i++){
                CharSequence desc=v.getChildAt(i).getContentDescription();
                assertNotEquals("Bài trước",desc);assertNotEquals("Phát",desc);
            }
            child(v,"Mở đảo").performClick();idle(450);assertFalse(v.atCamera());
        }finally{v.destroy();}
    }
    @Test public void miniTouchDragFullAndTimeout()throws Exception{
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        PetView.load(a.getAssets());
        a.getSharedPreferences("placement",0).edit().putBoolean("cameraDock",true).apply();
        IslandView v=new IslandView(a,true,null);
        FrameLayout host=new FrameLayout(a);
        a.setContentView(host);host.addView(v,new FrameLayout.LayoutParams(-1,600));
        try{
            idle(200);
            child(v,"Thu gọn").performClick();idle(300);
            assertTrue(v.atCamera());render(v,"camera");
            int small=v.getHeight();
            child(v,"Mở mini").performClick();idle(500);
            assertTrue(v.getHeight()>small);render(v,"mini");
            child(v,"Mở đảo").performClick();idle(500);
            assertFalse(v.atCamera());child(v,"Thu gọn").performClick();idle(250);
            child(v,"Mở mini").performClick();idle(500);
            long now=SystemClock.uptimeMillis();
            for(int i=0;i<=2;i++){
                MotionEvent e=MotionEvent.obtain(now,now+60*i,i==0?MotionEvent.ACTION_DOWN:
                    i==1?MotionEvent.ACTION_MOVE:MotionEvent.ACTION_UP,v.getWidth()/2f,v.getHeight()-50-i*42,0);
                v.dispatchTouchEvent(e);e.recycle();
            }
            idle(350);child(v,"Mở mini").performClick();idle(6500);
            assertEquals(small,v.getHeight());child(v,"Mở mini");
            a.getSharedPreferences("placement",0).edit().putInt("foldSeconds",3).apply();
            child(v,"Mở mini").performClick();idle(2600);child(v,"Mở đảo");
            idle(800);child(v,"Mở mini");assertEquals(small,v.getHeight());
            a.getSharedPreferences("placement",0).edit().putBoolean("autoFold",false).apply();
            child(v,"Mở mini").performClick();idle(6500);child(v,"Mở đảo");
            a.getSharedPreferences("placement",0).edit().putBoolean("cameraDock",false).apply();
            v.placementChanged();idle(50);assertFalse(v.atCamera());child(v,"Mở đảo");
        }finally{v.destroy();}
    }
    private static void clock(IslandView view,long position,boolean running)throws Exception{
        var f=IslandView.class.getDeclaredField("playback");
        f.setAccessible(true);
        long now=android.os.SystemClock.elapsedRealtime();
        ((PlaybackClock)f.get(view)).update(true,position,now,1f,running,now,0);
    }
}
