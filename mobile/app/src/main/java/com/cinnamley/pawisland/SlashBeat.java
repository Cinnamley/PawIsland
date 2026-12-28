package com.cinnamley.pawisland;

/** A free-running clock with phase correction from stable stereo onsets. */
final class SlashBeat {
    static final int LIFE=204, WAIT=112;
    private long anchor;
    private int tempo;
    private long last=-1;
    static final class Hit {
        final long time;
        final int life;
        final float center;
        final float slope;
        final boolean reverse,captionOnly;
        Hit(long time,long index){
            this(time,index,LIFE);
        }
        Hit(long time,long index,int life){
            this(time,index,life,0,false);
        }
        Hit(long time,long index,int life,float pan,boolean angled){
            this.life=life;
            slope=angled&&index%3!=0?((index&1)==0?.16f:-.16f):0;
            this.time=time;captionOnly=index<0;
            center=.17f+((index*37)%67)*.01f;
            reverse=angled&&Math.abs(pan)>.18f?pan<0:(index&1)==1;
        }
    }
    private double due;
    private long sequence,previous=-10000;
    private TempoTracker.Pulse applied;
    Hit follow(long now,int fallback,TempoTracker.Pulse pulse){
        boolean live=pulse!=null&&pulse.fresh(now);
        double period=live?pulse.period:60000./Math.max(60,Math.min(500,fallback));
        if(due==0)due=now;
        if(live&&pulse!=applied){
            double nearest=pulse.beat+Math.rint((due-pulse.beat)/period)*period;
            if(applied==null||Math.abs(applied.period-period)>period*.10){
                nearest=pulse.beat+Math.floor((now-pulse.beat)/period)*period;
                if(now-nearest>Math.min(85,period*.42))nearest+=period;
                due=nearest;
            }else due+=(nearest-due)*.32;
            applied=pulse;
        }else if(!live&&applied!=null){
            applied=null;due=Math.max(now,previous+period);
        }
        if(now<due)return null;
        due+=period*(1+Math.floor((now-due)/period));
        if(now-previous<period*.65)return null;
        previous=now;
        return new Hit(now,sequence++,Math.min(LIFE,(int)(period*.9)));
    }
    Hit poll(long now,int bpm){
        int rate=Math.max(60,Math.min(TempoTracker.MAX,bpm));
        if(rate!=tempo||now<anchor){tempo=rate;anchor=now;last=-1;}
        long index=(now-anchor)*rate/60000;
        if(index<=last)return null;
        last=index;
        return new Hit(now,index,Math.min(LIFE,54000/rate));
    }
}
