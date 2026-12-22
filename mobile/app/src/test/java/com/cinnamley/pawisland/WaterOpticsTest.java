package com.cinnamley.pawisland;
import org.junit.Test;
import static org.junit.Assert.*;

public class WaterOpticsTest {
    @Test public void flatWaterAndOppositeSlopes(){
        assertEquals(0,WaterOptics.offset(0,50),0f);
        assertEquals(0,WaterOptics.offset(1,0),0f);
        float right=WaterOptics.offset(1,50);
        assertTrue(right>0&&right<50);
        assertEquals(-right,WaterOptics.offset(-1,50),.0001f);
        assertEquals(2*right,WaterOptics.offset(1,100),.0001f);
    }
    @Test public void samplingStaysInsideFrame(){
        for(int width:new int[]{360,720,1080}){
            for(int x=-100;x<width+100;x++){
                int left=WaterOptics.source(x,24,width);
                assertTrue(left>=0&&left+24<=width);
            }
        }
    }
    @Test public void keyboardLockPauseAndFullscreen(){
        assertFalse(WaterOptics.hidden(true,false,false,false,true));
        assertTrue(WaterOptics.hidden(true,false,true,false,false));
        assertTrue(WaterOptics.hidden(true,true,false,false,false));
        assertTrue(WaterOptics.hidden(false,false,false,false,false));
        assertTrue(WaterOptics.hidden(true,false,false,true,true));
        assertFalse(WaterOptics.hidden(true,false,false,true,false));
    }
}
