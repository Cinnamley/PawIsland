package com.cinnamley.pawisland;

import org.junit.Test;
import static org.junit.Assert.*;

public class ContinuityTest {
    @Test public void twoAttacksKeepTheirOwnStart(){
        BeatHistory h=new BeatHistory();
        h.sample(100,1);h.sample(205,0);h.sample(270,.85f);
        assertEquals(2,h.count);assertEquals(100,h.times[1]);assertEquals(270,h.times[0]);
        h.sample(270,.85f);assertEquals(2,h.count);
    }
    @Test public void heldBassDoesNotRestart(){
        BeatHistory h=new BeatHistory();
        Vfx config=new Vfx();config.shatter.on=true;
        GlitchMotion g=new GlitchMotion();g.configure(config);
        for(long t=100;t<1500;t+=16){
            h.sample(t,1);g.update(t,1,0,1,65);
            if(t>275)assertEquals(0,g.strength(0),0f);
        }
        assertEquals(1,h.count);
        g.update(1510,.65f,1,1,65);assertTrue(g.strength(1)>0);
        g.update(1530,.9f,.5f,1,65);assertTrue(g.strength(0)>0);
        assertEquals(0,g.strength(1),0f);
    }
    @Test public void staleReportAndSmallDrift(){
        PlaybackClock c=new PlaybackClock();
        c.update(true,9000,1000,1,true,1000,0);
        assertFalse(c.update(false,200,900,1,true,1500,0));
        assertEquals(9500,c.read(1500,0));
        c.update(false,9400,1500,1,true,1500,0);
        assertEquals(9500,c.read(1500,0));assertEquals(9600,c.read(1700,0));
    }
    @Test public void seekCanMoveBackEvenWithLateEcho(){
        PlaybackClock c=new PlaybackClock();
        c.update(true,12000,1000,1,true,1000,0);
        c.seek(2000,1300);
        assertFalse(c.update(false,12200,1200,1,true,1400,0));
        assertFalse(c.update(false,12400,1400,1,true,1450,0));
        assertEquals(2200,c.read(1500,0));
        assertTrue(c.update(false,2250,1550,1,true,1550,0));
        assertEquals(2250,c.read(1550,0));
    }
    @Test public void pauseTrackChangeAndPlaybackSpeed(){
        PlaybackClock c=new PlaybackClock();
        c.update(true,9000,1000,2,true,1000,0);
        assertEquals(10000,c.read(1500,0));
        c.update(false,10000,1500,0,false,1500,0);
        assertEquals(10000,c.read(2000,0));
        c.update(true,0,1400,1,true,2100,0);
        assertEquals(700,c.read(2100,0));
    }
    @Test public void oneSpuriousZeroCannotRewindTheSong(){
        PlaybackClock c=new PlaybackClock();
        c.update(true,33000,1000,1,true,1000,130000);
        assertFalse(c.update(false,0,1200,1,true,1200,130000));
        assertEquals(33200,c.read(1200,130000));
        assertTrue(c.update(false,33400,1400,1,true,1400,130000));
        assertFalse(c.update(false,0,1600,1,true,1600,130000));
        assertTrue(c.update(false,200,1800,1,true,1800,130000));
        assertEquals(200,c.read(1800,130000));
    }
    @Test public void delayedSeekEchoStillRejectedAfterTimeout(){
        PlaybackClock c=new PlaybackClock();
        c.update(true,12000,1000,1,true,1000,30000);
        c.seek(22000,1400);
        assertFalse(c.update(false,12500,1200,1,true,2700,30000));
        assertEquals(23300,c.read(2700,30000));
    }
    @Test public void externalSeekAndRepeat(){
        PlaybackClock c=new PlaybackClock();
        c.update(true,18000,1000,1,true,1000,20000);
        c.update(false,2000,1100,1,true,1100,20000);
        assertEquals(2000,c.read(1100,20000));
        c.update(false,0,19100,1,true,19100,20000);
        assertEquals(0,c.read(19100,20000));
    }
}
