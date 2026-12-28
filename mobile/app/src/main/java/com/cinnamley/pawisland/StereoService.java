package com.cinnamley.pawisland;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.projection.*;
import android.os.*;

/** Playback PCM by default. Only a separate Slash grant enables screen sampling. */
@android.annotation.TargetApi(29)
public final class StereoService extends Service {
    static volatile StereoBass.Levels latest;
    static volatile TempoTracker.Pulse tempo;
    static boolean active;
    static SlashCapture slash;
    private void closeSlash(){
        if(slash!=null){slash.close();slash=null;}
    }
    static String status="";
    private final Handler main=new Handler(Looper.getMainLooper());
    private volatile boolean stopped;
    private MediaProjection projection;
    private final MediaProjection.Callback callback=new MediaProjection.Callback(){
        @Override public void onStop(){finishSession();}
    };
    private void finishSession(){
        if(stopped)return;
        synchronized(StereoService.class){stopped=true;latest=null;tempo=null;}
        closeSlash();
        active=false;
        IslandService.syncEffects();
        stopSelf();
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(IslandService.ambientActive()||intent==null||"stop".equals(intent.getAction())){finishSession();return START_NOT_STICKY;}
        if(active)return START_NOT_STICKY;
        try{
            getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("stereo","PawIsland Audio 3D",NotificationManager.IMPORTANCE_LOW));
            PendingIntent end=PendingIntent.getService(this,42,new Intent(this,StereoService.class)
                .setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
            boolean withSlash=intent.getBooleanExtra("slash",false);
            Notification n=new Notification.Builder(this,"stereo").setSmallIcon(R.drawable.ic_paw)
                .setContentTitle(withSlash?"Slash · Đang chia sẻ màn hình và âm thanh":"Audio 3D · Đang phân tích âm thanh stereo")
                .setContentText("Chạm để dừng").setContentIntent(end).setOngoing(true).build();
            startForeground(42,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            Intent token=intent.getParcelableExtra("grant");
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,token);
            projection.registerCallback(callback,main);
            status="";
            if(withSlash)slash=new SlashCapture(this,projection,()->{
                status="Không đọc được hình cho Slash. Chọn lại Slash hoặc dùng Audio 3D.";
                finishSession();
            });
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
        status="Không mở được âm thanh stereo. Chạm Audio 3D để thử lại.";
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
            TempoTracker tracker=new TempoTracker();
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
                TempoTracker.Pulse pulse=tracker.read(pcm,frame.time);
                synchronized(StereoService.class){if(!stopped){latest=frame;tempo=pulse;}}
            }
        }catch(RuntimeException e){main.post(this::failed);}
        finally{
            java.util.Arrays.fill(pcm,(short)0);
            if(record!=null)record.release();
        }
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);
        if(slash!=null)slash.hide();
    }
    @Override public void onDestroy(){
        synchronized(StereoService.class){stopped=true;latest=null;tempo=null;}
        closeSlash();
        active=false;
        IslandService.syncEffects();
        if(status.isEmpty())status="Audio 3D đã dừng. Chạm để cấp quyền lại.";
        if(projection!=null){
            projection.unregisterCallback(callback);
            projection.stop();
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
