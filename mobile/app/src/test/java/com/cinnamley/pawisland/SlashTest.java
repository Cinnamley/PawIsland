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
    private static StereoBass.Levels sample(long at,float l,float r){
        return new StereoBass.Levels(at,l,r,0,0,0,0);
    }
    @Test public void onlyFreshAttacksTriggerAndBothWindowsShareTheBeat(){
        SlashBeat beat=new SlashBeat();
        assertNull(beat.poll(sample(1,1,1),150,1));
        assertNull(beat.poll(sample(180,0,0),180,1));
        SlashBeat.Hit first=beat.poll(sample(200,.7f,.05f),200,1);
        assertTrue(first.left>0);assertEquals(0,first.right,0);
        assertNull(beat.poll(sample(200,.7f,.05f),201,1));
        assertNull(beat.poll(sample(220,.7f,.9f),220,1));
        for(long t=240;t<800;t+=20)assertNull(beat.poll(sample(t,.7f,.9f),t,1));
        assertNull(beat.poll(sample(800,0,0),800,1));
        SlashBeat.Hit next=beat.poll(sample(820,0,.23f),820,1.5f);
        assertEquals(0,next.left,0);assertTrue(next.right>0);
        assertNotEquals(first.upward,next.upward);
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
        int w=80,h=600,bg=0xff204060;
        Bitmap src=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        src.eraseColor(bg);
        SlashPainter painter=new SlashPainter();
        SlashBeat.Hit hit=new SlashBeat.Hit(0,1,1,0);
        RectF bounds=new RectF(0,0,w,h);
        for(boolean right:new boolean[]{false,true}){
            Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(out);
            painter.paint(c,src,bounds,w,h,right,hit,.25f);
            int changed=0;
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                if(out.getPixel(x,y)==0xffdfbf9f)changed++;
            }
            assertTrue(changed>100&&changed<w*h/8);
            assertEquals(0,out.getPixel(w/2,h-1));
            assertEquals(0xffdfbf9f,out.getPixel(right?51:28,157));
            out.eraseColor(Color.TRANSPARENT);
            painter.paint(c,src,bounds,w,h,right,hit,1);
            assertEquals(0,out.getPixel(right?51:28,157));
        }
    }
}
