package com.cinnamley.pawisland;

import android.content.*;
import android.os.SystemClock;
import java.util.Locale;

final class Focus {
    private final SharedPreferences prefs;
    Focus(Context c) { prefs = c.getSharedPreferences("focus", Context.MODE_PRIVATE); }
    void start(int minutes) {
        prefs.edit().putLong("end", SystemClock.elapsedRealtime()+minutes*60000L).apply();
    }
    void reset() { prefs.edit().remove("end").apply(); }
    String label() {
        long end = prefs.getLong("end", 0);
        if (end == 0) return "Chưa bắt đầu";
        long remaining = end - SystemClock.elapsedRealtime();
        // An elapsed-realtime deadline cannot survive a reboot.
        if (remaining > 45*60000L) { reset(); return "Chưa bắt đầu"; }
        if (remaining <= 0) return "Hoàn thành!";
        long seconds = (remaining+999)/1000;
        return String.format(Locale.ROOT, "%02d:%02d", seconds/60, seconds%60);
    }
}
