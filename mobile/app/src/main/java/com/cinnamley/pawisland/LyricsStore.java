package com.cinnamley.pawisland;

import android.content.*;
import java.util.*;

final class LyricsStore {
    private final SharedPreferences prefs;
    private String cachedKey = "", cachedRaw = "";
    private List<Lrc.Line> cached = Collections.emptyList();
    LyricsStore(Context c) { prefs = c.getSharedPreferences("lyrics", Context.MODE_PRIVATE); }
    void save(String key, String raw) {
        if (key.isEmpty()) return;
        // One local import at a time; no network or notification content.
        prefs.edit().putString("track", key).putString("raw", raw).apply();
    }
    String current(String key, long position) {
        if (key.isEmpty() || !key.equals(prefs.getString("track", ""))) return "";
        String raw = prefs.getString("raw", "");
        if (!key.equals(cachedKey) || !raw.equals(cachedRaw)) {
            cachedKey = key; cachedRaw = raw; cached = Lrc.parse(raw);
        }
        return Lrc.active(cached, position);
    }
}
