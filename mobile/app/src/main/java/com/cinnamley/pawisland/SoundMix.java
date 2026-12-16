package com.cinnamley.pawisland;

import java.util.Random;

/** 24 kHz mono. Smooth changes in the audio thread, never in a UI animation. */
final class SoundMix {
    static final int HZ=24000, LAYERS=4;
    private final Random noise;
    private final float[] gain=new float[LAYERS],target=new float[LAYERS];
    private float rain,embers,crackle,wind,brown;
    private int phase;
    SoundMix(Random random){noise=random;}
    private float white(){return noise.nextFloat()*2-1;}
    static int limit(int n){return Math.max(0,Math.min(100,n));}
    static boolean audible(int[] levels){
        for(int i=0;i<LAYERS;i++)if(levels[i]>0)return levels[LAYERS]>0;
        return false;
    }
    void fill(short[] data,int[] levels){
        float power=0;
        for(int i=0;i<LAYERS;i++){
            target[i]=limit(levels[i])*.01f;
            power+=target[i]*target[i];
        }
        float master=limit(levels[LAYERS])*.01f/(float)Math.sqrt(Math.max(1,power));
        for(int i=0;i<LAYERS;i++)target[i]*=master;
        float breeze=1+.42f*(float)Math.sin(phase*Math.PI*2/(HZ*5));
        phase=(phase+data.length)%(HZ*5);
        for(int i=0;i<data.length;i++){
            for(int j=0;j<LAYERS;j++)gain[j]+=(target[j]-gain[j])*.0028f;
            float a=white();
            rain=.87f*rain+.13f*a;
            embers=.96f*embers+.055f*white();
            crackle*=.957f;
            if(noise.nextFloat()<.0008f)crackle=white();
            wind=.977f*wind+.047f*white();
            brown=.991f*brown+.032f*white();
            float value=gain[0]*(rain+.075f*a)+gain[1]*(embers+crackle)
                +gain[2]*wind*breeze+gain[3]*brown;
            data[i]=(short)(Math.max(-1,Math.min(1,value))*23000);
        }
    }
}
