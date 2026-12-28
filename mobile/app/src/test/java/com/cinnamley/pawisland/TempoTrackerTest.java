package com.cinnamley.pawisland;

import org.junit.Test;
import static org.junit.Assert.*;

public class TempoTrackerTest {
    private static TempoTracker.Pulse play(TempoTracker tracker,int start,int length,int period){
        short[] pcm=new short[2*StereoBass.FRAMES];
        TempoTracker.Pulse result=null;
        for(int t=0;t<length;t+=20){
            for(int i=0;i<StereoBass.FRAMES;i++){
                int phase=period==0?1000:(t*48+i)%(period*48);
                // Right channel only, 2 kHz clicks, no bass.
                pcm[2*i+1]=(short)(phase<480?12000*Math.sin(phase*Math.PI/12):0);
            }
            result=tracker.read(pcm,start+t+20);
        }
        return result;
    }
    @Test public void followsStereoChangesAndSilence(){
        TempoTracker tracker=new TempoTracker();
        assertNull(play(tracker,0,2000,0));
        assertEquals(120,play(tracker,2000,4000,500).bpm());
        assertEquals(500,play(tracker,6000,2400,120).bpm());
        assertEquals(60,play(tracker,8400,6000,1000).bpm());
        assertNull(play(tracker,14400,5000,0));
    }
    @Test public void maxTempoDoesNotRetriggerEveryAudioPacket(){
        SlashBeat beat=new SlashBeat();
        int hits=0;
        for(int ms=0;ms<1200;ms+=5){
            SlashBeat.Hit hit=beat.follow(ms,140,new TempoTracker.Pulse(120,ms/120*120));
            if(hit!=null){hits++;assertTrue(hit.life<120);}
        }
        assertEquals(10,hits);
        assertNotNull(beat.poll(0,500));assertNull(beat.poll(119,500));assertNotNull(beat.poll(120,500));
    }
    @Test public void coastsThenFallsBackWithoutBurst(){
        SlashBeat beat=new SlashBeat();
        TempoTracker.Pulse first=new TempoTracker.Pulse(500,100);
        assertNotNull(beat.follow(100,140,first));
        assertNull(beat.follow(300,140,first));
        assertNotNull(beat.follow(600,140,first));
        assertNotNull(beat.follow(4000,140,first));
        assertNull(beat.follow(4010,140,first));
    }
}
