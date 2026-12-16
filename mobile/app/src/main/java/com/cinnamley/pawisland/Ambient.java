package com.cinnamley.pawisland;

import android.content.*;
import android.media.*;
import java.util.Random;

/** Preview and overlay share one output. A saved mix never starts playback by itself. */
final class Ambient {
    private static Ambient instance;
    static synchronized Ambient shared(Context context){
        if(instance==null)instance=new Ambient(context.getApplicationContext());
        return instance;
    }
    static void endSession(){if(instance!=null)instance.stop();}
    static final int[][] PRESETS={{76,0,28,12},{0,86,17,30},{15,0,68,49}};
    private final SharedPreferences prefs;
    private volatile int[] levels={76,0,28,12,35};
    private volatile Thread thread;
    private final Object output=new Object();
    private Ambient(Context context){
        prefs=context.getSharedPreferences("ambience",0);
        for(int i=0;i<levels.length;i++)levels[i]=SoundMix.limit(prefs.getInt("gain"+i,levels[i]));
    }
    int level(int i){return levels[i];}
    void level(int i,int n){
        int[] copy=levels.clone();
        copy[i]=SoundMix.limit(n);levels=copy;
    }
    void save(){
        SharedPreferences.Editor edit=prefs.edit();
        for(int i=0;i<levels.length;i++)edit.putInt("gain"+i,levels[i]);
        edit.apply();
        if(!SoundMix.audible(levels))stop();
    }
    void preset(int n){
        int[] copy=levels.clone();
        System.arraycopy(PRESETS[n],0,copy,0,SoundMix.LAYERS);
        levels=copy;save();start();
    }
    boolean playing(){return thread!=null;}
    synchronized void stop(){thread=null;}
    synchronized boolean start(){
        if(!SoundMix.audible(levels))return false;
        if(thread==null){
            thread=new Thread(this::play,"paw-ambience");
            thread.start();
        }
        return true;
    }
    private void play(){
        // Wait for a previous stream to release its device, even after rapid taps.
        synchronized(output){
            if(thread!=Thread.currentThread())return;
            int hz=SoundMix.HZ;
            short[] data=new short[480];
            SoundMix mix=new SoundMix(new Random());
            AudioTrack player=null;
            try{
                player=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(hz).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(Math.max(3840,AudioTrack.getMinBufferSize(hz,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT))).build();
                player.play();
                while(thread==Thread.currentThread()){
                    mix.fill(data,levels);
                    int offset=0;
                    while(offset<data.length&&thread==Thread.currentThread()){
                        int count=player.write(data,offset,data.length-offset);
                        if(count<=0)return;
                        offset+=count;
                    }
                }
            }catch(RuntimeException e){android.util.Log.w("PawIsland","Ambient output",e);}
            finally{
                if(player!=null)player.release();
                synchronized(this){if(thread==Thread.currentThread())thread=null;}
            }
        }
    }
}
