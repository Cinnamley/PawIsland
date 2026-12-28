package com.cinnamley.pawisland;

/** Tracks transients in stereo playback. The sample counter is independent of read jitter. */
final class TempoTracker {
    static final int MIN=60,MAX=500;
    static final class Pulse {
        final double period;
        final long beat;
        Pulse(double period,long beat){this.period=period;this.beat=beat;}
        int bpm(){return (int)Math.round(60000/period);}
        boolean fresh(long now){return now>=beat&&now-beat<=Math.max(2200,period*4);}
    }
    private final double[] prev=new double[4], envelope=new double[4];
    private final int[] gaps=new int[8];
    private int count;
    private long clock,last=-1,origin;
    private int left,right;
    private double floor=.01;
    private Pulse pulse;

    Pulse read(short[] pcm,long now){
        if(clock==0||Math.abs(now-(origin+clock+20))>200){
            origin=now-clock-20;
            last=-1;count=0;pulse=null;
        }
        // 5 ms hops, separate level and high frequency changes on both channels.
        int hop=StereoBass.RATE/200*2;
        for(int off=0;off+hop<=pcm.length;off+=hop){
            double l=0,r=0,dl=0,dr=0;
            for(int i=off;i<off+hop;i+=2){
                int a=pcm[i],b=pcm[i+1];
                l+=Math.abs(a);r+=Math.abs(b);
                dl+=Math.abs(a-left);dr+=Math.abs(b-right);
                left=a;right=b;
            }
            double scale=2./(hop*32768.);
            double flux=rise(0,l*scale)+rise(1,r*scale)+rise(2,dl*scale*3)+rise(3,dr*scale*3);
            if(flux>Math.max(.14,floor*3.2)&& (last<0||clock-last>=105))onset();
            floor+=.045*(Math.min(2,flux)-floor);
            clock+=5;
        }
        return pulse!=null&&pulse.fresh(now)?pulse:null;
    }
    private double rise(int i,double v){
        double f=Math.max(0,v-prev[i])/(.022+envelope[i]);
        prev[i]=v;envelope[i]+=.09*(v-envelope[i]);
        return Math.min(1,f);
    }
    private void onset(){
        long delta=clock-last;
        boolean reset=last<0||delta>1040;
        last=clock;
        if(reset){count=0;return;}
        if(count==gaps.length){System.arraycopy(gaps,1,gaps,0,--count);}
        gaps[count++]=(int)delta;
        if(count<3)return;
        // Lock only after three consistent intervals. Discard outliers and adapt to a new tempo.
        int matches=0,sum=0;
        for(int i=count-1;i>=0;i--){
            if(Math.abs(gaps[i]-delta)>Math.max(12,delta*.085)){
                if(i>=count-3)return;
                break;
            }
            sum+=gaps[i];matches++;
        }
        if(matches<3)return;
        double period=Math.max(120,Math.min(1000,sum/(double)matches));
        if(pulse!=null&&Math.abs(pulse.period-period)<period*.08)
            period=.7*pulse.period+.3*period;
        pulse=new Pulse(period,origin+clock);
    }
}
