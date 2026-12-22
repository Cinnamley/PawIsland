package com.cinnamley.pawisland;

import java.util.Arrays;

/** Damped wave equation along a free surface, with ballistic spray in local coordinates. */
final class WaterField {
    static final int END=80;
    final float[] height=new float[END+1];
    private final float[] velocity=new float[END+1];
    final float[] x=new float[16],y=new float[16],dx=new float[16],dy=new float[16];
    final boolean[] alive=new boolean[16];
    private int next;
    private long last=-1;
    private float pending,low,mid,high;
    float energy;
    float sensitivity=1.6f;
    private float phase,upperPhase;
    private float drive(float level){
        float x=Math.max(0,level-.006f)*sensitivity;
        return x/(.24f+x);
    }
    // Local forcing sustains traveling waves during a long note. No input, no force.
    private void force(int center,float value){
        velocity[center]+=value;
        velocity[center-1]+=value*.72f;velocity[center+1]+=value*.72f;
        velocity[center-2]+=value*.28f;velocity[center+2]+=value*.28f;
    }
    void clear(){
        Arrays.fill(height,0);Arrays.fill(velocity,0);Arrays.fill(alive,false);
        low=mid=high=pending=energy=phase=upperPhase=0;last=-1;
    }
    private static float unit(float v){return Math.max(0,Math.min(1,v));}
    private void impulse(int center,int radius,float power){
        for(int j=-radius;j<=radius;j++){
            float r=j/(float)radius;
            int i=center+j;
            if(i>0&&i<END)height[i]=Math.min(1,height[i]+power*(1-r*r)*(1-r*r));
        }
    }
    void advance(long now,float bass,float voice,float treble,float pan,float speed,float spray,float spread){
        if(now==last)return;
        if(last<0||now<last||now-last>500)clear();
        int elapsed=last<0?0:(int)(now-last);
        last=now;
        pending+=Math.min(100,elapsed)*.12f*Math.max(.25f,Math.min(1.75f,speed));

        bass=unit(bass);voice=unit(voice);treble=unit(treble);
        int center=40+Math.round(18*Math.max(-1,Math.min(1,pan)));
        float sustain=drive(bass),middle=drive(voice),air=drive(treble);
        while(pending>=1){
            if(sustain>0){
                phase=(phase+.172f+.104f*bass)%6.2831855f;
                force(center,(.053f+.039f*bass)*sustain*(float)Math.sin(phase));
            }
            if(middle+air>0){
                upperPhase=(upperPhase+.346f+.1f*treble)%6.2831855f;
                force(25,.036f*middle*(float)Math.sin(upperPhase));
                force(57,.026f*air*(float)Math.cos(upperPhase));
            }
            step();pending--;
        }
        float kick=unit(Math.max(0,bass-low)*sensitivity*2.2f);
        impulse(center,8,kick*.95f);
        impulse(25,4,unit(Math.max(0,voice-mid)*sensitivity*2)*.58f);
        impulse(57,3,unit(Math.max(0,treble-high)*sensitivity*2)*.43f);
        if(kick>.12f&&spray>0){
            int count=Math.min(8,1+(int)(7*spray*kick));
            for(int i=0;i<count;i++){
                int j=next++%alive.length;
                alive[j]=true;
                x[j]=center+(i%2==0?-1:1)*(1+i*.53f);
                y[j]=height[(int)x[j]];
                dx[j]=(i%2==0?-1:1)*(.12f+.056f*i)*spread;
                dy[j]=(.027f+.006f*(j*7%6))*kick;
            }
        }
        low=bass;mid=voice;high=treble;
        energy=Math.max(energy,Math.max(sustain,Math.max(middle,air)));
    }
    private void step(){
        // Courant number .64 keeps propagation stable even at the fastest preset.
        for(int i=1;i<END;i++){
            float curve=height[i-1]+height[i+1]-2*height[i];
            float damp=Math.min(i,END-i)<6?.91f:.976f;
            velocity[i]=(velocity[i]+.4096f*curve-.0018f*height[i])*damp;
        }
        for(int i=1;i<END;i++){
            float h=height[i]+velocity[i];
            if(Math.abs(h)>1)velocity[i]=0;
            height[i]=Math.max(-1,Math.min(1,h));
        }
        for(int j=0;j<alive.length;j++)if(alive[j]){
            x[j]+=dx[j];dy[j]-=.0026f;y[j]+=dy[j];
            int i=Math.round(x[j]);
            if(i<=0||i>=END)alive[j]=false;
            else if(dy[j]<0&&y[j]<=height[i]){
                alive[j]=false;
                impulse(i,2,Math.min(.14f,-dy[j]*2));
            }
        }
        energy*=.961f;
        if(energy<.002f)energy=0;
    }
}
