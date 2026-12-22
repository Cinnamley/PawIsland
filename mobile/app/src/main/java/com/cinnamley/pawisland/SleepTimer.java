package com.cinnamley.pawisland;

import android.media.session.*;
import android.os.SystemClock;

/** A timer belongs to the active app session. Never replay a stale alarm on launch. */
final class SleepTimer {
    private static MediaSession.Token target;
    private static long deadline;
    static boolean arm(MediaController controller,boolean background,int minutes){
        boolean playable=Media.playing(controller)&&Media.supports(controller,PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE);
        if(!playable&&!background)return false;
        target=playable?controller.getSessionToken():null;
        deadline=SystemClock.elapsedRealtime()+minutes*60000L;
        return true;
    }
    static boolean armed(){return deadline!=0;}
    static long left(){return Math.max(0,deadline-SystemClock.elapsedRealtime());}
    static void cancel(){deadline=0;target=null;}
    static MediaSession.Token expire(){
        MediaSession.Token token=target;
        cancel();
        Ambient.endSession();
        return token;
    }
    static void checkPlayer(Media media,MediaSession.Token token){
        if(token==null)return;
        for(MediaController player:media.sessions()){
            if(token.equals(player.getSessionToken())&&Media.playing(player)
                &&Media.supports(player,PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE)){
                player.getTransportControls().pause();
                return;
            }
        }
    }
}
