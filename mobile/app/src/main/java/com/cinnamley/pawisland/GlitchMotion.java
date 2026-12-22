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
    private final long[] onset={-1000,-1000};
    private final float[] light=new float[2],power=new float[2];
    private long last=-1;
    static float level(float sample,float gain){
        return Math.max(0,Math.min(1,sample*gain));
    }
    void update(long now,float left,float right,float gain,int threshold){
        float gate=Math.max(0,Math.min(100,threshold))/100f;
        for(int i=0;i<2;i++){
            float v=level(i==0?left:right,gain);
            if(v<=gate){
                power[i]=0;
            }else{
                if(last<0||now-last>250||now<last||light[i]<=gate||now-onset[i]>=145)onset[i]=now;
                float over=(v-gate)/(1-gate);
                float hit=1f-Math.min(1,(now-onset[i])/145f);
                power[i]=(.23f+.77f*(float)Math.sqrt(over))*(.64f+.36f*hit);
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
