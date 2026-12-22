package com.cinnamley.pawisland;

import java.util.Arrays;

/** Two outgoing wave packets per attack. Absolute ages keep slow and fast displays in phase. */
final class WaterField {
    static final int END=80;
    final float[] height=new float[END+1],x=new float[16],y=new float[16];
    final boolean[] alive=new boolean[16];
    final BeatHistory hits=new BeatHistory();
    private final float[] origin=new float[20],rates=new float[20];
    private final long[] launch=new long[16];
    private final float[] start=new float[16],vx=new float[16],vy=new float[16];
    private int next;
    private long last=-1;
    float energy,sensitivity=1.6f;
    void clear(){
        hits.clear();Arrays.fill(height,0);Arrays.fill(alive,false);last=-1;energy=0;
    }
    float travel(int index){return (last-hits.times[index])*rates[index]/560f;}
    static float profile(float z){
        if(z<=-1||z>=1)return 0;
        float a=1-z*z;
        return a*a*(1-.28f*z*z);
    }
    void advance(long now,float bass,float pan,float speed,float spray,float spread){
        if(now==last)return;
        if(last<0||now<last||now-last>550)clear();
        last=now;
        if(hits.sample(now,bass,sensitivity)){
            int n=hits.count-1;
            System.arraycopy(origin,0,origin,1,n);System.arraycopy(rates,0,rates,1,n);
            float center=origin[0]=40+18*Math.max(-1,Math.min(1,pan));
            rates[0]=Math.max(.25f,Math.min(1.75f,speed));
            float kick=hits.levels[0];
            if(spray>0&&kick>.62f){
                int drops=Math.min(4,1+(int)(3*spray*kick));
                for(int i=0;i<drops;i++){
                    int j=next;next=(next+1)%alive.length;
                    alive[j]=true;launch[j]=now;start[j]=center;
                    vx[j]=(i%2==0?-1:1)*(.052f+.009f*i)*spread;
                    vy[j]=(.003f+.00036f*i)*kick;
                }
            }
        }
        energy=0;Arrays.fill(height,0);
        for(int j=0;j<hits.count;j++){
            float t=travel(j);
            if(t>=1)continue;
            float level=hits.levels[j]*(1-t*t)*(1-.28f*t);
            float distance=49*t*(1.10f-.10f*t);
            float radius=10+5*t+2*level;
            energy=Math.max(energy,level);
            for(int i=1;i<END;i++){
                float z=(Math.abs(i-origin[j])-distance)/radius;
                float contribution=profile(z)*level*Math.min(1,Math.min(i,END-i)/6f);
                height[i]+=(1-height[i])*contribution;
            }
        }
        for(int j=0;j<alive.length;j++)if(alive[j]){
            float age=now-launch[j];
            x[j]=start[j]+age*vx[j];y[j]=.58f+age*(vy[j]-.000017f*age);
            if(y[j]<=0||x[j]<=0||x[j]>=END)alive[j]=false;
        }
    }
}
