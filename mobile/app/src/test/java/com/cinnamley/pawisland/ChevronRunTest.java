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
public class ChevronRunTest {
    @Test public void rightwardAndIndependent(){
        WaterField f=new WaterField();
        f.advance(0,1,0,1,0,1);
        f.advance(160,0,0,1,0,1);
        float before=ChevronRun.tip(f.travel(0),390,9);
        f.advance(220,.9f,0,1,0,1);
        assertEquals(2,f.hits.count);
        assertTrue(ChevronRun.tip(f.travel(1),390,9)>before);
        assertTrue(ChevronRun.tip(f.travel(0),390,9)<0);
        for(int n=1;n<=100;n++)
            assertTrue(ChevronRun.tip(n*.01f,390,9)>ChevronRun.tip((n-1)*.01f,390,9));
    }
    @Test public void threeMarksThenSilence(){
        WaterSurface s=new WaterSurface();s.chevrons=true;
        Bitmap b=Bitmap.createBitmap(390,32,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.translate(0,16);
        s.field.advance(0,1,0,1,0,1);s.field.advance(230,.96f,0,1,0,1);
        s.draw(c,390,12,Color.CYAN,Color.BLUE,1);
        int marks=0;
        boolean lit=false;
        for(int i=0;i<390;i++){
            boolean next=Color.alpha(b.getPixel(i,16))>60;
            if(next&&!lit)marks++;
            lit=next;
            assertEquals(0,b.getPixel(i,0));
        }
        assertEquals(3,marks);
        s.field.advance(600,.96f,0,1,0,1);
        b.eraseColor(0);s.draw(c,390,12,Color.CYAN,Color.BLUE,1);
        assertTrue(b.sameAs(Bitmap.createBitmap(390,32,Bitmap.Config.ARGB_8888)));
    }
    @Test public void upwardThreeMarksAlongCenterThenSilence(){
        WaterSurface s=new WaterSurface();s.chevrons=true;
        Bitmap b=Bitmap.createBitmap(390,64,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);
        s.field.advance(0,1,0,1,0,1);s.field.advance(230,.96f,0,1,0,1);
        s.drawUpward(c,390,64,Color.CYAN,Color.BLUE,1);
        int marks=0;
        boolean lit=false;
        for(int y=0;y<64;y++){
            boolean next=Color.alpha(b.getPixel(195,y))>60;
            if(next&&!lit)marks++;
            lit=next;
            assertEquals(0,b.getPixel(0,y));
            assertEquals(0,b.getPixel(389,y));
        }
        assertEquals(3,marks);
        s.field.advance(600,.96f,0,1,0,1);
        b.eraseColor(0);s.drawUpward(c,390,64,Color.CYAN,Color.BLUE,1);
        assertTrue(b.sameAs(Bitmap.createBitmap(390,64,Bitmap.Config.ARGB_8888)));
    }
    @Test public void canSwitchBackToWater(){
        var p=RuntimeEnvironment.getApplication().getSharedPreferences("chevron-test",0);
        Vfx cfg=new Vfx();cfg.read(p);assertTrue(cfg.chevrons);
        p.edit().putInt("bassShape",1).apply();cfg.read(p);assertFalse(cfg.chevrons);
    }
}
