package com.cinnamley.pawisland;

/** The glow and the tear gate use exactly the same channel level. */
final class GlitchMotion {
    static final int DEFAULT_THRESHOLD=65;
    static final int BASS_DP=18, DEFAULT_EDGE_DP=36, MAX_EDGE_DP=56;
    static int edgeWidth(boolean stereo,int requested){
        return stereo?Math.min(MAX_EDGE_DP,Math.max(BASS_DP,requested)):BASS_DP;
    }
    int offsetPx(int side,int row,int width){
        if(power[side]<=0||width<=0)return 0;
        int distance=Math.max(1,Math.round(width*(.08f+.31f*lane(side,40+row))*power[side]));
        return side==0?-distance:distance;
    }
    private Vfx.Effect shatter;
    void configure(Vfx config){shatter=config.shatter;}
    boolean fragments(){return shatter!=null&&shatter.on&&shatter.gain>0;}
    int pieces(int side){return fragments()&&power[side]>0?3:1;}
    float fragment(int side,int row,int piece){
        if(!fragments())return 1;
        float variation=.32f+.68f*lane(side,96+row*3+piece);
        return Math.min(1,variation*shatter.width*shatter.gain*(float)Math.pow(power[side],1/shatter.sense-1));
    }
    private final long[] onset={-1000,-1000};
    private final float[] initial=new float[2],light=new float[2],power=new float[2];
    float pan;
    private long last=-1;
    static float level(float sample,float gain){
        return Math.max(0,Math.min(1,sample*gain));
    }
    private int period(){return fragments()?Math.round(175/shatter.speed):145;}
    void reset(){onset[0]=onset[1]=-1000;last=-1;light[0]=light[1]=power[0]=power[1]=0;}
    void update(long now,float left,float right,float gain,int threshold){
        float gate=Math.max(0,Math.min(100,threshold))/100f;
        for(int i=0;i<2;i++){
            float v=level(i==0?left:right,gain);
            if(v<=gate){
                power[i]=0;
            }else{
                if(last<0||now<last||light[i]<=gate&&now-onset[i]>=(fragments()?period():95)){
                    onset[i]=now;
                    initial[i]=.23f+.77f*(float)Math.sqrt((v-gate)/(1-gate));
                }

                float hit=1f-Math.min(1,(now-onset[i])/(float)period());
                float amount=(float)Math.sqrt((v-gate)/(1-gate));
                power[i]=fragments()?initial[i]*hit*hit:(.16f+.84f*amount)*(.7f+.3f*hit);
            }
            light[i]=v;
        }
        last=now;
    }
    float glow(int side){return light[side];}
    float strength(int side){return power[side];}
    float lane(int side,int row){
        int bits=(int)onset[side]*173+row*593+side*4517;
        bits=(bits^(bits>>>16))*0x45d9f3b;
        return ((bits^(bits>>>16))&65535)/65536f;
    }
}
