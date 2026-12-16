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
    }
    @Test public void nativePanels() throws Exception {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        PetView.load(activity.getAssets());
        IslandView view=new IslandView(activity,true,null);
        FrameLayout host=new FrameLayout(activity);
        activity.setContentView(host);
        host.addView(view,new FrameLayout.LayoutParams(-1,600));
        try{
            render(view,"music");
            String[] tabs={"Hub","Tập trung","Không gian","Hoạt động AI","Giao diện","Lời bài hát","Thu gọn","Mở đảo"};
            for(int i=0;i<tabs.length;i++){tap(view,tabs[i]);render(view,"page"+i);}
            tap(view,"Giao diện");
            for(String filter:SoundScene.FILTERS)tap(view,filter);
            tap(view,"150%");tap(view,"Giảm chuyển động");
            assertEquals(3,activity.getSharedPreferences("island",0).getInt("filter",0));
            assertEquals(150,activity.getSharedPreferences("island",0).getInt("strength",0));
            render(view,"reduced");tap(view,"Giảm chuyển động");tap(view,"Cực quang");tap(view,"Giao diện");
            field(view,"title","Đường về dưới ánh trăng");
            field(view,"artist","PawIsland");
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
            byte[] fft=new byte[1024];
            Rhythm rhythm=new Rhythm();
            long now=android.os.SystemClock.elapsedRealtime();
            rhythm.sample(fft,48000,now-33);
            fft[4]=100;fft[32]=72;fft[180]=42;
            OutputSpectrum.latest=rhythm.sample(fft,48000,now);
            field(view,"lastFrame",android.os.SystemClock.uptimeMillis()-33);
            render(view,"bass");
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
}
