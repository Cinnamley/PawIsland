package com.cinnamley.pawisland;

/** 48 kHz interleaved PCM16. Separate filters and envelopes preserve stereo balance. */
final class StereoBass {
    static final int RATE=48000, FRAMES=960;
    private final Channel left=new Channel(), right=new Channel();
    static final class Levels {
        final long time;
        final float spread;
        final float left,right,midL,midR,highL,highR,waterL,waterR;
        Levels(long t,float l,float r,float ml,float mr,float hl,float hr){
            this(t,l,r,ml,mr,hl,hr,l,r);
        }
        Levels(long t,float l,float r,float ml,float mr,float hl,float hr,float wl,float wr){
            this(t,l,r,ml,mr,hl,hr,wl,wr,0);
        }
        Levels(long t,float l,float r,float ml,float mr,float hl,float hr,float wl,float wr,float spread){
            this.spread=spread;
            waterL=wl;waterR=wr;
            time=t;left=l;right=r;midL=ml;midR=mr;highL=hl;highR=hr;
        }
        float light(long now,boolean rightSide){
            float bass=rightSide?right:left,mid=rightSide?midR:midL,high=rightSide?highR:highL;
            return Math.max(bass,Math.max(.8f*mid,.55f*high))*fade(now);
        }
        float water(long now,boolean right){return (right?waterR:waterL)*fade(now);}
        float waterPan(){
            return waterL+waterR<.035f?0:(waterR-waterL)/(waterL+waterR);
        }
        float elevation(){
            float low=left+right,high=highL+highR;
            return (low-high)/(low+high+.6f*(midL+midR)+.035f);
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
    // Side energy as a fraction of total mid/side energy.
    static float width(short[] pcm){
        double side=0,total=0;
        for(int i=0;i+1<pcm.length;i+=2){
            double l=pcm[i],r=pcm[i+1];
            side+=(l-r)*(l-r);
            total+=l*l+r*r;
        }
        return total==0?0:(float)(side/(2*total));
    }
    Levels sample(short[] pcm,long now){
        return new Levels(now,left.read(pcm,0),right.read(pcm,1),left.mid,right.mid,left.high,right.high,left.water,right.water,width(pcm));
    }
    // Two low-pass sections dedicated to the water. Keep low bass independent from the full stereo mix.
    private static final class LowPass {
        private static final double K=Math.tan(Math.PI*130/RATE);
        private final double a,b,c;
        private double z1,z2;
        LowPass(double q){
            double norm=1/(1+K/q+K*K);
            a=K*K*norm;b=2*(K*K-1)*norm;c=(1-K/q+K*K)*norm;
        }
        double apply(double x){
            double y=a*x+z1;z1=2*a*x-b*y+z2;z2=a*x-c*y;return y;
        }
    }
    private static final class Channel {
        private final LowPass first=new LowPass(.5411961),second=new LowPass(1.306563);
        private float water;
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
            double sum=0,m=0,h=0,sub=0;
            for(int i=start;i<pcm.length;i+=2){
                double x=pcm[i]/32768.;
                dc+=HP*(x-dc);
                double sample=second.apply(first.apply(x-dc));
                sub+=sample*sample;
                low+=LP*(x-dc-low);
                low2+=LP*(low-low2);
                sum+=low2*low2;
                split+=CROSS*(x-dc-split);
                double middle=split-low,air=x-dc-split;
                m+=middle*middle;h+=air*air;
            }
            double rms=Math.sqrt(sum/FRAMES);
            water=bandLevel(sub,water);
            mid=bandLevel(m,mid);high=bandLevel(h,high);
            double target=Math.log1p(18*Math.max(0,rms-.001))/Math.log(14);
            envelope=Math.max(target,envelope*.75);
            return envelope<.005?0:(float)Math.min(1,envelope);
        }
    }
}
