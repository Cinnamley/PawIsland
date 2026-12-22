package com.cinnamley.pawisland;

import android.content.*;
import android.os.SystemClock;
import android.provider.Settings;
import java.util.Locale;

final class Focus {
    private final SharedPreferences prefs;
    private final int boot;
    Focus(Context c){
        prefs=c.getSharedPreferences("focus",Context.MODE_PRIVATE);
        boot=Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,-1);
        if(prefs.contains("end")&&(prefs.getInt("boot",boot)!=boot||remaining()>duration()))reset();
    }
    void start(int minutes){
        long duration=minutes*60000L;
        prefs.edit().putLong("duration",duration).putInt("boot",boot)
            .putLong("end",SystemClock.elapsedRealtime()+duration).remove("held").apply();
    }
    void toggle(){
        long left=remaining();
        if(left<=0)return;
        if(paused())prefs.edit().remove("held").putLong("end",SystemClock.elapsedRealtime()+left).apply();
        else prefs.edit().putLong("held",left).remove("end").apply();
    }
    void reset(){prefs.edit().remove("end").remove("held").remove("duration").apply();}
    boolean paused(){return prefs.contains("held");}
    boolean started(){return paused()||prefs.contains("end");}
    long duration(){return prefs.getLong("duration",45*60000L);}
    long remaining(){
        return Math.max(0,prefs.getLong("held",prefs.getLong("end",0)-SystemClock.elapsedRealtime()));
    }
    float progress(){return started()?1f-Math.min(1f,remaining()/(float)Math.max(1,duration())):0;}
    String label(){
        if(!started())return "Chưa bắt đầu";
        long seconds=(remaining()+999)/1000;
        if(seconds==0)return "Hoàn thành!";
        return String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60);
    }
}
