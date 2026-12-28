package com.cinnamley.pawisland;

/** A monotonic clock independent of PCM. Skip missed strokes rather than replaying them. */
final class SlashBeat {
    static final int LIFE=204, WAIT=112;
    private long anchor;
    private int tempo;
    private long last=-1;
    static final class Hit {
        final long time;
        final float center;
        final boolean reverse,captionOnly;
        Hit(long time,long index){
            this.time=time;captionOnly=index<0;
            center=.17f+((index*37)%67)*.01f;
            reverse=(index&1)==1;
        }
    }
    Hit poll(long now,int bpm){
        int rate=Math.max(60,Math.min(240,bpm));
        if(rate!=tempo||now<anchor){tempo=rate;anchor=now;last=-1;}
        long index=(now-anchor)*rate/60000;
        if(index<=last)return null;
        last=index;
        return new Hit(now,index);
    }
}
