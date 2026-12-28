package com.cinnamley.pawisland;

/** Detect a sustained energy contrast after a quieter passage, not every kick. */
final class DropPulse {
    private long last=-1,first,hit=-5000,attack=-1;
    private float floor;
    private boolean armed;
    float update(long now,float low,float mid,float high){
        float energy=.55f*low+.30f*mid+.15f*high;
        if(last<0||now-last>500||now<last){
            floor=energy;first=last=now;armed=false;attack=-1;hit=now-5000;
        }
        long delta=now-last;last=now;
        if(now-first>=650&&now-hit>2300&&energy<.38f)armed=true;
        if(armed&&low>.51f&&energy>Math.max(.44f,floor*1.55f+.06f)){
            if(attack<0)attack=now;
            if(now-attack>=45){hit=now;armed=false;attack=-1;}
        }else attack=-1;
        floor+=(energy-floor)*(float)(1-Math.exp(-delta/1100.));
        return (float)Math.pow(Math.max(0,1-(now-hit)/850f),2);
    }
}
