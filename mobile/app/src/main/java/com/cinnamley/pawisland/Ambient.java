package com.cinnamley.pawisland;

import android.media.*;
import java.util.Random;

// Local noise synthesis; only one user-started mixer across preview and overlay.
final class Ambient {
    private static volatile Ambient owner;
    private volatile Thread thread;
    volatile int mode;
    volatile float volume=.35f;
    void stop(){thread=null;mode=0;if(owner==this)owner=null;}
    void play(int choice){
        if(mode==choice){stop();return;}
        if(owner!=null)owner.stop();
        owner=this;mode=choice;
        thread=new Thread(()->mix(choice),"paw-ambience");
        thread.start();
    }
    private void mix(int choice){
        int hz=24000;
        short[] data=new short[960];
        Random random=new Random();
        AudioTrack player=null;
        try{
            player=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(hz).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(Math.max(7680,AudioTrack.getMinBufferSize(hz,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT))).build();
            player.play();
            float brown=0,pink=0,crackle=0;
            long n=0;
            while(thread==Thread.currentThread()){
                float gain=volume;
                for(int i=0;i<data.length;i++,n++){
                    float white=random.nextFloat()*2-1;
                    brown=.98f*brown+.04f*white;pink=.87f*pink+.13f*white;
                    if(choice==2&&random.nextFloat()<.0009f)crackle=white;
                    crackle*=.956f;
                    double value=choice==1?pink+.13f*white:choice==2?brown+crackle:
                        choice==3?brown*(1+.45*Math.sin(n/15500.0)):brown;
                    data[i]=(short)(Math.max(-1,Math.min(1,value))*gain*17000);
                }
                if(player.write(data,0,data.length)<0)break;
            }
        }catch(RuntimeException e){android.util.Log.w("PawIsland","Ambient output",e);}
        finally{if(player!=null)player.release();if(thread==Thread.currentThread())stop();}
    }
}
