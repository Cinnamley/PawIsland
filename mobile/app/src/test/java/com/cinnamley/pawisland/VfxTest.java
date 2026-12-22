package com.cinnamley.pawisland;

import android.graphics.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class VfxTest {
    @Test public void paletteChangesAndFallsBack(){
        AlbumColors sampler=new AlbumColors();
        Bitmap art=Bitmap.createBitmap(80,80,Bitmap.Config.ARGB_8888);
        art.eraseColor(Color.RED);
        long red=sampler.extract(art);
        assertTrue(Color.red((int)(red>>>32))>Color.blue((int)(red>>>32)));
        art.eraseColor(Color.BLUE);
        long blue=sampler.extract(art);
        assertNotEquals(red,blue);
        assertTrue(Color.blue((int)(blue>>>32))>Color.red((int)(blue>>>32)));
        art.eraseColor(Color.BLACK);
        assertEquals(0,sampler.extract(art));assertEquals(0,sampler.extract(null));
        SoundScene scene=new SoundScene();
        scene.configure(2,Color.WHITE,blue);
        assertEquals((int)(blue>>>32),scene.first());
        scene.configure(2,Color.WHITE,0);
        assertEquals(SoundScene.primary(2,Color.WHITE),scene.first());
    }
    @Test public void stylesNeverStartCaptureOrChangeThreshold(){
        var prefs=RuntimeEnvironment.getApplication().getSharedPreferences("island",0);
        prefs.edit().putInt("glitchThreshold",88).apply();
        for(int i=0;i<Vfx.PRESETS.length;i++){
            Vfx.preset(prefs,i);
            assertEquals(88,prefs.getInt("glitchThreshold",0));
            assertFalse(StereoService.active);
            assertFalse(prefs.contains("edgeLight"));
        }
    }
    @Test public void fragmentsRespectEachChannelAndReturnToRest(){
        var prefs=RuntimeEnvironment.getApplication().getSharedPreferences("island",0);
        Vfx cfg=new Vfx();cfg.read(prefs);
        GlitchMotion m=new GlitchMotion();m.configure(cfg);
        m.update(100,1,.65f,1,65);
        assertEquals(3,m.pieces(0));assertEquals(1,m.pieces(1));
        assertNotEquals(m.fragment(0,1,0),m.fragment(0,1,1),.0001f);
        float first=m.strength(0);
        m.update(225,1,.7f,1,65);
        assertTrue(m.strength(0)<first*.15f);assertTrue(m.strength(1)>0);
        m.update(235,.65f,.1f,1,65);
        assertEquals(0,m.strength(0),0);assertEquals(0,m.strength(1),0);
        m.update(250,1,1,1,100);
        assertEquals(0,m.strength(0),0);assertEquals(0,m.strength(1),0);
    }
    @Test public void stereoHighlightCrossesTheIslandWithTheSound(){
        Vfx cfg=new Vfx();cfg.flow.on=true;
        Bitmap frame=Bitmap.createBitmap(240,80,Bitmap.Config.ARGB_8888);
        VfxPainter painter=new VfxPainter();
        for(int sign:new int[]{-1,1}){
            frame.eraseColor(0);
            painter.aura(new Canvas(frame),10,10,220,60,30,Color.RED,Color.BLUE,cfg,1,1,sign,true,50);
            int count=0;
            for(int y=0;y<80;y++)for(int x=0;x<240;x++){
                if(Color.alpha(frame.getPixel(x,y))==0)continue;
                count++;
                assertTrue((x-120)*sign>0);
            }
            assertTrue(count>0);
        }
    }
    @Test public void chargeIsTransientAndSilentEdgesClear(){
        var prefs=RuntimeEnvironment.getApplication().getSharedPreferences("island",0);
        Vfx.preset(prefs,3);Vfx cfg=new Vfx();cfg.read(prefs);
        Bitmap pixels=Bitmap.createBitmap(60,800,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(pixels);
        VfxPainter painter=new VfxPainter();
        painter.edge(canvas,60,800,Color.RED,Color.BLUE,cfg,500,false,0,0,0,0,false,.5f);
        assertTrue(Color.alpha(pixels.getPixel(2,325))>0);
        pixels.eraseColor(0);
        painter.edge(canvas,60,800,Color.RED,Color.BLUE,cfg,1650,false,0,0,0,0,false,1.5f);
        assertTrue(pixels.sameAs(Bitmap.createBitmap(60,800,Bitmap.Config.ARGB_8888)));
    }
}
