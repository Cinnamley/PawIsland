package com.cinnamley.pawisland;

import android.app.Activity;
import android.graphics.*;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;
import java.io.*;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Replay project audio through production transforms and both native panels.
 * The decoder and fixture live exclusively in the test source set. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WaveReplayTest {
    private static final int RATE=44100,FPS=30;
    private static byte[] decode(int seconds)throws Exception{
        byte[] pcm=new byte[RATE*seconds];int n=0;
        try(InputStream in=new BufferedInputStream(new FileInputStream("../../demo/PaperMoon.mp3"))){
            Bitstream stream=new Bitstream(in);
            Decoder decoder=new Decoder();
            Header header;
            while(n<pcm.length&&(header=stream.readFrame())!=null){
                SampleBuffer data=(SampleBuffer)decoder.decodeFrame(header,stream);
                assertEquals(RATE,data.getSampleFrequency());
                int channels=data.getChannelCount();
                for(int i=0;i<data.getBufferLength()&&n<pcm.length;i+=channels){
                    int mono=0;
                    for(int k=0;k<channels;k++)mono+=data.getBuffer()[i+k];
                    pcm[n++]=(byte)(128+(mono/channels>>8));
                }
                stream.closeFrame();
            }
            stream.close();
        }
        assertEquals(pcm.length,n);
        return pcm;
    }
    private static void field(IslandView v,String key,Object value)throws Exception{
        var f=IslandView.class.getDeclaredField(key);
        f.setAccessible(true);f.set(v,value);
    }
    private static void prepare(IslandView v,boolean open)throws Exception{
        field(v,"open",open);field(v,"actions",0xffffL);
        field(v,"title","Paper Moon");field(v,"artist","PawIsland");
        field(v,"playing",true);field(v,"rate",1f);field(v,"position",0L);clock(v,0,false);field(v,"duration",42000L);
        var field=IslandView.class.getDeclaredField("lyrics");field.setAccessible(true);
        TrackLyrics lyrics=(TrackLyrics)field.get(v);
        lyrics.lines=Lrc.parse("[00:00.00]<00:00.00>Gấp <00:00.42>một <00:00.96>vầng <00:01.41>trăng <00:02.16>bằng <00:02.72>giấy\n[00:03.75]Thả lên trời đêm nay\n[00:07.50]Mây trôi ngang ô cửa");
        v.lyricsChanged();
    }
    private static void idle(int ms){
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);
    }
    private static void paint(Canvas c,View v,int x,int y){
        c.save();c.translate(x,y);v.draw(c);c.restore();
    }
    // The two canvases are painted sequentially. During a release even one
    // millisecond changes the expected brightness. Bound each draw by its clock.
    private static void paintAndCheck(Canvas c,IslandView v,int y,SoundScene scene,Rhythm.Frame frame){
        long start=SystemClock.elapsedRealtime();
        paint(c,v,0,y);
        long end=SystemClock.elapsedRealtime();
        float brightest=frame.light(start,1),dimmest=frame.light(end,1);
        assertTrue("brightness "+scene.light+" outside "+dimmest+".."+brightest,
            scene.light<=brightest+.00001f&&scene.light>=dimmest-.00001f);
    }
    @Test public void replayMusicOnBothSurfaces()throws Exception{
        boolean export="1".equals(System.getenv("PAW_WAVE_FRAMES"));
        int count=export?225:24;
        byte[] input=decode(export?8:1);
        byte[] window=new byte[1024],fft=new byte[1024];
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();
        a.getSharedPreferences("placement",0).edit().putBoolean("cameraDock",false).putBoolean("spectrum",true).apply();
        a.getSharedPreferences("island",0).edit().putBoolean("dance",false).apply();
        PetView.load(a.getAssets());
        FrameLayout host=new FrameLayout(a);a.setContentView(host);
        IslandView full=new IslandView(a,true,null),mini=new IslandView(a,true,null);
        host.addView(full,new FrameLayout.LayoutParams(-1,585));
        host.addView(mini,new FrameLayout.LayoutParams(-1,132));
        EdgeLights edges=new EdgeLights(a);
        EdgeLights.Strip left=new EdgeLights.Strip(a,false,edges),right=new EdgeLights.Strip(a,true,edges);
        for(EdgeLights.Strip edge:new EdgeLights.Strip[]{left,right}){
            edge.colors(SoundScene.primary(1,0),SoundScene.secondary(1,0));
            edge.layout(0,0,36,950);
        }
        try{
            idle(80);prepare(full,true);prepare(mini,false);idle(100);
            assertEquals(585,full.getHeight());assertEquals(132,mini.getHeight());
            PcmSpectrum spectrum=new PcmSpectrum(1024);
            Rhythm analyser=new Rhythm();
            Bitmap b=Bitmap.createBitmap(780,950,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(b);
            Paint background=new Paint(),type=new Paint(Paint.ANTI_ALIAS_FLAG);
            background.setShader(new LinearGradient(0,0,570,950,
                new int[]{0xff253044,0xff171c30,0xff152735},null,Shader.TileMode.CLAMP));
            type.setTypeface(Typeface.create("sans-serif-medium",0));
            File frames=new File("build/wave-frames");if(export)frames.mkdirs();
            File images=new File("build/island-previews");images.mkdirs();
            float brightest=0,dimmest=1;
            int previous=0;
            clock(full,0,true);clock(mini,0,true);
            var sceneField=IslandView.class.getDeclaredField("scene");sceneField.setAccessible(true);
            SoundScene compact=(SoundScene)sceneField.get(mini),player=(SoundScene)sceneField.get(full);
            for(int i=0;i<count;i++){
                int style=export?i/75:i/8;
                if(i%(export?75:8)==0){
                    a.getSharedPreferences("island",0).edit().putInt("waveStyle",style).apply();
                    full.styleChanged();mini.styleChanged();
                }
                int time=i*1000/FPS;idle(time-previous);previous=time;
                System.arraycopy(input,i*RATE/FPS,window,0,window.length);
                spectrum.transform(window,fft);
                long now=SystemClock.elapsedRealtime();
                OutputSpectrum.latest=analyser.sample(fft,window,RATE,now);
                c.drawRect(0,0,b.getWidth(),b.getHeight(),background);
                paint(c,left,0,0);paint(c,right,744,0);
                type.setTextSize(28);type.setColor(0xffeaf3ff);type.setTextAlign(Paint.Align.LEFT);
                c.drawText("PawIsland",51,66,type);
                type.setTextSize(23);type.setColor(0xff9aecd9);type.setTextAlign(Paint.Align.RIGHT);
                c.drawText("Wave 2D   /   "+Wave2D.STYLES[style],729,66,type);
                paintAndCheck(c,full,106,player,OutputSpectrum.latest);
                paintAndCheck(c,mini,755,compact,OutputSpectrum.latest);
                assertEquals(style,player.wave.style);
                assertEquals(style,compact.wave.style);
                brightest=Math.max(brightest,compact.light);
                dimmest=Math.min(dimmest,compact.light);
                if(i==5*FPS){
                    var caption=IslandView.class.getDeclaredField("caption");caption.setAccessible(true);
                    assertEquals("Thả lên trời đêm nay",caption.get(full));
                    assertEquals(caption.get(full),caption.get(mini));
                }
                if(i==12){
                    assertTrue(compact.wave.motion.level>.01f);
                    try(FileOutputStream out=new FileOutputStream(new File(images,"replay.png"))){
                        b.compress(Bitmap.CompressFormat.PNG,100,out);
                    }
                }
                if(export)try(FileOutputStream out=new FileOutputStream(
                    new File(frames,String.format(Locale.ROOT,"frame-%03d.jpg",i)))){
                    b.compress(Bitmap.CompressFormat.JPEG,96,out);
                }
            }
            assertTrue("dynamic bass",brightest-dimmest>.12f);
            OutputSpectrum.latest=null;paint(c,mini,0,0);
            assertEquals(0,compact.light,0);assertEquals(0,compact.wave.motion.level,0);
        }finally{OutputSpectrum.latest=null;full.destroy();mini.destroy();}
    }
    private static void clock(IslandView view,long position,boolean running)throws Exception{
        var f=IslandView.class.getDeclaredField("playback");
        f.setAccessible(true);
        long now=android.os.SystemClock.elapsedRealtime();
        ((PlaybackClock)f.get(view)).update(true,position,now,1f,running,now,0);
    }
}
