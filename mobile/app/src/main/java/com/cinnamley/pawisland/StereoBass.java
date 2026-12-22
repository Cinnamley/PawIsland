package com.cinnamley.pawisland;

/** 48 kHz interleaved PCM16. Separate filters and envelopes preserve stereo balance. */
final class StereoBass {
    static final int RATE=48000, FRAMES=960;
    private final Channel left=new Channel(), right=new Channel();
    static final class Levels {
        final long time;
        final float left,right,midL,midR,highL,highR;
        Levels(long t,float l,float r,float ml,float mr,float hl,float hr){
            time=t;left=l;right=r;midL=ml;midR=mr;highL=hl;highR=hr;
        }
        float pan(){
            float a=left+.8f*midL+.55f*highL,b=right+.8f*midR+.55f*highR;
            return a+b<.035f?0:(b-a)/(a+b);
        }
        float band(long now,boolean right,int index){
            float x=index==1?(right?midR:midL):(right?highR:highL);
            return x*fade(now);
        }
        float value(long now,boolean isRight){
            return (isRight?right:left)*fade(now);
        }
        float fade(long now){
            if(now<time||now-time>=180)return 0;
            return Math.min(1,(180-(now-time))/100f);
        }
    }
    Levels sample(short[] pcm,long now){
        return new Levels(now,left.read(pcm,0),right.read(pcm,1),left.mid,right.mid,left.high,right.high);
    }
    private static final class Channel {
        private double dc,low,low2,envelope,split;
        private float mid,high;
        private static final double CROSS=1-Math.exp(-2*Math.PI*2400/RATE);
        private static float bandLevel(double sum,float previous){
            double rms=Math.sqrt(sum/FRAMES);
            return (float)Math.min(1,Math.max(previous*.68,Math.log1p(18*Math.max(0,rms-.002))/Math.log(14)));
        }
        private static final double HP=1-Math.exp(-2*Math.PI*35/RATE);
        private static final double LP=1-Math.exp(-2*Math.PI*230/RATE);
        float read(short[] pcm,int start){
            double sum=0,m=0,h=0;
            for(int i=start;i<pcm.length;i+=2){
                double x=pcm[i]/32768.;
                dc+=HP*(x-dc);
                low+=LP*(x-dc-low);
                low2+=LP*(low-low2);
                sum+=low2*low2;
                split+=CROSS*(x-dc-split);
                double middle=split-low,air=x-dc-split;
                m+=middle*middle;h+=air*air;
            }
            double rms=Math.sqrt(sum/FRAMES);
            mid=bandLevel(m,mid);high=bandLevel(h,high);
            double target=Math.log1p(18*Math.max(0,rms-.001))/Math.log(14);
            envelope=Math.max(target,envelope*.75);
            return envelope<.005?0:(float)Math.min(1,envelope);
        }
    }
}
