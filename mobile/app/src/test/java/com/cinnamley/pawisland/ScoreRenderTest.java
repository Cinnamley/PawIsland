package com.cinnamley.pawisland;

import android.graphics.*;
import java.io.*;
import java.util.Locale;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScoreRenderTest {
    @Test public void readsOnNarrowPhonesAndHandlesCoverArt(){
        DockScore score=new DockScore();
        Bitmap b=Bitmap.createBitmap(320,104,Bitmap.Config.ARGB_8888);
        Bitmap cover=Bitmap.createBitmap(56,34,Bitmap.Config.ARGB_8888);cover.eraseColor(Color.RED);
        Canvas c=new Canvas(b);
        score.draw(c,320,104,1000,"Bên kia bờ biển có một con đường dài đến vô tận",
            "Gió nghiêng qua mái nhà",null,39,.35f,Color.CYAN,22,0,false);
        int count=0;
        for(int i=0;i<320;i++)for(int j=20;j<52;j++)if(Color.red(b.getPixel(i,j))>120)count++;
        assertTrue(count>20);
        b.eraseColor(0);
        score.draw(c,320,104,1020,"Bản thu","Ban nhạc",cover,-1,-1,Color.BLUE,18,0,false);
        int reds=0;for(int i=0;i<320;i++)if(Color.red(b.getPixel(i,46))>180&&Color.green(b.getPixel(i,46))<40)reds++;
        assertTrue(reds>30);
    }
    @Test public void silenceDoesNotMoveTheRim(){
        Vfx cfg=new Vfx();cfg.aura.on=true;cfg.flow.on=true;
        Bitmap b=Bitmap.createBitmap(256,72,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);VfxPainter painter=new VfxPainter();
        painter.aura(c,0,0,256,72,30,Color.CYAN,Color.BLUE,cfg,.68f,.3f,-.4f,true,200);
        Bitmap first=b.copy(Bitmap.Config.ARGB_8888,false);
        b.eraseColor(0);
        painter.aura(c,0,0,256,72,30,Color.CYAN,Color.BLUE,cfg,.68f,.3f,-.4f,true,700);
        assertTrue(first.sameAs(b));
    }
    @Test public void renderBottomSequence()throws Exception{
        if(!"1".equals(System.getenv("PAW_DOCK_FRAMES")))return;
        File folder=new File("build/dock-frames");folder.mkdirs();
        Bitmap b=Bitmap.createBitmap(780,384,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);
        Paint background=new Paint();
        background.setShader(new LinearGradient(0,0,780,384,0xff1e303b,0xff0b1017,Shader.TileMode.CLAMP));
        DockScore score=new DockScore();WaterSurface water=new WaterSurface();water.chevrons=true;
        String[] text={"Mưa trên mái hiên","Ngoài kia đèn vừa lên","Em bước qua phố nhỏ",""};
        for(int i=0;i<180;i++){
            long t=Math.round(i*1000/30f);
            float bass=(float)Math.exp(-(t%500)/117.)*(i%30<15?.96f:.48f);
            c.drawRect(0,0,780,384,background);
            c.save();c.scale(2,2);
            int n=i/60;
            score.draw(c,390,192,t,text[n],text[n+1],null,(i%60)/60f*text[n].length(),
                .36f+t/192000f,0xff82ebd0,18,12,true);
            c.restore();
            water.field.advance(t,bass,0,1,0,1);
            c.save();c.translate(0,360);
            water.draw(c,780,24,0xff82ebd0,0xff6e9fd9,(float)Math.sqrt(water.field.energy));
            c.restore();
            try(FileOutputStream out=new FileOutputStream(new File(folder,String.format(Locale.ROOT,"%03d.png",i)))){
                assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));
            }
        }
    }
}
