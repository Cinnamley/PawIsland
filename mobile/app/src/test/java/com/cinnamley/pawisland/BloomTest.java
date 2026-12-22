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
public class BloomTest {
    @Test public void softKneeAndIndependentControls(){
        Vfx.Effect fx=new Vfx().bloom;
        assertEquals(0,Bloom.response(fx,1),0);
        fx.on=true;
        assertEquals(0,Bloom.response(fx,.1f),0);
        float mid=Bloom.response(fx,.6f);
        assertTrue(mid>0&&mid<Bloom.response(fx,1));
        fx.sense=1.6f;
        assertTrue(Bloom.response(fx,.6f)>mid);
        fx.gain=.6f;
        assertEquals(.6f,Bloom.response(fx,1),.0001f);
    }
    @Test public void islandSpreadsOnlyFromLitSideAndClears(){
        Vfx cfg=new Vfx();cfg.aura.on=true;
        Bitmap frame=Bitmap.createBitmap(320,100,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(frame);
        VfxPainter painter=new VfxPainter();
        for(boolean on:new boolean[]{false,true,false}){
            frame.eraseColor(0);cfg.bloom.on=on;
            painter.aura(c,10,10,300,80,18,Color.CYAN,Color.RED,cfg,1,0,0,false,100);
            assertEquals(on,Color.alpha(frame.getPixel(80,83))>0);
            assertEquals(0,frame.getPixel(265,88));
            assertEquals(0,frame.getPixel(80,55));
        }
    }
    @Test public void ripplesAndChevronsKeepTheirTiming(){
        WaterSurface surface=new WaterSurface();
        surface.bloom=new Vfx().bloom;
        surface.field.advance(100,1,0,1,0,1);
        surface.field.advance(225,0,0,1,0,1);
        float t=surface.field.travel(0);
        for(boolean arrows:new boolean[]{true,false}){
            surface.chevrons=arrows;
            Bitmap frame=Bitmap.createBitmap(480,64,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(frame);c.translate(0,32);
            surface.bloom.on=false;
            surface.draw(c,480,28,Color.CYAN,Color.BLUE,1);
            Bitmap plain=frame.copy(frame.getConfig(),false);
            frame.eraseColor(0);surface.bloom.on=true;
            surface.draw(c,480,28,Color.CYAN,Color.BLUE,1);
            assertFalse(frame.sameAs(plain));
            assertEquals(t,surface.field.travel(0),0);
        }
    }
    @Test public void sideRespondsToWidthWithoutLightingSilentChannel(){
        Vfx cfg=new Vfx();cfg.bloom.on=true;
        VfxPainter painter=new VfxPainter();
        Bitmap frame=Bitmap.createBitmap(80,640,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(frame);
        int narrow=0;
        for(float width:new float[]{.25f,1.5f}){
            cfg.bloom.width=width;frame.eraseColor(0);
            painter.edge(c,80,640,Color.GREEN,Color.RED,cfg,100,false,1,0,true,-1,1);
            int alpha=Color.alpha(frame.getPixel(25,320));
            if(width<1)narrow=alpha;else assertTrue(alpha>narrow);
        }
        frame.eraseColor(0);
        painter.edge(c,80,640,Color.GREEN,Color.RED,cfg,120,true,0,0,true,-1,0);
        assertTrue(frame.sameAs(Bitmap.createBitmap(80,640,Bitmap.Config.ARGB_8888)));
    }
}
