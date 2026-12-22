package com.cinnamley.pawisland;
import org.junit.Test;
import static org.junit.Assert.*;
public class GlitchMotionTest {
    @Test public void thresholdIsStrictAndNoTailLeaks(){
        GlitchMotion g=new GlitchMotion();
        g.update(0,.65f,.64f,1,65);
        assertEquals(.65f,g.glow(0),0);assertEquals(0,g.strength(0),0);
        g.update(20,.66f,.3f,1,65);
        assertTrue(g.strength(0)>0);assertEquals(0,g.strength(1),0);
        g.update(40,.65f,1,1,65);
        assertEquals(0,g.strength(0),0);assertTrue(g.strength(1)>0);
        g.update(60,0,0,1,65);
        assertEquals(0,g.strength(0),0);assertEquals(0,g.strength(1),0);
    }
    @Test public void gateUsesAdjustedGlow(){
        GlitchMotion g=new GlitchMotion();
        g.update(0,.8f,.9f,.5f,65);
        assertEquals(.4f,g.glow(0),.0001f);assertEquals(0,g.strength(0),0);
        g.update(20,.5f,.1f,1.5f,65);
        assertTrue(g.strength(0)>0);assertEquals(0,g.strength(1),0);
        g.update(40,1,1,1.5f,100);
        assertEquals(1,g.glow(0),0);assertEquals(0,g.strength(0),0);
    }
    @Test public void allSliderStepsAndChannels(){
        GlitchMotion g=new GlitchMotion();
        for(int t=0;t<=100;t++)for(int v=0;v<=100;v++){
            g.update((101*t+v)*20L,v/100f,(100-v)/100f,1,t);
            assertEquals(v>t,g.strength(0)>0);
            assertEquals(100-v>t,g.strength(1)>0);
            assertTrue(g.strength(0)<=1&&g.strength(1)<=1);
        }
    }
    @Test public void widerEdgesOnlyInGlitchMode(){
        assertEquals(36,GlitchMotion.edgeWidth(true,GlitchMotion.DEFAULT_EDGE_DP));
        assertEquals(18,GlitchMotion.edgeWidth(false,56));
        assertEquals(18,GlitchMotion.edgeWidth(true,0));
        assertEquals(56,GlitchMotion.edgeWidth(true,120));
    }
    @Test public void wholePixelOffsetsStayNearEachEdge(){
        GlitchMotion g=new GlitchMotion();
        for(int level=0;level<=100;level++){
            g.update(level*21,level/100f,level/100f,1,65);
            for(int i=0;i<8;i++){
                int left=g.offsetPx(0,i,108),right=g.offsetPx(1,i,108);
                if(level<=65){assertEquals(0,left);assertEquals(0,right);}
                else{assertTrue(left<0&&left>=-43);assertTrue(right>0&&right<=43);}
            }
        }
    }
}
