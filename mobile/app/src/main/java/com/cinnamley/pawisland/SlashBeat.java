package com.cinnamley.pawisland;

/** One decision for both overlay windows. A sustained bass note is not a new hit. */
final class SlashBeat {
    static final int LIFE=196, WAIT=112, GAP=350;
    private long sample=-1,lastHit=-GAP;
    private float previousL,previousR;
    private int sequence;

    static final class Hit {
        final long time;
        final float left,right,center;
        final boolean upward;
        Hit(long time,float left,float right,int index){
            this.time=time;this.left=left;this.right=right;
            center=.25f+((index*37)%51)*.01f;
            upward=(index&1)==0;
        }
    }
    Hit poll(StereoBass.Levels levels,long now,float sensitivity){
        if(levels==null||levels.time<=sample||now<levels.time||now-levels.time>80)return null;
        if(levels.time-sample>180)previousL=previousR=0;
        sample=levels.time;
        float l=levels.left,r=levels.right;
        float a=attack(l,previousL,sensitivity),b=attack(r,previousR,sensitivity);
        previousL=l;previousR=r;
        if(now-lastHit<GAP||Math.max(a,b)==0)return null;
        lastHit=now;
        return new Hit(now,a,b,sequence++);
    }
    private static float attack(float bass,float previous,float sensitivity){
        return bass*sensitivity>=.30f&&(bass-previous)*sensitivity>=.085f?
            Math.min(1,bass*sensitivity):0;
    }
}
