package com.cinnamley.pawisland;

import android.content.*;
import android.media.MediaMetadata;
import android.media.session.*;
import java.util.*;

final class Media {
    private final Context context;
    Media(Context context) { this.context = context; }

    MediaController active() {
        try {
            MediaSessionManager manager = context.getSystemService(MediaSessionManager.class);
            List<MediaController> controllers = manager.getActiveSessions(new ComponentName(context, MediaAccess.class));
            for (MediaController c : controllers) if (playing(c)) return c;
            for (MediaController c : controllers) if (c.getMetadata() != null) return c;
        } catch (SecurityException ignored) {}
        return null;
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
