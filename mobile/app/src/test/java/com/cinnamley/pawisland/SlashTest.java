package com.cinnamley.pawisland;

import android.graphics.*;
import java.nio.ByteBuffer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SlashTest {
    @Test public void chorusAndManualSelection(){
        var auto=Lrc.parse("[00:01]Echo\n[00:11]Echo");
        assertFalse(auto.get(0).special);assertTrue(auto.get(1).special);
        var manual=Lrc.parse("[00:01]Echo\n[00:11]Echo\n[00:15]★ Shine");
        assertFalse(manual.get(1).special);assertTrue(manual.get(2).special);
        assertEquals("Shine",manual.get(2).text);
    }
    @Test public void clockIsIndependentOfSoundAndSkipsDroppedFrames(){
        SlashBeat beat=new SlashBeat();
        assertFalse(beat.poll(0,120).reverse);
        assertNull(beat.poll(499,120));
        assertTrue(beat.poll(500,120).reverse);
        assertNotNull(beat.poll(5400,120));
        assertNull(beat.poll(5401,120));
        assertNotNull(beat.poll(5500,120));
        assertNotNull(beat.poll(5550,240));
        assertNull(beat.poll(5799,240));
        assertNotNull(beat.poll(5800,240));
    }
    @Test public void cropIgnoresPaddingAndPreservesSourcePosition(){
        ByteBuffer input=ByteBuffer.allocate(30);
        for(int i=0;i<30;i++)input.put((byte)i);
        input.flip();input.position(2);
        assertArrayEquals(new byte[]{10,11,12,13,26,27,28,29},
            SlashCapture.crop(input,16,2,1,2).array());
        assertEquals(2,input.position());
    }
    @Test public void negativeIsClippedMirroredAndExpires(){
        int w=600,h=400,bg=0xff204060;
        Bitmap src=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        src.eraseColor(bg);
        SlashPainter painter=new SlashPainter();

        RectF bounds=new RectF(0,0,w,h);
        for(boolean right:new boolean[]{false,true}){
            SlashBeat.Hit hit=new SlashBeat.Hit(0,right?1:0);
            Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(out);
            painter.paint(c,src,bounds,w,h,hit,.42f);
            int changed=0;
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                if(Color.alpha(out.getPixel(x,y))>0)changed++;
            }
            assertTrue(changed>100&&changed<w*h/8);
            assertEquals(0,out.getPixel(w/2,h-1));
            assertInverted(bg,out.getPixel(w/2,Math.round(h*hit.center)));
            out.eraseColor(Color.TRANSPARENT);
            painter.paint(c,src,bounds,w,h,hit,1);
            assertEquals(0,out.getPixel(w/2,Math.round(h*hit.center)));
        }
    }

    private static void assertInverted(int bg,int pixel){
        assertEquals(255,Color.alpha(pixel));
        for(int shift:new int[]{0,8,16}){
            int original=(bg>>shift)&255;
            float actual=.79f*((pixel>>shift)&255)+.21f*original;
            float target=Math.max(.21f*original,Math.min(255-original,.79f*255+.21f*original));
            assertEquals(target,actual,1.5f);
        }
    }
    @Test public void glyphAndStrokeAgreeAfterWindowCompositing(){
        for(int bg:new int[]{Color.BLACK,Color.WHITE,0xff4080bf,0xffdd2255}){
            Bitmap src=Bitmap.createBitmap(100,100,Bitmap.Config.ARGB_8888);
            src.eraseColor(bg);
            Bitmap out=Bitmap.createBitmap(100,100,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(out);
            int layer=c.saveLayer(0,0,100,100,null);
            c.drawRect(20,10,80,90,new Paint());
            c.drawBitmap(src,0,0,InvertColor.maskFill());
            c.restoreToCount(layer);
            int glyph=out.getPixel(50,50);
            assertInverted(bg,glyph);
            assertEquals(0,out.getPixel(1,1));
            out.eraseColor(Color.TRANSPARENT);
            new SlashPainter().paint(c,src,new RectF(0,0,100,100),100,100,new SlashBeat.Hit(0,0),.42f);
            assertEquals(glyph,out.getPixel(50,17));
        }
    }
}
