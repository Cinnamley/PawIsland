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
        }catch(SecurityException ignored){return Collections.emptyList();}
    }
    String preferred(){return context.getSharedPreferences("island",0).getString("player","");}
    String label(String pkg){
        try{
            var pm=context.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString();
        }catch(android.content.pm.PackageManager.NameNotFoundException ignored){return pkg;}
    }
    MediaController active(){
        String pinned=preferred();
        MediaController best=null;
        int score=0;
        for(MediaController c:sessions()){
            boolean playing=playing(c);
            boolean named=!value(c.getMetadata(),MediaMetadata.METADATA_KEY_TITLE).isEmpty();
            if(!playing&&!named)continue;
            // A pinned player remains controllable while paused. Fall back if it closes.
            int rank=(pinned.equals(c.getPackageName())?4:0)+(playing?2:0)+(named?1:0);
            if(rank>score){score=rank;best=c;}
        }
        return best;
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
    static String key(MediaController c) { return c==null?"":key(c,c.getMetadata()); }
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
