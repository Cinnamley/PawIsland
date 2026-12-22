package com.cinnamley.pawisland;

import android.content.*;
import org.robolectric.shadows.ShadowSystemClock;
import java.time.Duration;
import android.provider.Settings;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class SessionTest {
    private final String a="music\nGió\nAn\nMột",b="music\nGió\nAn\nHai";
    private Context app;
    private static void advance(int ms){ShadowSystemClock.advanceBy(Duration.ofMillis(ms));}
    @Before public void setup(){
        app=RuntimeEnvironment.getApplication();
        app.getSharedPreferences("lyrics",0).edit().clear().commit();
        app.getSharedPreferences("focus",0).edit().clear().commit();
        SleepTimer.cancel();
    }
    @Test public void localImportsCoexistAndKeepOldLyrics()throws Exception{
        SharedPreferences prefs=app.getSharedPreferences("lyrics",0);
        prefs.edit().putString("track",a).putString("raw","[00:01]Một").commit();
        LyricsStore store=new LyricsStore(app);
        store.save(b,"[00:02]Hai");
        LyricsStore next=new LyricsStore(app);
        assertEquals(2,next.tracks().size());
        assertEquals("[00:01]Một",next.read(a,next.version(a)));
        assertEquals("[00:02]Hai",next.read(b,next.version(b)));
        String old=next.version(a);
        next.save(a,"[00:03]Ba");
        assertFalse(prefs.contains("raw"));
        assertEquals("[00:03]Ba",store.read(a,store.version(a)));
        assertFalse(next.remove(a,old));
        assertTrue(next.remove(a,store.version(a)));
        assertEquals("",store.version(a));
        assertEquals(b,store.tracks().get(0));
        assertTrue(store.remove(b,store.version(b)));
        assertTrue(next.tracks().isEmpty());
    }
    @Test public void correctionsBelongToTheOriginalTrack(){
        SharedPreferences prefs=app.getSharedPreferences("lyrics",0);
        prefs.edit().putString("pick:"+a,"old").putInt("shift:"+a,-250).apply();
        TrackLyrics.correct(app,a,"Gió mùa","An");
        assertEquals("Gió mùa",prefs.getString("title:"+a,""));
        assertEquals("An",prefs.getString("artist:"+a,""));
        assertFalse(prefs.contains("title:"+b));
        assertFalse(prefs.contains("pick:"+a));
        assertEquals(-250,prefs.getInt("shift:"+a,0));
        TrackLyrics.correct(app,a,null,null);
        assertFalse(prefs.contains("title:"+a));
    }
    @Test public void focusSurvivesRecreationAndPause(){
        Focus focus=new Focus(app);focus.start(15);
        assertEquals("15:00",focus.label());
        advance(60000);focus.toggle();
        assertEquals("14:00",focus.label());assertTrue(focus.paused());
        advance(90000);focus=new Focus(app);
        assertEquals("14:00",focus.label());assertEquals(1f/15,focus.progress(),.001f);
        focus.toggle();advance(840000);
        assertEquals("Hoàn thành!",focus.label());
        focus.reset();assertFalse(focus.started());
    }
    @Test public void invalidateRunningFocusAfterBoot(){
        Settings.Global.putInt(app.getContentResolver(),Settings.Global.BOOT_COUNT,10);
        new Focus(app).start(25);
        Settings.Global.putInt(app.getContentResolver(),Settings.Global.BOOT_COUNT,11);
        assertFalse(new Focus(app).started());
    }
    @Test public void ambientSleepNeverTargetsAPlayerThatStartsLater(){
        assertFalse(SleepTimer.arm(null,false,15));
        assertTrue(SleepTimer.arm(null,true,15));
        assertTrue(SleepTimer.armed());assertEquals(900000,SleepTimer.left());
        advance(901000);
        assertEquals(0,SleepTimer.left());
        assertNull(SleepTimer.expire());assertFalse(SleepTimer.armed());
    }
}
