package com.cinnamley.pawisland;

import android.os.Build;

/** Immutable analyser output is sampled once per UI timestamp, shared by the overlay windows. */
final class MusicInput {
    private static final MusicInput FRAME=new MusicInput();
    private StereoBass.Levels pair;
    private Rhythm.Frame mono;
    private long stamp=-1;
    float elevation,spread;
    float left,right,pan,waterPan,lightL,lightR;
    boolean stereo;
    static MusicInput read(long now){
        boolean selected=Build.VERSION.SDK_INT>=29&&StereoService.active;
        StereoBass.Levels s=selected?StereoService.latest:null;
        Rhythm.Frame f=selected?null:OutputSpectrum.latest;
        MusicInput out=FRAME;
        if(out.stamp==now&&out.pair==s&&out.mono==f)return out;
        out.stamp=now;out.pair=s;out.mono=f;
        out.stereo=s!=null&&s.fade(now)>0;
        float level=f!=null&&f.fresh(now)?f.bass:0;
        out.left=out.stereo?s.water(now,false):level;
        out.right=out.stereo?s.water(now,true):level;
        out.waterPan=out.stereo?s.waterPan():0;
        out.pan=out.stereo?s.pan():0;
        out.lightL=out.stereo?s.light(now,false):level;
        out.lightR=out.stereo?s.light(now,true):level;
        out.elevation=out.stereo?s.elevation():level>0?1:0;
        out.spread=out.stereo?s.spread:0;
        return out;
    }
    float peak(){return Math.max(left,right);}
}
