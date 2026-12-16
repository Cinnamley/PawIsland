package com.cinnamley.pawisland;

/** All times in milliseconds on Android's elapsedRealtime time base. */
final class Playhead {
    static long at(long position,long stamp,float speed,boolean playing,long duration,long now){
        if(position<0)return -1;
        if(playing&&stamp>0&&now>stamp&&Float.isFinite(speed)){
            double projected=position+(now-stamp)*(double)speed;
            position=Math.max(0,(long)projected);
        }
        return duration>0?Math.min(position,duration):position;
    }
}
