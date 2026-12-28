package com.cinnamley.pawisland;

import android.graphics.Bitmap;
import java.nio.ByteBuffer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LiveInvertTest {
    @Test public void refreshesWithinOneLineWithoutRestartingSlash(){
        assertFalse(LiveInvert.due(1049,1000,false));
        assertTrue(LiveInvert.due(1050,1000,false));
        assertTrue(LiveInvert.due(1001,1000,true));
        SlashBeat.Hit hit=new SlashBeat.Hit(1000,2);
        Bitmap pixels=Bitmap.createBitmap(4,4,Bitmap.Config.ARGB_8888);
        SlashCapture.Frame a=new SlashCapture.Frame(pixels,hit,.2f,.3f);
        SlashCapture.Frame b=new SlashCapture.Frame(pixels,hit,.2f,.3f);
        assertEquals(1000,a.start);
        assertEquals(a.start,b.start);
    }
    @Test public void swipeUpdatesCoveredPixelsAndHonorsRowPadding(){
        LiveInvert.Samples samples=new LiveInvert.Samples();
        Lrc.Line cue=new Lrc.Line(0,"Same cue");
        byte[] mask=new byte[12*20];
        mask[10*12+6]=(byte)255;
        LiveInvert previous=null;
        for(int rgb:new int[]{0xf4dac0,0x152639,0x257ae3}){
            ByteBuffer buf=ByteBuffer.allocate(20*56+4);
            buf.position(4);
            for(int y=0;y<20;y++)for(int x=0;x<12;x++){
                int screen=y==10&&x==6?0xffffff-rgb:rgb;
                buf.putInt(4+y*56+x*4,(screen<<8)|255);
            }
            LiveInvert map=new LiveInvert(12,20,mask,1000,cue,null);
            Bitmap result=samples.band(buf,56,12,20,6,14,map,previous);
            assertEquals(0xff000000|rgb,result.getPixel(6,4));
            assertEquals(0xff000000|rgb,result.getPixel(0,1));
            assertEquals(4,buf.position());
            previous=map;
        }
    }
    @Test public void restoresGradientBehindPreviousGlyph(){
        int[] rgb={0xff102030,0xffffffff,0xff304050};
        LiveInvert.repair(rgb,1,3,new byte[]{0,1,0});
        assertEquals(0xff203040,rgb[1]);
    }
}
