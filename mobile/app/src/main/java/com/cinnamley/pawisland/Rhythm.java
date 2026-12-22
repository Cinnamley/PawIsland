package com.cinnamley.pawisland;

/** One analyser per output session. Only derived levels cross to the render thread. */
final class Rhythm {
    static final class Frame {
        final long sampled, beat;
        final float bass, middle, high;
        final int[] levels;
        final int count;
        final float[] trace;
        private final float previousLight;
        Frame(long now,long beat,int count,float bass,float middle,float high,int[] levels){
            this(now,beat,count,bass,middle,high,levels,new float[WaveSignal.POINTS],0);
        }
        Frame(long now,long beat,int count,float bass,float middle,float high,int[] levels,
              float[] trace,float previousLight){
            this.trace=trace;this.previousLight=previousLight;
            this.sampled=now;this.beat=beat;this.count=count;
            this.bass=bass;this.middle=middle;this.high=high;this.levels=levels;
        }
        // Same clock for the lens, edges, wave and clock. Each stronger sample
        // wins immediately, even the first sample and closely spaced kicks.
        float light(long now,float gain){
            if(!fresh(now)||gain<=0)return 0;
            float tail=Math.max(0,previousLight-bass)*(float)Math.exp(-(now-sampled)/28.);
            float energy=Math.min(1,(bass+tail)*gain);
            return energy<.008f?0:energy;
        }
        float impulse(long now){
            long age=now-beat;
            return beat<0||age<0||age>520?0:(float)Math.exp(-age/145.);
        }
        boolean fresh(long now){return now>=sampled&&now-sampled<300;}
    }
    private long last=-1,beat=-1;
    private float prevBass,prevMid,noise,floor;
    private int count;
    private final WaveSignal signal=new WaveSignal();
    private Frame previous;

    Frame sample(byte[] fft,int hz,long now){return sample(fft,null,hz,now);}
    Frame sample(byte[] fft,byte[] samples,int hz,long now){
        // Bin widths change with the device's sample rate and capture size.
        int low=0,mid=0,high=0;
        for(int i=1;i<fft.length/2;i++){
            int frequency=(int)((long)i*hz/fft.length);
            int re=fft[2*i],im=fft[2*i+1],power=re*re+im*im;
            if(frequency<35)continue;
            if(frequency<190)low=Math.max(low,power);
            else if(frequency<2400)mid=Math.max(mid,power);
            else if(frequency<15000)high=Math.max(high,power);
        }
        float bass=amplitude(low),middle=amplitude(mid);
        if(last<0||now-last>350||now<last){
            floor=prevBass=bass;prevMid=middle;noise=0;beat=-1;
        }
        long dt=last<0?0:Math.max(0,Math.min(100,now-last));
        float rise=Math.max(0,bass-prevBass)+.22f*Math.max(0,middle-prevMid);
        // Debounce only the pet footstep. Lighting never uses this count or timer.
        if(bass>.14f&&bass>floor+.055f&&rise>.085f+noise*1.65f&&(beat<0||now-beat>=190)){
            beat=now;count++;
        }
        noise+=(rise-noise)*(1-(float)Math.exp(-dt/650.));
        floor+=(bass-floor)*(1-(float)Math.exp(-dt/420.));
        last=now;prevBass=bass;prevMid=middle;
        float air=amplitude(high);
        int[] levels=Bands.levels(fft,hz);
        float[] trace=signal.capture(samples,levels,bass,middle,air);
        float from=previous==null?0:previous.light(now,1);
        return previous=new Frame(now,beat,count,bass,middle,air,levels,trace,from);
    }
    private static float amplitude(int power){
        return Math.min(1f,(float)Math.sqrt(Math.max(0,Math.sqrt(power)-1.5)/100.));
    }
}
