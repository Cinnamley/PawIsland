package com.cinnamley.pawisland;

import org.junit.Test;
import static org.junit.Assert.assertTrue;

public class StereoBassTest {
    private StereoBass.Levels play(StereoBass bass,int hz,double left,double right){
        short[] block=new short[2*StereoBass.FRAMES];
        StereoBass.Levels result=null;
        for(int k=0;k<24;k++){
            for(int i=0;i<StereoBass.FRAMES;i++){
                double s=30000*Math.sin(2*Math.PI*hz*(k*StereoBass.FRAMES+i)/StereoBass.RATE);
                block[2*i]=(short)(s*left);
                block[2*i+1]=(short)(s*right);
            }
            result=bass.sample(block,20*k);
        }
        return result;
    }
    @Test public void direction(){
        StereoBass bass=new StereoBass();
        StereoBass.Levels f=play(bass,80,1,0);
        assertTrue(f.left>.7&&f.right==0);
        f=play(bass,80,0,1);
        assertTrue(f.right>.7&&f.left==0);
        assertTrue(f.value(f.time,true)==f.right&&f.value(f.time,false)==0);
        assertTrue(f.value(f.time+180,true)==0);
    }
    @Test public void balance(){
        StereoBass.Levels f=play(new StereoBass(),80,.4,.4);
        assertTrue(f.left==f.right&&f.left>0);
        f=play(new StereoBass(),80,.25,.75);
        assertTrue(f.left>0&&f.right>f.left);
    }
    @Test public void rejectsTrebleAndSilence(){
        StereoBass bass=new StereoBass();
        assertTrue(play(bass,4000,1,1).left<.05);
        play(bass,80,1,1);
        StereoBass.Levels f=play(bass,80,0,0);
        assertTrue(f.left==0&&f.right==0);
    }
}
