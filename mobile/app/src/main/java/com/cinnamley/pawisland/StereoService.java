package com.cinnamley.pawisland;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.projection.*;
import android.os.*;

/** One user-authorized screen and stereo playback session. No microphone or file output. */
@android.annotation.TargetApi(29)
public final class StereoService extends Service {
    static volatile StereoBass.Levels latest;
    static boolean active,selected;
    static ScreenFeed feed;
    static boolean contentVisible=true;
    static String status="";
    private final Handler main=new Handler(Looper.getMainLooper());
    private volatile boolean stopped;
    private MediaProjection projection;
    private final MediaProjection.Callback callback=new MediaProjection.Callback(){
        @Override public void onStop(){finishSession();}
        @Override public void onCapturedContentResize(int w,int h){
            if(!stopped&&feed!=null)try{feed.resize(w,h);}catch(RuntimeException e){screenFailed();}
        }
        @Override public void onCapturedContentVisibilityChanged(boolean visible){
            if(stopped)return;
            contentVisible=visible;
            if(!visible&&feed!=null)feed.clear();
            IslandService.syncEffects();
        }
    };
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);
        if(Build.VERSION.SDK_INT<34&&!stopped&&feed!=null)try{feed.resizeForDisplay();}catch(RuntimeException e){screenFailed();}
    }
    private void screenFailed(){
        if(stopped)return;
        status="Không đọc được khung hình. Chạm Glitch 2 để thử lại.";
        finishSession();
    }
    private void finishSession(){
        if(stopped)return;
        synchronized(StereoService.class){stopped=true;latest=null;}
        contentVisible=false;
        IslandService.syncEffects();
        if(feed!=null){feed.close();feed=null;}
        stopSelf();
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(IslandService.ambientActive()||intent==null||"stop".equals(intent.getAction())){finishSession();return START_NOT_STICKY;}
        if(active)return START_NOT_STICKY;
        try{
            getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("stereo","PawIsland Glitch 2",NotificationManager.IMPORTANCE_LOW));
            PendingIntent end=PendingIntent.getService(this,42,new Intent(this,StereoService.class)
                .setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
            Notification n=new Notification.Builder(this,"stereo").setSmallIcon(R.drawable.ic_paw)
                .setContentTitle("Glitch 2 · Đang đọc màn hình và âm thanh")
                .setContentText("Chạm để dừng").setContentIntent(end).setOngoing(true).build();
            startForeground(42,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            Intent token=intent.getParcelableExtra("grant");
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,token);
            projection.registerCallback(callback,main);
            selected=true;status="";contentVisible=true;
            feed=new ScreenFeed(this,this::screenFailed);
            try{feed.start(projection);}catch(RuntimeException e){screenFailed();return START_NOT_STICKY;}
            active=true;
            AudioPlaybackCaptureConfiguration capture=new AudioPlaybackCaptureConfiguration.Builder(projection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build();
            new Thread(()->read(capture),"paw-stereo").start();
        }catch(RuntimeException e){failed();}
        return START_NOT_STICKY;
    }
    private void failed(){
        if(stopped)return;
        status="Không mở được âm thanh stereo. Chạm Glitch 2 để thử lại.";
        finishSession();
    }
    private void read(AudioPlaybackCaptureConfiguration capture){
        AudioRecord record=null;
        short[] pcm=new short[StereoBass.FRAMES*2];
        try{
            AudioFormat format=new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(StereoBass.RATE).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build();
            int min=AudioRecord.getMinBufferSize(StereoBass.RATE,AudioFormat.CHANNEL_IN_STEREO,AudioFormat.ENCODING_PCM_16BIT);
            if(min<=0)throw new IllegalStateException();
            record=new AudioRecord.Builder().setAudioFormat(format).setBufferSizeInBytes(Math.max(min,pcm.length*8))
                .setAudioPlaybackCaptureConfig(capture).build();
            StereoBass bass=new StereoBass();
            record.startRecording();
            if(record.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException();
            while(!stopped){
                int offset=0;
                while(offset<pcm.length&&!stopped){
                    int n=record.read(pcm,offset,pcm.length-offset,AudioRecord.READ_BLOCKING);
                    if(n<=0)throw new IllegalStateException();
                    offset+=n;
                }
                if(stopped)break;
                StereoBass.Levels frame=bass.sample(pcm,SystemClock.elapsedRealtime());
                synchronized(StereoService.class){if(!stopped)latest=frame;}
            }
        }catch(RuntimeException e){main.post(this::failed);}
        finally{
            java.util.Arrays.fill(pcm,(short)0);
            if(record!=null)record.release();
        }
    }
    @Override public void onDestroy(){
        synchronized(StereoService.class){stopped=true;latest=null;}
        active=false;contentVisible=false;
        IslandService.syncEffects();
        if(feed!=null){feed.close();feed=null;}
        if(selected&&status.isEmpty())status="Glitch 2 đã dừng. Chạm để cấp quyền lại.";
        if(projection!=null){
            projection.unregisterCallback(callback);
            projection.stop();
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
