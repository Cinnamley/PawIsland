package com.cinnamley.pawisland;

import android.app.Activity;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.os.Looper;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class IslandTest {
    private static void tap(IslandView island,String target){
        for(int i=0;i<island.getChildCount();i++){
            View v=island.getChildAt(i);
            if(target.equals(v.getContentDescription())){v.performClick();return;}
        }
        fail("Missing "+target);
    }
    private static void render(IslandView view,String name) throws Exception {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        int w=view.getWidth(),h=view.getHeight();
        assertTrue(w>0&&h>0);
        Bitmap frame=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(frame));
        assertTrue(Color.alpha(frame.getPixel(w/2,10))>0);
        for(int i=0;i<view.getChildCount();i++){
            View v=view.getChildAt(i);
            assertTrue(name+" child "+i,v.getLeft()>=0&&v.getRight()<=w+1&&v.getTop()>=0&&v.getBottom()<=h+1);
        }
        File dir=new File("build/island-previews");dir.mkdirs();
        try(FileOutputStream file=new FileOutputStream(new File(dir,name+".png"))){
            frame.compress(Bitmap.CompressFormat.PNG,100,file);
        }
    }
    private static void field(IslandView view,String name,Object value) throws Exception {
        java.lang.reflect.Field f=IslandView.class.getDeclaredField(name);
        f.setAccessible(true);f.set(view,value);
        if("position".equals(name))clock(view,(Long)value,false);
    }
    @Test public void nativePanels() throws Exception {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        PetView.load(activity.getAssets());
        IslandView view=new IslandView(activity,true,null);
        FrameLayout host=new FrameLayout(activity);
        activity.setContentView(host);
        host.addView(view,new FrameLayout.LayoutParams(-1,600));
        try{
            var battery=IslandView.class.getDeclaredField("device");
            battery.setAccessible(true);
            ((DeviceState)battery.get(view)).update(100,100,true,true,false);
            render(view,"music");
            android.content.SharedPreferences surface=activity.getSharedPreferences("island",0);
            surface.edit().putInt("transparency",100).apply();
            view.backgroundChanged();
            Bitmap clear=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);
            view.draw(new Canvas(clear));
            assertEquals(0,Color.alpha(clear.getPixel(view.getWidth()/2,10)));
            surface.edit().putInt("transparency",40).apply();
            view.backgroundChanged();
            String[] tabs={"Tiện ích","Tập trung","Không gian","Tiện ích","Giao diện","Tiện ích","Về đảo","Thu gọn","Mở đảo"};
            for(int i=0;i<tabs.length;i++){tap(view,tabs[i]);render(view,"page"+i);}
            tap(view,"Tiện ích");tap(view,"Tập trung");
            tap(view,"25 phút");tap(view,"Tạm dừng");
            render(view,"focus-paused");assertTrue(new Focus(activity).paused());
            tap(view,"Tiếp tục");assertFalse(new Focus(activity).paused());
            tap(view,"Đặt lại");tap(view,"Không gian");
            int sliders=0;
            for(int i=0;i<view.getChildCount();i++)if(view.getChildAt(i) instanceof SeekBar)sliders++;
            assertEquals(5,sliders);
            tap(view,"Tiện ích");tap(view,"Giao diện");
            for(String filter:SoundScene.FILTERS)tap(view,filter);
            tap(view,"150%");tap(view,"Giảm chuyển động");
            assertEquals(3,activity.getSharedPreferences("island",0).getInt("filter",0));
            assertEquals(150,activity.getSharedPreferences("island",0).getInt("strength",0));
            render(view,"reduced");tap(view,"Giảm chuyển động");tap(view,"Cực quang");tap(view,"Tiện ích");tap(view,"Về đảo");
            field(view,"title","Đường về dưới ánh trăng");
            field(view,"artist","PawIsland");
            field(view,"actions",0xffffL);
            field(view,"playing",true);
            field(view,"duration",180000L);
            field(view,"position",64000L);
            java.lang.reflect.Field holder=IslandView.class.getDeclaredField("lyrics");
            holder.setAccessible(true);
            TrackLyrics lyrics=(TrackLyrics)holder.get(view);
            lyrics.lines=Lrc.parse("[00:10]Bình minh\n[00:45]Mây trắng\n[01:03]Đường về dưới ánh trăng\n[01:14]Cánh rừng\n[01:28]Sương đêm");
            lyrics.message="LRC trên máy";
            view.lyricsChanged();
            render(view,"playing");
            activity.getSharedPreferences("placement",0).edit().putBoolean("spectrum",true).apply();
            view.styleChanged();
            render(view,"wave-idle");
            byte[] fft=new byte[1024];
            Rhythm rhythm=new Rhythm();
            long now=android.os.SystemClock.elapsedRealtime();
            rhythm.sample(fft,48000,now-33);
            fft[4]=100;fft[32]=72;fft[180]=42;
            byte[] samples=new byte[1024];
            for(int i=0;i<samples.length;i++)
                samples[i]=(byte)(128+65*Math.sin(i*.023)+25*Math.sin(i*.071)+12*Math.cos(i*.039));
            OutputSpectrum.latest=rhythm.sample(fft,samples,48000,now);
            field(view,"lastFrame",android.os.SystemClock.uptimeMillis()-33);
            render(view,"bass");
            for(int style:new int[]{1,2,0}){
                surface.edit().putInt("waveStyle",style).apply();
                view.styleChanged();render(view,"wave-"+style);
            }
            tap(view,"Thu gọn");
            OutputSpectrum.latest=rhythm.sample(fft,samples,48000,android.os.SystemClock.elapsedRealtime());
            render(view,"wave-small");
            tap(view,"Mở đảo");
            OutputSpectrum.latest=null;
            tap(view,"Lời bài hát");render(view,"synced");
            for(int i=0;i<view.getChildCount();i++){
                View v=view.getChildAt(i);
                if(v instanceof KaraokeText)assertTrue(v.performLongClick());
            }
            assertEquals(-1000,lyrics.shift);
            tap(view,"Đặt lại độ lệch");
            tap(view,"Lời sớm hơn 100 ms");assertEquals(100,lyrics.shift);
            tap(view,"Đặt lại độ lệch");assertEquals(0,lyrics.shift);
            field(view,"title","ALL THE TIME");
            lyrics.message="Chọn đúng bản thu";
            lyrics.choices=java.util.Arrays.asList(new Match("ALL THE TIME","Artist A",180,"[00:01]Test",true,50,true),
                new Match("ALL THE TIME","Artist B",181,"[00:01]Demo",true,49,true));
            view.lyricsChanged();tap(view,"Bản khác");render(view,"choices");
            tap(view,"Quay lại");field(view,"title","Đường về dưới ánh trăng");tap(view,"Thu gọn");render(view,"caption");
            int tall=view.getHeight();
            field(view,"position",-1L);view.lyricsChanged();render(view,"unknown");
            assertTrue(view.getHeight()<tall);
            field(view,"position",64000L);field(view,"playing",false);
            view.lyricsChanged();render(view,"paused");assertTrue(view.getHeight()<tall);
            field(view,"playing",true);field(view,"position",180000L);
            view.lyricsChanged();render(view,"ended");assertTrue(view.getHeight()<tall);
            field(view,"position",55555L);
            view.lyricsChanged();render(view,"break");assertTrue(view.getHeight()<tall);
            field(view,"position",64000L);lyrics.plain=true;
            view.lyricsChanged();render(view,"plain");assertTrue(view.getHeight()<tall);
        }finally{OutputSpectrum.latest=null;view.destroy();}
    }
    private static View child(IslandView island,String target){
        for(int i=0;i<island.getChildCount();i++){
            View v=island.getChildAt(i);
            if(target.equals(v.getContentDescription()))return v;
        }
        throw new AssertionError(target);
    }
    private static void gesture(View v,int action,float x,float y){
        long t=android.os.SystemClock.uptimeMillis();
        MotionEvent e=MotionEvent.obtain(t,t,action,x*v.getWidth(),y*v.getHeight(),0);
        v.dispatchTouchEvent(e);e.recycle();
    }
    @Test public void dockUsesSameLyricsAndFallsBackToSong()throws Exception{
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        IslandView v=new IslandView(a,true,null);
        a.setContentView(v);
        try{
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            field(v,"title","PawIsland");field(v,"position",2000L);
            field(v,"duration",36000L);field(v,"playing",true);
            var f=IslandView.class.getDeclaredField("lyrics");f.setAccessible(true);
            TrackLyrics lyrics=(TrackLyrics)f.get(v);
            KaraokeText text=new KaraokeText(a,0xffffffff,4,true);
            lyrics.lines=Lrc.parse("[00:01]Một\n[00:04]Hai\n[00:07]Ba");
            v.bindDock(text);assertEquals("Một",text.getText().toString());
            field(v,"position",5000L);v.bindDock(text);
            assertEquals("Hai",text.getText().toString());
            lyrics.plain=true;v.bindDock(text);
            assertEquals("PawIsland",text.getText().toString());
            field(v,"playing",false);assertFalse(v.dockPlaying());
        }finally{v.destroy();}
    }
    @Test public void manualReadingStaysOnChosenLine()throws Exception{
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        IslandView v=new IslandView(a,true,null);
        a.setContentView(v);
        try{
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            field(v,"title","Bài hát");field(v,"position",2000L);
            field(v,"duration",36000L);field(v,"playing",true);
            var f=IslandView.class.getDeclaredField("lyrics");f.setAccessible(true);
            TrackLyrics lyrics=(TrackLyrics)f.get(v);
            lyrics.lines=Lrc.parse("[00:01]Một\n[00:04]Hai\n[00:07]Ba\n[00:10]Bốn\n[00:13]Năm");
            v.lyricsChanged();tap(v,"Lời bài hát");
            render(v,"before-scroll");
            gesture(v,MotionEvent.ACTION_DOWN,.5f,.67f);
            gesture(v,MotionEvent.ACTION_MOVE,.5f,.46f);
            gesture(v,MotionEvent.ACTION_UP,.5f,.46f);
            assertTrue(child(v,"Ba") instanceof KaraokeText);
            field(v,"position",12000L);
            var sync=IslandView.class.getDeclaredMethod("syncText");sync.setAccessible(true);sync.invoke(v);
            assertTrue(child(v,"Ba") instanceof KaraokeText);
            tap(v,"Theo nhạc");assertTrue(child(v,"Bốn") instanceof KaraokeText);
            tap(v,"Câu trước");assertTrue(child(v,"Ba") instanceof KaraokeText);
            tap(v,"Câu sau");assertTrue(child(v,"Bốn") instanceof KaraokeText);
        }finally{v.destroy();}
    }
    @Test public void cancelledSeekRestoresCaptionAndTime()throws Exception{
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        IslandView v=new IslandView(a,true,null);a.setContentView(v);
        try{
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            field(v,"title","Một con đường qua cánh rừng đi mãi về phía chân trời sáng nay");
            field(v,"position",1500L);field(v,"duration",20000L);
            var f=IslandView.class.getDeclaredField("lyrics");f.setAccessible(true);
            ((TrackLyrics)f.get(v)).lines=Lrc.parse("[00:01]Đầu bài\n[00:10]Giữa bài");
            v.lyricsChanged();render(v,"long-title");
            // A record swipe cancels the tap on the cover even if skipping is unavailable.
            gesture(v,MotionEvent.ACTION_DOWN,.25f,.40f);
            gesture(v,MotionEvent.ACTION_MOVE,.15f,.40f);
            gesture(v,MotionEvent.ACTION_UP,.09f,.40f);
            Timeline seek=(Timeline)child(v,"Tua nhạc");
            assertFalse(seek.isEnabled());seek.setEnabled(true);
            TextView lyric=null;
            for(int i=0;i<v.getChildCount();i++)if(v.getChildAt(i) instanceof KaraokeText t)lyric=t;
            assertNotNull(lyric);
            assertEquals("Đầu bài",lyric.getText().toString());
            gesture(seek,MotionEvent.ACTION_DOWN,.25f,.5f);
            gesture(seek,MotionEvent.ACTION_MOVE,.52f,.5f);
            assertEquals("Giữa bài",lyric.getText().toString());
            gesture(seek,MotionEvent.ACTION_CANCEL,.52f,.5f);
            assertEquals("Đầu bài",lyric.getText().toString());
            assertEquals(75,seek.getProgress());
        }finally{v.destroy();}
    }
    @Test public void topicAndAmbiguousResults() throws Exception {
        assertEquals("",Match.artist("Release - Topic"));
        assertEquals("Fox",Match.artist("Fox - Topic"));
        assertEquals("Paper",Match.clean("Paper (Official Audio)"));
        String song="{'trackName':'ALL THE TIME','artistName':'Fox','duration':185,'syncedLyrics':'[00:01]A'}";
        String second=song.replace("Fox","Moon");
        assertEquals("[00:01]A",TrackLyrics.best("["+song+"]","ALL THE TIME","Release - Topic",180000));
        assertEquals("",TrackLyrics.best("["+song+","+second+"]","ALL THE TIME","Release - Topic",180000));
        assertEquals("[00:01]A",TrackLyrics.best("["+song+"]","Fox - ALL THE TIME","Release - Topic",185000));
    }
    @Test public void matchByTrackArtistAndDuration() throws Exception {
        String json="[{'trackName':'Moon','artistName':'Fox','duration':300,'syncedLyrics':'wrong'},"
            +"{'trackName':'Moon','artistName':'Fox','duration':180,'syncedLyrics':'right'}]";
        assertEquals("right",TrackLyrics.best(json,"Moon","Fox",180000));
        assertEquals("",TrackLyrics.best(json,"Snow","Fox",180000));
    }

    @Test public void verifiedWordClockWinsAndBadTimingsFallBack() throws Exception {
        String json="{'title':'Gió','artist':'An','durationMs':182000,'lines':["
            +"{'text':'Gió về','start':1000,'end':2500,'words':["
            +"{'text':'Gió','start':1000,'end':1350},{'text':'về','start':2000,'end':2500}]},"
            +"{'text':'Nắng','start':4000,'end':5000,'words':[{'text':'Lạ','start':4000,'end':4900}]}]}";
        java.util.Map<String,Match> pool=new java.util.HashMap<>();
        Lastwave.collect(pool,json,"An - Gió | Official MV","An - Topic",180000);
        Match.collect(pool,"[{'trackName':'Gió','artistName':'An','duration':180,'syncedLyrics':'[00:01]Gió về'}]",
            "An - Gió | Official MV","An - Topic",180000);
        assertEquals(2,pool.size());
        Match best=Match.automatic(Match.rank(pool));
        assertEquals("Lastwave",best.source());
        Lrc.Line first=best.parsed.get(0);
        assertTrue(first.explicit);
        assertEquals(4f,first.progress(1500),0);
        assertEquals(4f,first.progress(1800),0);
        assertEquals(5f,first.progress(2250),0);
        assertTrue(Lrc.visible(first,3000));
        assertFalse(best.parsed.get(1).explicit);
        assertFalse(Lrc.visible(best.parsed.get(1),5100));
        pool.clear();
        Lastwave.collect(pool,json,"Gió","An",190000);
        assertNull(Match.automatic(Match.rank(pool)));
        assertEquals(1,pool.size());
    }
    @Test public void videosWithIntroOrUnknownLengthNeedConfirmation() throws Exception {
        String lrc="[{'trackName':'Gió','artistName':'An','duration':180,'syncedLyrics':'[00:01]A'}]";
        assertEquals("",TrackLyrics.best(lrc,"Gió","An",0));
        assertEquals("",TrackLyrics.best(lrc,"Gió","An",185001));
        assertEquals("[00:01]A",TrackLyrics.best(lrc,"Gió","An",185000));
        assertEquals("",TrackLyrics.best(lrc,"Gió (Remix)","An",180000));
    }
    private static void clock(IslandView view,long position,boolean running)throws Exception{
        var f=IslandView.class.getDeclaredField("playback");
        f.setAccessible(true);
        long now=android.os.SystemClock.elapsedRealtime();
        ((PlaybackClock)f.get(view)).update(true,position,now,1f,running,now,0);
    }
}
