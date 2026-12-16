package com.cinnamley.pawisland;

import android.content.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.SystemClock;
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
    static String value(MediaController c, String key) {
        MediaMetadata m = c == null ? null : c.getMetadata();
        String value = m == null ? null : m.getString(key);
        if ((value == null || value.isEmpty()) && m != null) {
            if (MediaMetadata.METADATA_KEY_TITLE.equals(key)) value=m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
            if (MediaMetadata.METADATA_KEY_ARTIST.equals(key)) value=m.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
        }
        return value == null ? "" : value;
    }
    static String title(MediaController c) { return value(c, MediaMetadata.METADATA_KEY_TITLE); }
    static String artist(MediaController c) { return value(c, MediaMetadata.METADATA_KEY_ARTIST); }
    static String key(MediaController c) {
        if (c == null || title(c).isEmpty()) return "";
        return c.getPackageName() + "\n" + title(c) + "\n" + artist(c) + "\n" +
                value(c, MediaMetadata.METADATA_KEY_ALBUM);
    }
    static long position(MediaController c) {
        PlaybackState s = c == null ? null : c.getPlaybackState();
        if (s == null) return 0;
        long pos = s.getPosition();
        if (s.getState() == PlaybackState.STATE_PLAYING && s.getLastPositionUpdateTime() > 0)
            pos += (long) (Math.max(0, SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
        MediaMetadata m = c.getMetadata();
        long duration = m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION);
        return Math.max(0, duration > 0 ? Math.min(pos, duration) : pos);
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
