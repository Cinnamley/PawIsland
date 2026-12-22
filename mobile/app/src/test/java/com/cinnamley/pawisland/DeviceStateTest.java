package com.cinnamley.pawisland;
import org.junit.Test;
import static org.junit.Assert.*;
public class DeviceStateTest {
    @Test public void initialStickyBroadcastIsSilent(){
        DeviceState d=new DeviceState();
        assertEquals(DeviceState.NONE,d.update(90,200,true,true,false));
        assertEquals(45,d.percent);
        assertEquals(DeviceState.NONE,d.update(-1,0,false,false,false));
        assertTrue(d.charging);assertEquals(45,d.percent);
    }
    @Test public void plugHoldAndUnplug(){
        DeviceState d=new DeviceState();
        d.update(51,100,false,false,false);
        assertEquals(DeviceState.PLUG,d.update(51,100,true,true,false));
        assertEquals(DeviceState.NONE,d.update(52,100,true,true,false));
        assertEquals(DeviceState.HOLD,d.update(80,100,true,false,false));
        assertEquals(DeviceState.CHARGING,d.update(80,100,true,true,false));
        assertEquals(DeviceState.FULL,d.update(100,100,true,false,true));
        assertEquals(DeviceState.UNPLUG,d.update(100,100,false,false,false));
    }
    @Test public void lowCrossesOnce(){
        DeviceState d=new DeviceState();
        d.update(16,100,false,false,false);
        assertEquals(DeviceState.LOW,d.update(15,100,false,false,false));
        assertEquals(DeviceState.NONE,d.update(14,100,false,false,false));
    }
    @Test public void filter(){
        assertTrue(DeviceState.allowNotice(true,false,false,false,false,false,false,false));
        for(int i=0;i<8;i++){
            boolean[] a={true,false,false,false,false,false,false,false};
            a[i]=!a[i];
            assertFalse(DeviceState.allowNotice(a[0],a[1],a[2],a[3],a[4],a[5],a[6],a[7]));
        }
    }
    @Test public void bursts(){
        DeviceState.Burst b=new DeviceState.Burst();
        assertEquals(1,b.accept("a",100));
        assertEquals(0,b.accept("a",300));
        assertEquals(2,b.accept("a",800));
        assertEquals(1,b.accept("b",900));
        assertEquals(1,b.accept("b",5000));
        b.clear();assertEquals(1,b.accept("b",5001));
    }
}
