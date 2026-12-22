package com.cinnamley.pawisland;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class TimingTest {
    @Test public void pinnedPlayerIsStableUntilItsSessionEnds(){
        assertTrue(Media.priority(true,false,true)>Media.priority(false,true,true));
        assertTrue(Media.priority(false,true,true)>Media.priority(false,true,false));
        assertTrue(Media.priority(false,true,true)>Media.priority(false,false,true));
        assertEquals(0,Media.priority(true,false,false));
    }
    @Test public void positionIsProjectedOnlyOnce(){
        assertEquals(40750,Playhead.at(40000,2000,1.5f,true,80000,2500));
        assertEquals(40000,Playhead.at(40000,2000,1.5f,false,80000,6000));
        assertEquals(80000,Playhead.at(79000,2000,1.5f,true,80000,6000));
        assertEquals(10125,Playhead.at(10000,3000,.5f,true,0,3250));
        assertEquals(-1,Playhead.at(-1,2000,1,true,80000,36000));
        assertEquals(900,Playhead.at(900,0,1,true,80000,121000));
        assertEquals(900,Playhead.at(900,4500,Float.NaN,true,80000,5200));
    }

    @Test public void leadDoesNotMoveWordsOrErasePreviousSyllable(){
        List<Lrc.Line> lines=Lrc.parse("[00:02]<00:02>Xin <00:02.9>chào<00:03.9>\n[00:04]Mây\n[00:06]\n[00:12]Trăng");
        assertEquals(-1,Lrc.displayIndex(lines,1699));
        assertEquals(0,Lrc.displayIndex(lines,1700));
        assertEquals(0f,lines.get(0).progress(1799),0);
        assertEquals(3900,lines.get(0).end);
        assertEquals(0,Lrc.displayIndex(lines,3800));
        assertEquals(1,Lrc.displayIndex(lines,3900));
        assertEquals(1,Lrc.displayIndex(lines,5900));
        assertFalse(Lrc.visible(lines.get(2),6200));
        assertEquals(3,Lrc.displayIndex(lines,11700));
        assertFalse(Lrc.visible(lines.get(3),22000));
        assertEquals(0,Lrc.displayIndex(lines,2350)); // seek back
    }

    @Test public void bassDetectsOnsetsNotSustainedNotes(){
        Rhythm r=new Rhythm();
        byte[] fft=new byte[1024];
        Rhythm.Frame silent=r.sample(fft,48000,0);
        assertEquals(0,silent.impulse(0),0);
        fft[4]=95; // 93.75 Hz
        Rhythm.Frame onset=r.sample(fft,48000,33);
        assertEquals(1,onset.count);
        assertEquals(1,onset.impulse(33),0);
        assertEquals(0,onset.middle,0);
        assertTrue(onset.impulse(110)<1&&onset.impulse(110)>0);
        assertFalse(onset.fresh(333));
        fft[4]=0;r.sample(fft,48000,66);
        fft[4]=95;
        for(long now=99;now<=1100;now+=33)assertEquals(1,r.sample(fft,48000,now).count);
        fft[4]=0;r.sample(fft,48000,1150);r.sample(fft,48000,1250);
        fft[4]=95;
        assertEquals(2,r.sample(fft,48000,1300).count);
        assertEquals(0,r.sample(fft,48000,5000).impulse(5000),0);
    }

    @Test public void highNotesDoNotTriggerBass(){
        for(int size:new int[]{512,1024,2048}){
            Rhythm r=new Rhythm();
            byte[] fft=new byte[size];
            r.sample(fft,44100,600);
            fft[2*(size/8)]=105;
            fft[2*(size/32)]=80;
            Rhythm.Frame frame=r.sample(fft,44100,633);
            assertTrue(frame.high>.7f&&frame.middle>.7f);
            assertEquals(0,frame.bass,0);
            assertEquals(0,frame.count);
        }
    }
}
