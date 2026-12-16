package com.cinnamley.pawisland;

import java.util.Arrays;

/** Worker-only oscilloscope. Publish a small, phase-aligned contour, never a PCM buffer. */
final class WaveSignal {
    static final int POINTS=65;
    private static final int SLOTS=96;
    private final float[] coarse=new float[SLOTS], smooth=new float[SLOTS];
    private static final float[] FLAT=new float[POINTS];
    private float[] last=FLAT;

    float[] capture(byte[] samples,int[] levels,float low,float mid,float high){
        if(low+mid+high<.005f)return last=FLAT;
        if(samples==null||samples.length<SLOTS)return last=spectral(levels);
        // Android supplies unsigned mono bytes. Block integration followed by a
        // short low pass keeps the bright line legible even at compact widths.
        int total=0;
        for(byte b:samples)total+=b&255;
        float dc=total/(float)samples.length;
        for(int i=0,begin=0;i<SLOTS;i++){
            int end=(i+1)*samples.length/SLOTS;
            int sum=0;
            for(int k=begin;k<end;k++)sum+=samples[k]&255;
            coarse[i]=sum/(float)(end-begin)-dc;
            begin=end;
        }
        float peak=0;
        for(int i=0;i<SLOTS;i++){
            float center=coarse[i];
            float left=coarse[Math.max(0,i-1)],right=coarse[Math.min(SLOTS-1,i+1)];
            smooth[i]=.44f*center+.28f*(left+right);
            peak=Math.max(peak,Math.abs(smooth[i]));
        }
        if(peak<1.2f)return last=spectral(levels);
        // Choose a nearby trigger with a similar phase across successive buffers.
        // Restrict the search to the spare third of the captured window.
        int offset=0;
        float best=-Float.MAX_VALUE;
        for(int start=0;start<=SLOTS-POINTS;start++){
            float dot=0,power=0;
            for(int i=4;i<POINTS-4;i+=2){
                float v=smooth[start+i];
                dot+=last[i]*v;power+=v*v;
            }
            float score=dot/(float)Math.sqrt(power+1)+.28f*Math.abs(smooth[start+POINTS/2])/peak;
            if(score>best){best=score;offset=start;}
        }
        float[] trace=new float[POINTS];
        float scale=1/Math.max(6,peak);
        for(int i=0;i<POINTS;i++)trace[i]=smooth[offset+i]*scale;
        // Reuse scratch storage, keeping only the derived contour between reads.
        Arrays.fill(smooth,0);Arrays.fill(coarse,0);
        return last=trace;
    }

    // Some output drivers expose FFT but no usable waveform. Map the measured
    // bands to soft, alternating lobes rather than inventing a time oscillator.
    private static float[] spectral(int[] levels){
        float[] trace=new float[POINTS];
        for(int i=0;i<POINTS;i++){
            float x=(2f*i/(POINTS-1)-1);
            float bin=Math.abs(x)*23;
            float value=0;
            for(int k=0;k<levels.length;k++){
                float width=2.5f+.14f*k;
                float d=(bin-k)/width;
                if(Math.abs(d)>1.8f)continue;
                float weight=levels[k]*.01f*(float)Math.exp(-d*d*1.8f);
                value+=weight*(k%6<3?1:-1);
            }
            trace[i]=value/(.69f+Math.abs(value));
        }
        return trace;
    }
}
