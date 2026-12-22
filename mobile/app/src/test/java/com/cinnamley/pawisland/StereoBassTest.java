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
    @Test public void stereoPanFollowsMidAndTrebleWithoutFalseBass(){
        StereoBass.Levels left=play(new StereoBass(),1000,1,0);
        StereoBass.Levels right=play(new StereoBass(),7000,0,1);
        assertTrue(left.pan()<-.98f&&left.midL>left.highL&&left.left<.3f);
        assertTrue(right.pan()>.98f&&right.highR>right.midR&&right.right<.05f);
        assertTrue(right.band(right.time+180,true,2)==0);
        assertTrue(right.light(right.time,true)>.3f&&right.light(right.time,false)==0);
        assertTrue(left.light(left.time,false)>.3f&&left.light(left.time,true)==0);
        assertTrue(right.light(right.time+180,true)==0);
        assertTrue(play(new StereoBass(),1000,.5,.5).pan()==0);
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
    @Test public void waterIsIndependentOfMidAndTreble(){
        assertTrue(play(new StereoBass(),80,.4,0).waterL>.4f);
        assertTrue(play(new StereoBass(),80,.4,0).waterR==0);
        assertTrue(play(new StereoBass(),500,1,0).waterL<.04f);
        assertTrue(play(new StereoBass(),1000,1,1).waterR<.01f);
        assertTrue(play(new StereoBass(),7000,1,1).waterL<.01f);
    }
}
