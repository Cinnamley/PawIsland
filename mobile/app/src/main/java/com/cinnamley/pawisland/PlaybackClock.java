package com.cinnamley.pawisland;

/** UI-thread playback clock. Ignore old reports and absorb small backward corrections. */
final class PlaybackClock {
    private long position=-1,anchor,stamp,holdUntil;
    private long reported=-1,zeroAt=-1;
    private float speed;
    private boolean playing;
    long read(long now,long duration){
        return Playhead.at(position,anchor,speed,playing,duration,now);
    }
    void seek(long target,long now){
        position=target;anchor=now;stamp=now;holdUntil=now+1000;zeroAt=-1;
    }
    boolean update(boolean reset,long pos,long time,float rate,boolean running,long now,long duration){
        if(reset){stamp=holdUntil=0;position=reported=zeroAt=-1;}
        if(time>0&&time<stamp)return false;
        if(time==0&&stamp>0&&playing&&running&&pos<=position)return false;
        if(now<holdUntil&&(time==0||time<holdUntil-1000))return false;
        if(pos<0&&position>=0&&running&&playing)return false;
        if(holdUntil==0&&time==stamp&&pos==reported&&running==playing&&rate==speed&&position>=0&&running)return false;
        long current=read(now,duration);
        long proposed=Playhead.at(pos,time,rate,running,duration,now);
        if(now<holdUntil&&Math.abs(current-proposed)>1200)return false;
        // Reject one spurious restart during playback. Real repeats, explicit seeks,
        // track changes and a confirmed external restart still take effect.
        if(!reset&&playing&&running&&current>1600&&proposed>=0&&proposed<900&&
                (duration<=0||current<duration-1200)&&holdUntil==0){
            if(zeroAt<0){zeroAt=now;return false;}
            if(now-zeroAt<75)return false;
        }
        zeroAt=-1;
        stamp=time;reported=pos;
        holdUntil=0;
        position=proposed;anchor=now;
        // Wait at the displayed position until the corrected clock catches up.
        if(!reset&&playing&&running&&rate>0&&proposed>=0&&current>proposed&&current-proposed<1400
                &&!(duration>0&&current>=duration-250&&proposed<250)){
            position=current;
            anchor=now+Math.round((current-proposed)/rate);
        }
        playing=running;speed=Float.isFinite(rate)?rate:0;
        return true;
    }
}
