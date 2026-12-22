package com.cinnamley.pawisland;

import java.util.Arrays;

/** A bass attack launches a broad pair of traveling crests. No free-running oscillator. */
final class WaterField {
    static final int END=80;
    final float[] height=new float[END+1];
    final float[] x=new float[16],y=new float[16],dx=new float[16],dy=new float[16];
    final boolean[] alive=new boolean[16];
    private final float[] distance=new float[5],origin=new float[5],power=new float[5];
    private int next,slot;
    private long last=-1,hit=-1000;
    private float low,peak;
    private boolean armed=true;
    float energy,sensitivity=1.6f;
    void clear(){
        Arrays.fill(height,0);Arrays.fill(power,0);Arrays.fill(alive,false);
        low=peak=energy=0;last=-1;hit=-1000;armed=true;
    }
    private static float unit(float value){return Math.max(0,Math.min(1,value));}
    void advance(long now,float bass,float pan,float speed,float spray,float spread){
        if(last==now)return;
        if(last<0||now<last||now-last>500)clear();
        int elapsed=last<0?0:(int)(now-last);
        last=now;
        float dt=elapsed*Math.max(.25f,Math.min(1.75f,speed));
        bass=unit(bass);
        for(int j=0;j<power.length;j++)if(power[j]>0){
            distance[j]+=dt*.084f;
            if(distance[j]>=49)power[j]=0;
        }
        for(int i=0;i<alive.length;i++)if(alive[i]){
            x[i]+=dx[i]*dt;
            y[i]+=dy[i]*dt-.000012f*dt*dt;
            dy[i]-=.000024f*dt;
            if(y[i]<0||x[i]<=0||x[i]>=END)alive[i]=false;
        }
        // Re-arm on a real drop. Hold the launch point and strength for the entire crest.
        peak=Math.max(peak,bass);
        if(bass<.035f||bass<peak*.74f)armed=true;
        float rise=bass-low;
        float gain=Math.max(.5f,Math.min(3,sensitivity));
        if(armed&&now-hit>=145&&bass>=.065f&&rise>.065f/gain){
            hit=now;armed=false;peak=bass;
            float center=40+Math.round(18*Math.max(-1,Math.min(1,pan)));
            float kick=unit((float)Math.sqrt(rise)*gain*1.16f);
            origin[slot]=center;power[slot]=kick;distance[slot]=0;
            slot=(slot+1)%power.length;
            if(spray>0&&kick>.62f){
                int count=Math.min(4,1+(int)(3*spray*kick));
                for(int i=0;i<count;i++){
                    int j=next;next=(next+1)%alive.length;
                    alive[j]=true;x[j]=center;y[j]=kick*.78f;
                    dx[j]=(i%2==0?-1:1)*(.046f+.013f*i)*spread;
                    dy[j]=(.0014f+.00034f*i)*kick;
                }
            }
        }
        low+=(bass-low)*(1-(float)Math.exp(-elapsed/(bass>low?95.:38.)));
        if(elapsed==0)low=bass;
        Arrays.fill(height,0);energy=0;
        for(int j=0;j<power.length;j++)if(power[j]>0){
            float d=distance[j],level=power[j]*(1-d/49);
            energy=Math.max(energy,level);
            for(int i=1;i<END;i++){
                float z=(Math.abs(i-origin[j])-d)/13f;
                if(Math.abs(z)>=1)continue;
                float shape=1-z*z;
                height[i]=unit(height[i]+level*shape*shape*Math.min(1,Math.min(i,END-i)/7f));
            }
        }
    }
}
