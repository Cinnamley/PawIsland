package com.cinnamley.pawisland;

import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class SoundMixTest {
    @Test public void layersAreAudibleAndMuteFadesOut(){
        for(int layer=0;layer<4;layer++){
            SoundMix mix=new SoundMix(new Random(23));
            int[] levels={0,0,0,0,65};
            short[] samples=new short[SoundMix.HZ];
            assertFalse(SoundMix.audible(levels));
            levels[layer]=100;
            assertTrue(SoundMix.audible(levels));
            mix.fill(samples,levels);
            int peak=0;
            for(short value:samples)peak=Math.max(peak,Math.abs(value));
            assertTrue(peak>500);
            levels[4]=0;
            assertFalse(SoundMix.audible(levels));
            mix.fill(samples,levels);
            for(int j=12000;j<samples.length;j++)assertEquals(0,samples[j]);
        }
    }
    @Test public void mixIsBoundedAndHoldsHeadroom(){
        SoundMix mix=new SoundMix(new Random(23));
        short[] samples=new short[480];
        for(int j=0;j<180;j++){
            mix.fill(samples,new int[]{100,100,100,100,100});
            for(short value:samples)assertTrue(Math.abs(value)<=23000);
        }
    }
}
