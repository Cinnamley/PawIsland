package com.cinnamley.pawisland;

import static org.junit.Assert.*;
import org.junit.Test;
import android.media.session.PlaybackState;

public class AdvanceTest {
    @Test public void emptySessionAndBufferingAreBounded(){
        TrackTransition t=new TrackTransition();
        assertFalse(t.waitForPair(false,true,true,0,0));
        assertTrue(t.waitForPair(true,true,true,0,100));
        assertTrue(t.waitForPair(true,false,false,PlaybackState.STATE_BUFFERING,800));
        assertFalse(t.waitForPair(true,false,false,PlaybackState.STATE_PLAYING,900));
        assertTrue(t.waitForPair(true,true,true,0,1500));
        assertFalse(t.waitForPair(true,true,true,0,3100));
    }
    @Test public void newTitleBeforePlaybackReportDoesNotInheritEndOfOldTrack(){
        TrackTransition t=new TrackTransition();
        PlaybackClock c=new PlaybackClock();
        t.apply(c,"a",false,179500,5000,1,true,5000,180000);
        assertTrue(t.apply(c,"b",true,179500,5000,1,true,5500,120000));
        assertTrue(t.estimated());
        assertEquals(100,c.read(5600,t.duration()));
        assertFalse(t.apply(c,"b",true,179500,5000,1,true,5700,0));
        assertEquals(120000,t.duration());
        assertTrue(t.apply(c,"b",true,150,5450,1,true,5800,120000));
        assertFalse(t.estimated());
        assertEquals(500,c.read(5800,t.duration()));
    }
    @Test public void missingPositionAndDurationRecoverWithoutRestarting(){
        TrackTransition t=new TrackTransition();
        PlaybackClock c=new PlaybackClock();
        t.apply(c,"a",false,9400,10000,1,true,10000,10000);
        t.apply(c,"b",true,-1,10600,1,true,10600,0);
        assertEquals(0,t.duration());
        assertEquals(600,c.read(11200,0));
        t.apply(c,"b",true,650,11250,1,true,11300,222000);
        t.apply(c,"b",true,-1,11350,1,true,11400,0);
        assertEquals(800,c.read(11400,t.duration()));
        assertEquals(222000,t.duration());
        t.apply(c,"c",false,4400,11600,1,true,11600,40000);
        assertEquals(4400,c.read(11600,t.duration()));
    }
    @Test public void dropNeedsBuildUpAndRefractoryPeriod(){
        DropPulse d=new DropPulse();
        for(int t=0;t<=900;t+=30)assertEquals(0,d.update(t,.1f,.1f,.1f),0);
        assertEquals(0,d.update(920,.9f,.8f,.5f),0);
        assertEquals(1,d.update(980,.9f,.8f,.5f),0);
        for(int t=1000;t<2400;t+=20)d.update(t,.1f,.1f,.1f);
        assertEquals(0,d.update(2400,1,1,1),0);
        assertEquals(0,d.update(2500,1,1,1),0);
    }
    @Test public void stereoSlashStaysInSampleBand(){
        for(int i=0;i<30;i++){
            var hit=new SlashBeat.Hit(0,i,200,-.65f,true);
            assertTrue(hit.reverse);
            assertTrue(hit.center-Math.abs(hit.slope)/2>.05f);
            assertTrue(hit.center+Math.abs(hit.slope)/2<.95f);
            assertFalse(new SlashBeat.Hit(0,i,200,.65f,true).reverse);
        }
    }
}
