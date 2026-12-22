package com.cinnamley.pawisland;

import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.audiofx.Visualizer;
import android.os.*;

final class OutputSpectrum {
    private final HandlerThread thread=new HandlerThread("paw-spectrum");
    private final Handler worker;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Runnable onReady;
    private boolean listening,closed;
    private final AudioManager.AudioPlaybackCallback playback=new AudioManager.AudioPlaybackCallback(){
        @Override public void onPlaybackConfigChanged(java.util.List<android.media.AudioPlaybackConfiguration> changes){
            sync();
        }
    };
    private final AudioManager audio;
    private final PowerManager power;
    private final Context context;
    private Visualizer effect;
    private byte[] fft,waveform;
    private int hz;
    private volatile boolean running;
    static volatile String status="";
    private Rhythm rhythm;
    private PcmSpectrum spectrum;
    static volatile Rhythm.Frame latest;

    OutputSpectrum(Context c,Runnable onReady){
        context=c;this.onReady=onReady;
        audio=c.getSystemService(AudioManager.class);
        power=c.getSystemService(PowerManager.class);
        thread.start();
        worker=new Handler(thread.getLooper());
    }
    void sync(){
        if(closed)return;
        boolean enabled=context.getSharedPreferences("placement",0).getBoolean("spectrum",false)
            && context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
            && power.isInteractive()&&!IslandService.ambientActive();
        // Wake on playback start. The service tick remains a fallback for OEMs
        // that suppress playback callbacks or change routes mid-song.
        if(enabled&&!listening){
            try{audio.registerAudioPlaybackCallback(playback,ui);listening=true;}
            catch(RuntimeException ignored){}
        }else if(!enabled)unlisten();
        boolean wanted=enabled&&audio.isMusicActive();
        if(wanted==running)return;
        running=wanted;
        worker.post(()->{
            worker.removeCallbacks(thisRead);
            release();
            if(wanted)read();
        });
    }
    private final Runnable thisRead=this::read;
    private void read(){
        if(!running)return;
        try{
            if(effect==null){
                effect=new Visualizer(0);
                int size=Visualizer.getCaptureSizeRange()[1];
                if(effect.setCaptureSize(size)!=Visualizer.SUCCESS || effect.setEnabled(true)!=Visualizer.SUCCESS)
                    throw new IllegalStateException();
                fft=new byte[size];waveform=new byte[size];
                rhythm=new Rhythm();spectrum=new PcmSpectrum(size);
                hz=effect.getSamplingRate()/1000;
                if(hz<=0)throw new IllegalStateException();
            }
            boolean captured=false,pcm=false;
            Rhythm.Frame frame;
            try{
                try{captured=effect.getWaveForm(waveform)==Visualizer.SUCCESS;}
                catch(RuntimeException unsupported){ /* Try native FFT below. */ }
                if(captured)pcm=spectrum.transform(waveform,fft);
                if(!pcm){
                    boolean nativeFft=false;
                    try{nativeFft=effect.getFft(fft)==Visualizer.SUCCESS;}
                    catch(RuntimeException unsupported){ /* A silent waveform is valid. */ }
                    if(!nativeFft){
                        if(!captured)throw new IllegalStateException();
                        java.util.Arrays.fill(fft,(byte)0);
                    }
                }
                frame=rhythm.sample(fft,pcm?waveform:null,hz,SystemClock.elapsedRealtime());
            }finally{java.util.Arrays.fill(waveform,(byte)0);}
            if(!running)return;
            boolean signal=false;
            for(int level:frame.levels)if(level>0){signal=true;break;}
            status=signal?(pcm?"Wave 2D · Đang nhận âm thanh":"Wave 2D · Đang dùng phổ âm"):"Chưa có tín hiệu âm thanh";
            Rhythm.Frame old=latest;
            latest=frame;
            if(old==null||!old.fresh(frame.sampled))ui.post(onReady);
            worker.postDelayed(thisRead,24);
        }catch(RuntimeException error){
            release();
            status="Không đọc được đầu ra âm thanh trên thiết bị này";
            worker.postDelayed(thisRead,5000);
        }
    }
    private void release(){
        if(effect!=null){
            try{effect.release();}catch(RuntimeException ignored){}
            effect=null;
        }
        waveform=null;fft=null;rhythm=null;spectrum=null;
        latest=null;
        status="";
    }
    private void unlisten(){
        if(!listening)return;
        listening=false;
        try{audio.unregisterAudioPlaybackCallback(playback);}catch(RuntimeException ignored){}
    }
    void close(){
        closed=true;running=false;unlisten();ui.removeCallbacks(onReady);
        worker.removeCallbacksAndMessages(null);
        worker.post(this::release);
        thread.quitSafely();
    }
}
