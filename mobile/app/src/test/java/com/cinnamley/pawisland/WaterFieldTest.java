package com.cinnamley.pawisland;

import org.junit.Test;
import static org.junit.Assert.*;

public class WaterFieldTest {
    @Test public void propagationAndDecay(){
        WaterField f=new WaterField();
        f.advance(0,1,0,0,0,1,0,1);
        assertEquals(0,f.height[25],0f);
        f.advance(100,0,0,0,0,1,0,1);
        f.advance(200,0,0,0,0,1,0,1);
        assertTrue(f.height[25]>.1f);
        assertEquals(f.height[25],f.height[55],.0001f);
        for(int t=220;t<=5000;t+=20)f.advance(t,0,0,0,0,1,0,1);
        for(float h:f.height)assertTrue(Math.abs(h)<.01f);
        assertEquals(0,f.energy,0f);
    }
    @Test public void directionAndDropImpact(){
        WaterField f=new WaterField();
        f.advance(0,1,0,0,-1,1,1,1);
        assertTrue(f.height[22]>.9f);assertEquals(0,f.height[58],0f);
        assertTrue(f.alive[0]);
        for(int t=10;t<=800;t+=10)f.advance(t,0,0,0,0,1,0,1);
        for(boolean alive:f.alive)assertFalse(alive);
    }
    @Test public void frameRateIndependent(){
        WaterField a=new WaterField(),b=new WaterField();
        for(WaterField f:new WaterField[]{a,b})f.advance(0,1,0,0,0,1,1,1);
        for(int t=10;t<=400;t+=10)a.advance(t,0,0,0,0,1,0,1);
        for(int t=20;t<=400;t+=20)b.advance(t,0,0,0,0,1,0,1);
        for(int i=0;i<=80;i++)assertEquals(a.height[i],b.height[i],.00001f);
    }
    @Test public void fastPresetAndSilence(){
        WaterField f=new WaterField();
        for(int t=0;t<30000;t+=16){
            f.advance(t,t%208==0?1:0,t%64==0?1:0,t%96==0?1:0,0,1.75f,1,1.75f);
            for(float h:f.height)assertTrue(Float.isFinite(h)&&Math.abs(h)<=1);
        }
        f.advance(31000,0,0,0,0,1,0,1);
        for(float h:f.height)assertEquals(0,h,0f);
    }
    private float span(float input,float sensitivity){
        WaterField f=new WaterField();f.sensitivity=sensitivity;
        float sum=0;int n=0;
        for(int t=0;t<6000;t+=16){
            f.advance(t,input,0,0,0,1,0,1);
            if(t<2000)continue;
            float lo=1,hi=-1;
            for(float h:f.height){lo=Math.min(lo,h);hi=Math.max(hi,h);}
            sum+=hi-lo;n++;
        }
        return sum/n;
    }
    @Test public void quietAndSustainedBassRemainVisible(){
        assertTrue(span(.04f,1.6f)>.15f);
        assertTrue(span(.4f,1.6f)>.5f);
        assertTrue(span(.85f,1.6f)>.65f);
        assertEquals(0,span(0,3),0f);
    }
    @Test public void sensitivityAndRelease(){
        assertTrue(span(.08f,3)>span(.08f,.5f)*1.5f);
        WaterField f=new WaterField();
        for(int t=0;t<8000;t+=16)f.advance(t,t<2000?.6f:0,0,0,0,1,0,1);
        for(float h:f.height)assertTrue(Math.abs(h)<.01f);
        assertEquals(0,f.energy,0f);
    }
}
