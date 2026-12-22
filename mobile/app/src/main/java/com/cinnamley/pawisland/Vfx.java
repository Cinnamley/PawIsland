package com.cinnamley.pawisland;

import android.content.SharedPreferences;

/** A preset changes only styling. It never starts capture. */
final class Vfx {
    static final int BASS_DP=18, DEFAULT_EDGE_DP=36, MAX_EDGE_DP=56;
    static int edgeWidth(boolean stereo,int requested){
        return stereo?Math.min(MAX_EDGE_DP,Math.max(BASS_DP,requested)):BASS_DP;
    }
    static final int FLOW=0,AURA=1,SHOCK=2,BANDS=3,DUST=4,ALBUM=5,CHARGE=6,BLOOM=7;
    static final String[] NAMES={"Stereo Flow","Dynamic Aura","Nhịp ở mép",
        "Gợn bass","Giọt nước","Album Sync","Charging Flow","Bloom"};
    static final String[] INFO={"Ánh sáng theo hướng âm thanh trái và phải trong Audio 3D.",
        "Viền sáng ôm theo camera và đảo nổi.","Mỗi cú bass tạo một lượt chạy dọc hai mép.",
        "Vệt mảnh theo nhịp bass.","Bắn giọt theo bass mạnh khi chọn Sóng nước.",
        "Lấy màu từ bìa bài hát. Dùng màu đã chọn khi thiếu bìa.",
        "Lướt sáng từ dưới lên khi cắm sạc, kể cả lúc không nghe nhạc.",
        "Quầng sáng theo nhạc ở hai mép, viền đảo và sóng bass. Tăng độ nhạy để thấy cả nhịp nhẹ."};
    static final String[] PRESETS={"Chill","Cyber","Stereo","Overdrive"};
    static final String[] PARAMS={"Cường độ","Tốc độ","Độ rộng","Độ nhạy"};
    static final int[][] VALUES={{60,70,75,90},{90,105,90,100},{105,135,100,115},{125,145,115,125}};
    private static final int[] MASKS={
        mask(FLOW,AURA,SHOCK,ALBUM,CHARGE,BLOOM),mask(FLOW,AURA,BANDS,ALBUM,CHARGE,BLOOM),
        mask(FLOW,AURA,SHOCK,BLOOM),mask(FLOW,AURA,SHOCK,BANDS,DUST,ALBUM,CHARGE,BLOOM)
    };
    private static int mask(int... effects){
        int result=0;
        for(int effect:effects)result|=1<<effect;
        return result;
    }
    static boolean tunable(int i){return i<ALBUM||i==BLOOM;}
    // Preserve persisted IDs. Slot 1 belonged to the removed video effect.
    static String key(int i){return "fx."+(i==FLOW?0:i+1);}
    static String key(int i,int j){return key(i)+"."+j;}
    static boolean enabled(SharedPreferences p,int i){
        return p.getBoolean(key(i),i<=SHOCK||i>=ALBUM);
    }
    static void preset(SharedPreferences prefs,int index){
        SharedPreferences.Editor e=prefs.edit().putInt("vfxStyle",index);
        for(int i=0;i<NAMES.length;i++){
            e.putBoolean(key(i),(MASKS[index]&(1<<i))!=0);
            if(tunable(i))for(int j=0;j<4;j++)e.putInt(key(i,j),VALUES[index][j]);
        }
        e.apply();
    }
    static final class Effect {
        boolean on;
        float gain=1,speed=1,width=1,sense=1;
        private final String enabled,level,rate,size,threshold;
        Effect(int i){
            enabled=key(i);level=key(i,0);rate=key(i,1);size=key(i,2);threshold=key(i,3);
        }
        void read(SharedPreferences p,boolean fallback){
            on=p.getBoolean(enabled,fallback);
            gain=p.getInt(level,100)*.01f;speed=p.getInt(rate,100)*.01f;
            width=p.getInt(size,100)*.01f;sense=p.getInt(threshold,100)*.01f;
        }
        float value(float energy){
            if(!on||energy<=0||gain<=0)return 0;
            return Math.min(1,gain*(float)Math.pow(Math.min(1,energy),1/sense));
        }
    }
    final Effect flow=new Effect(FLOW),aura=new Effect(AURA),
        shock=new Effect(SHOCK),bands=new Effect(BANDS),dust=new Effect(DUST),bloom=new Effect(BLOOM);
    boolean following=true,progress=true;
    int font=18,lift,dockMode;
    boolean chevrons=true,refraction=true;
    float waterGain=1.6f;
    void read(SharedPreferences prefs){
        dockMode=Math.max(0,Math.min(2,prefs.getInt("dockMode",DockPlacement.EDGE)));
        following=prefs.getBoolean("dockNext",true);
        progress=prefs.getBoolean("dockProgress",true);
        font=Math.max(14,Math.min(22,prefs.getInt("dockFont",18)));
        lift=Math.max(0,Math.min(88,prefs.getInt("dockLift",0)));
        chevrons=prefs.getInt("bassShape",0)==0;
        refraction=prefs.getBoolean("refraction",true);
        waterGain=prefs.getInt("waterGain",160)*.01f;
        bloom.read(prefs,true);
        flow.read(prefs,true);aura.read(prefs,true);
        shock.read(prefs,true);bands.read(prefs,false);dust.read(prefs,false);
    }
}
