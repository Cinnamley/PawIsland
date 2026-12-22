package com.cinnamley.pawisland;

import org.junit.Test;
import static org.junit.Assert.*;

public class WaterFieldTest {
    @Test public void propagationAndDecay(){
        WaterField f=new WaterField();
        f.advance(0,1,0,1,0,1);
        assertEquals(0,f.height[25],0f);
        f.advance(100,0,0,1,0,1);
        f.advance(200,0,0,1,0,1);
        assertTrue(f.height[25]>.1f);
        assertEquals(f.height[25],f.height[55],.0001f);
        for(int t=220;t<=5000;t+=20)f.advance(t,0,0,1,0,1);
        for(float h:f.height)assertTrue(Math.abs(h)<.01f);
        assertEquals(0,f.energy,0f);
    }
    @Test public void directionAndDropImpact(){
        WaterField f=new WaterField();
        f.advance(0,1,-1,1,1,1);
        assertTrue(f.height[22]>.9f);assertEquals(0,f.height[58],0f);
        assertTrue(f.alive[0]);
        for(int t=10;t<=800;t+=10)f.advance(t,0,0,1,0,1);
        for(boolean alive:f.alive)assertFalse(alive);
    }
    @Test public void frameRateIndependent(){
        WaterField a=new WaterField(),b=new WaterField();
        for(WaterField f:new WaterField[]{a,b})f.advance(0,1,0,1,1,1);
        for(int t=10;t<=400;t+=10)a.advance(t,0,0,1,0,1);
        for(int t=20;t<=400;t+=20)b.advance(t,0,0,1,0,1);
        for(int i=0;i<=80;i++)assertEquals(a.height[i],b.height[i],.00001f);
    }
    @Test public void fastPresetAndSilence(){
        WaterField f=new WaterField();
        for(int t=0;t<30000;t+=16){
            f.advance(t,t%208==0?1:0,0,1.75f,1,1.75f);
            for(float h:f.height)assertTrue(Float.isFinite(h)&&Math.abs(h)<=1);
        }
        f.advance(31000,0,0,1,0,1);
        for(float h:f.height)assertEquals(0,h,0f);
    }
    @Test public void heldBassSettlesEvenWithJitter(){
        WaterField f=new WaterField();
        for(int t=0;t<4000;t+=16){
            f.advance(t,.75f+.02f*(float)Math.sin(t),0,1,0,1);
            if(t==0)assertTrue(f.energy>.9f);
            if(t>600)assertEquals(0,f.energy,0f);
        }
    }
    @Test public void sensitivityAndRelease(){
        WaterField f=new WaterField();
        f.sensitivity=.5f;f.advance(0,.08f,0,1,0,1);
        assertEquals(0,f.energy,0f);
        f.clear();f.sensitivity=3;f.advance(0,.08f,0,1,0,1);
        assertTrue(f.energy>.8f);
        for(int t=20;t<=800;t+=20)f.advance(t,0,0,1,0,1);
        assertEquals(0,f.energy,0f);
    }
    @Test public void ignoresQuietNoiseThenRearms(){
        WaterField f=new WaterField();
        for(int t=0;t<1000;t+=20)f.advance(t,t%40==0?.05f:0,0,1,0,1);
        assertEquals(0,f.energy,0f);
        f.advance(1000,1,-1,1,0,1);
        for(int t=1020;t<=1200;t+=20)f.advance(t,0,0,1,0,1);
        f.advance(1220,1,1,1,0,1);
        assertTrue(f.height[58]>.9f);
        assertTrue(f.height[40]>.3f);
    }
}
