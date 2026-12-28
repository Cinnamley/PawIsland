package com.cinnamley.pawisland;

import android.graphics.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PerimeterGlowTest {
    @Test public void spectrumAndSideEnergyControlDirection(){
        StereoBass.Levels low=new StereoBass.Levels(1,1,0,0,0,0,0);
        StereoBass.Levels high=new StereoBass.Levels(1,0,0,0,0,0,1);
        assertTrue(low.pan()<0&&low.elevation()>.9f);
        assertTrue(high.pan()>0&&high.elevation()<-.9f);
        assertEquals(0,StereoBass.width(new short[]{0,0}),0);
        assertEquals(0,StereoBass.width(new short[]{32767,32767}),0);
        assertEquals(1,StereoBass.width(new short[]{32767,-32767}),0);
    }
    @Test public void fourEdgesLeaveCenterClearAndFollowSound(){
        Bitmap b=Bitmap.createBitmap(320,640,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);
        PerimeterGlow glow=new PerimeterGlow();
        glow.draw(c,320,640,40,1,Color.RED,Color.BLUE,1,0,-1,1,.5f);
        assertEquals(0,b.getPixel(160,320));
        assertTrue(Color.alpha(b.getPixel(160,0))>0);
        assertTrue(Color.alpha(b.getPixel(319,320))>0);
        assertTrue(Color.alpha(b.getPixel(0,320))>Color.alpha(b.getPixel(319,320)));
        assertTrue(Color.alpha(b.getPixel(160,639))>Color.alpha(b.getPixel(160,0)));
        b.eraseColor(0);
        glow.draw(c,320,640,40,201,Color.RED,Color.BLUE,0,1,1,-1,.5f);
        assertTrue(Color.alpha(b.getPixel(0,320))<Color.alpha(b.getPixel(319,320)));
        assertTrue(Color.alpha(b.getPixel(160,639))<Color.alpha(b.getPixel(160,0)));
        b.eraseColor(0);
        glow.draw(c,320,640,40,401,Color.RED,Color.BLUE,0,0,0,0,0);
        assertEquals(0,b.getPixel(160,0));
    }
    @Test public void fireFollowsArtworkThenReturnsToTheme(){
        Embers fire=new Embers();
        fire.palette(0,Color.BLUE,Color.WHITE,1);
        Bitmap art=Bitmap.createBitmap(24,24,Bitmap.Config.ARGB_8888);
        art.eraseColor(Color.RED);
        long pair=new AlbumColors().extract(art);
        assertNotEquals(0L,pair);
        fire.palette(pair,Color.BLUE,Color.WHITE,100);
        assertEquals(Color.BLUE,fire.primary(100));
        assertNotEquals(Color.BLUE,fire.primary(325));
        assertEquals((int)(pair>>>32),fire.primary(550));
        fire.palette(0,Color.BLUE,Color.WHITE,600);
        assertEquals(Color.BLUE,fire.primary(1050));
    }
}
