package com.cinnamley.pawisland;

import android.content.*;
import android.media.MediaMetadata;
import android.media.session.*;
import java.util.*;

final class Media {
    private final Context context;
    Media(Context context) { this.context = context; }

    List<MediaController> sessions(){
        try {
            MediaSessionManager manager=context.getSystemService(MediaSessionManager.class);
            return manager.getActiveSessions(new ComponentName(context,MediaAccess.class));
        }catch(RuntimeException ignored){return Collections.emptyList();}
    }
    String preferred(){return context.getSharedPreferences("island",0).getString("player","");}
    String label(String pkg){
        try{
            var pm=context.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString();
        }catch(android.content.pm.PackageManager.NameNotFoundException ignored){return pkg;}
    }
    // Keep the state and potentially large artwork from the same binder read.
    static final class Snapshot {
        final MediaController player;
        final MediaMetadata info;
        final PlaybackState state;
        Snapshot(MediaController p,MediaMetadata m,PlaybackState s){player=p;info=m;state=s;}
    }
    static int priority(boolean pinned,boolean playing,boolean named){
        if(!playing&&!named)return 0;
        return (pinned?4:0)+(playing?2:0)+(named?1:0);
    }
    Snapshot read(){
        String pinned=preferred();
        Snapshot best=null;
        int score=0;
        for(MediaController c:sessions()){
          try{
            boolean preferred=pinned.equals(c.getPackageName());
            PlaybackState state=c.getPlaybackState();
            boolean playing=state!=null&&state.getState()==PlaybackState.STATE_PLAYING;
            if(priority(preferred,playing,true)<=score)continue;
            MediaMetadata info=c.getMetadata();
            if(value(info,MediaMetadata.METADATA_KEY_TITLE).isEmpty()&&state!=null&&state.getActiveQueueItemId()!=MediaSession.QueueItem.UNKNOWN_ID){
                try{
                    List<MediaSession.QueueItem> queue=c.getQueue();
                    if(queue!=null)for(MediaSession.QueueItem item:queue){
                        if(item==null||item.getQueueId()!=state.getActiveQueueItemId())continue;
                        android.media.MediaDescription desc=item.getDescription();
                        MediaMetadata.Builder b=info==null?new MediaMetadata.Builder():new MediaMetadata.Builder(info);
                        if(desc.getTitle()!=null)b.putString(MediaMetadata.METADATA_KEY_TITLE,desc.getTitle().toString());
                        if(desc.getSubtitle()!=null)b.putString(MediaMetadata.METADATA_KEY_ARTIST,desc.getSubtitle().toString());
                        info=b.build();break;
                    }
                }catch(RuntimeException ignored){}
            }
            int rank=priority(preferred,playing,!value(info,MediaMetadata.METADATA_KEY_TITLE).isEmpty());
            if(rank>score){
                score=rank;best=new Snapshot(c,info,state);
                if(score==(pinned.isEmpty()?3:7))break;
            }
          }catch(RuntimeException disconnected){/* A dead session must not hide the next player. */}
        }
        return best==null?new Snapshot(null,null,null):best;
    }
    static boolean playing(MediaController c) {
        PlaybackState s = c == null ? null : c.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }
    static String value(MediaMetadata m, String key) {
        String value = m == null ? null : m.getString(key);
        if ((value == null || value.isEmpty()) && m != null) {
            if (MediaMetadata.METADATA_KEY_TITLE.equals(key)) value=m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
            if (MediaMetadata.METADATA_KEY_ARTIST.equals(key)) value=m.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
        }
        return value == null ? "" : value.trim();
    }
    static String key(MediaController c,MediaMetadata m) {
        String title=value(m,MediaMetadata.METADATA_KEY_TITLE);
        if (c == null || title.isEmpty()) return "";
        return c.getPackageName() + "\n" + title + "\n" + value(m,MediaMetadata.METADATA_KEY_ARTIST)
                + "\n" + value(m,MediaMetadata.METADATA_KEY_ALBUM);
    }
    static boolean supports(MediaController c, long action) {
        PlaybackState s = c == null ? null : c.getPlaybackState();
        return s != null && (s.getActions() & action) != 0;
    }
    static void toggle(MediaController c) {
        if (c == null) return;
        if (playing(c) && supports(c, PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE))
            c.getTransportControls().pause();
        else if (!playing(c) && supports(c, PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PLAY_PAUSE))
            c.getTransportControls().play();
    }
}
