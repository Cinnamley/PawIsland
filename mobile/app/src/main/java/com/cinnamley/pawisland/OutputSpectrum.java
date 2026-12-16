package com.cinnamley.pawisland;

import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.audiofx.Visualizer;
import android.os.*;
import java.util.Arrays;

final class OutputSpectrum {
    private final HandlerThread thread=new HandlerThread("paw-spectrum");
    private final Handler worker;
    private final AudioManager audio;
    private final PowerManager power;
    private final Context context;
    private Visualizer effect;
    private byte[] fft;
    private int hz;
    private boolean running;
    static volatile String status="";
    static volatile String latest;
    static volatile long sampled;

    OutputSpectrum(Context c){
        context=c;
        audio=c.getSystemService(AudioManager.class);
        power=c.getSystemService(PowerManager.class);
        thread.start();
        worker=new Handler(thread.getLooper());
    }
    void sync(){
        boolean wanted=context.getSharedPreferences("placement",0).getBoolean("spectrum",false)
            && context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
            && power.isInteractive() && audio.isMusicActive();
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
        try{
            if(effect==null){
                effect=new Visualizer(0);
                int size=Visualizer.getCaptureSizeRange()[1];
                if(effect.setCaptureSize(size)!=Visualizer.SUCCESS || effect.setEnabled(true)!=Visualizer.SUCCESS)
                    throw new IllegalStateException();
                fft=new byte[size];
                hz=effect.getSamplingRate()/1000;
                if(hz<=0)throw new IllegalStateException();
            }
            if(effect.getFft(fft)!=Visualizer.SUCCESS)throw new IllegalStateException();
            int[] bands=Bands.levels(fft,hz);
            boolean signal=false;
            for(int level:bands)if(level>0){signal=true;break;}
            status=signal?"Đang nhận sóng nhạc":"Chưa có tín hiệu âm thanh";
            latest=Arrays.toString(bands);
            sampled=SystemClock.elapsedRealtime();
            worker.postDelayed(thisRead,33);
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
        latest=null;
        status="";
    }
    void close(){
        worker.removeCallbacksAndMessages(null);
        worker.post(this::release);
        thread.quitSafely();
    }
}
