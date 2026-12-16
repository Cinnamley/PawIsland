package com.cinnamley.pawisland;

import java.util.Arrays;

/** Persistent display-rate envelope. No oscillator or idle animation. */
final class WaveMotion {
    private static final int N=WaveSignal.POINTS;
    final float[] front=new float[N],echo=new float[N];
    private final float[] window=new float[N];
    float level;
    WaveMotion(){
        for(int i=1;i<N-1;i++)window[i]=(float)Math.pow(Math.sin(Math.PI*i/(N-1)),.64);
    }
    void update(Rhythm.Frame frame,long now,float dt,float gain){
        if(frame==null||!frame.fresh(now)||gain<=0){
            if(level>0){
                Arrays.fill(front,0);Arrays.fill(echo,0);
                level=0;
            }
            return;
        }
        float target=Math.min(1,gain*(frame.bass+.8f*frame.middle+.52f*frame.high));
        float seconds=Math.min(.065f,Math.max(0,dt));
        float attack=level==0?1:1-(float)Math.exp(-seconds*61);
        float release=1-(float)Math.exp(-seconds*19);
        level+=(target-level)*(target>level?attack:release);
        if(level<.003f&&target==0){
            Arrays.fill(front,0);Arrays.fill(echo,0);level=0;return;
        }
        for(int i=1;i<N-1;i++){
            float value=(frame.trace[i]*.56f+(frame.trace[i-1]+frame.trace[i+1])*.22f);
            // Soft knee preserves detail in quiet passages and bounds the crest.
            value=value*1.78f/(1+.78f*Math.abs(value))*window[i];
            front[i]+=(value-front[i])*attack;
            echo[i]+=(front[i]-echo[i])*release;
        }
    }
}
