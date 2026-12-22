package com.cinnamley.pawisland;

/** Device state transitions are independent of the activity and playback clocks. */
final class DeviceState {
    static final int NONE=0, PLUG=1, UNPLUG=2, LOW=3, FULL=4, CHARGING=5, HOLD=6;
    int percent=-1;
    boolean plugged,charging,full;
    int update(int level,int scale,boolean connected,boolean chargingNow,boolean atFull){
        if(scale<=0||level<0)return NONE;
        int old=percent;
        boolean prior=plugged,wasFull=full,wasCharging=charging;
        percent=Math.min(100,Math.round(100f*level/scale));
        plugged=connected;
        full=atFull&&connected;
        charging=chargingNow&&connected&&!full;
        if(old<0)return NONE;
        if(full&&!wasFull)return FULL;
        if(prior!=plugged)return plugged?PLUG:UNPLUG;
        if(!plugged&&old>15&&percent<=15)return LOW;
        if(plugged&&charging!=wasCharging)return charging?CHARGING:HOLD;
        return NONE;
    }
    String label(){
        if(percent<0)return "Đang đọc pin";
        if(full)return "Đã sạc đầy";
        if(charging)return "Đang sạc";
        if(plugged)return "Đã cắm nguồn";
        return percent<=15?"Pin yếu":"Đang dùng pin";
    }
    static boolean allowNotice(boolean enabled,boolean locked,boolean quiet,boolean own,
                               boolean persistent,boolean grouped,boolean secret,boolean media){
        return enabled&&!locked&&!quiet&&!own&&!persistent&&!grouped&&!secret&&!media;
    }
    static final class Burst {
        private String last="";
        private long when=-1;
        private int count;
        int accept(String pkg,long now){
            if(!pkg.equals(last)||now<when||now-when>4000)count=0;
            else if(now-when<500)return 0;
            last=pkg;when=now;
            return count=Math.min(99,count+1);
        }
        void clear(){last="";count=0;when=-1;}
    }
}
