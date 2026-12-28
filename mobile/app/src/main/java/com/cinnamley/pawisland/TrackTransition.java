package com.cinnamley.pawisland;

import android.media.session.PlaybackState;

/** Reconcile metadata and playback reports that arrive in separate binder callbacks. */
final class TrackTransition {
    private long gap=-1,lastStamp=-1,lastRaw=-1,staleStamp=-1,staleRaw=-1;
    private boolean provisional;
    private String lastId="";
    private long length;
    private boolean wasPlaying;
    boolean estimated(){return provisional;}
    long duration(){return length;}
    static boolean between(int state){
        return state==PlaybackState.STATE_BUFFERING||state==PlaybackState.STATE_CONNECTING||
            state==PlaybackState.STATE_SKIPPING_TO_NEXT||state==PlaybackState.STATE_SKIPPING_TO_PREVIOUS||
            state==PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM;
    }
    boolean waitForPair(boolean hadTrack,boolean empty,boolean missingState,int state,long now){
        if(!hadTrack||(!empty&&!missingState&&!between(state))){gap=-1;return false;}
        if(gap<0)gap=now;
        return now-gap<1600;
    }
    boolean apply(PlaybackClock clock,String id,boolean sameSession,long pos,long stamp,
                  float rate,boolean running,long now,long duration){
        boolean changed=!lastId.equals(id);
        boolean reset=changed||!sameSession;
        boolean advance=changed&&!id.isEmpty()&&!lastId.isEmpty()&&sameSession;
        if(reset){
            long old=clock.read(now,length);
            boolean oldReport=advance&&stamp==lastStamp&&pos==lastRaw&&old>1200;
            boolean samePlayer=changed&&!id.isEmpty()&&!lastId.isEmpty()&&
                id.split("\n",2)[0].equals(lastId.split("\n",2)[0]);
            provisional=running&&(oldReport||pos<0&&(advance||samePlayer&&wasPlaying));
            staleStamp=oldReport?stamp:-1;staleRaw=oldReport?pos:-1;
            length=duration;lastId=id;
        }else if(duration>0)length=duration;
        wasPlaying=running;
        if(provisional){
            if(running&&(pos<0||(stamp==staleStamp&&pos==staleRaw))){
                if(reset)return clock.update(true,0,now,rate>0?rate:1,true,now,length);
                return false;
            }
            // First genuine report can predate our estimated local anchor.
            provisional=false;reset=true;
        }
        boolean accepted=clock.update(reset,pos,stamp,rate,running,now,length);
        if(accepted){lastStamp=stamp;lastRaw=pos;}
        return accepted;
    }
}
