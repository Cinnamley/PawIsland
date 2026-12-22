package com.cinnamley.pawisland;

/** Detect a rise above the local bass floor. An attack has one immutable timestamp. */
final class BeatHistory {
    final long[] times=new long[20];
    final float[] levels=new float[times.length];
    int count;
    private float floor,peak,valley;
    private boolean armed=true;
    private long last=-1;
    void clear(){last=-1;armed=true;count=0;floor=peak=valley=0;}
    boolean sample(long now,float bass){return sample(now,bass,1.6f);}
    boolean sample(long now,float bass,float sensitivity){
        if(last==now)return false;
        if(last<0||now<last||now-last>550)clear();
        long dt=last<0?0:now-last;
        last=now;
        while(count>0&&now-times[count-1]>=2600)count--;
        bass=Float.isFinite(bass)?Math.min(1,Math.max(0,bass)):0;
        float gain=Math.min(3,Math.max(.5f,sensitivity));
        peak=Math.max(peak,bass);
        if(!armed&&(bass<.035f||bass<peak*.72f)){armed=true;valley=bass;}
        valley=Math.min(bass,valley);
        float lift=bass-Math.min(floor,valley+.035f);
        boolean launch=armed&&bass>=.065f&&lift>Math.max(.065f/gain,.095f*floor)
                &&(count==0||now-times[0]>=145);
        if(launch){
            int n=Math.min(count,times.length-1);
            System.arraycopy(times,0,times,1,n);
            System.arraycopy(levels,0,levels,1,n);
            times[0]=now;
            // Soft knee keeps accents distinct even on a compressed recording.
            float drive=gain*(float)Math.sqrt(lift);
            levels[0]=Math.min(1,drive/(.63f+.5f*drive)*1.04f);
            count=n+1;armed=false;peak=valley=bass;
        }
        floor=dt==0?bass:floor+(bass-floor)*(1-(float)Math.exp(-dt/(bass>floor?120.:36.)));
        return launch;
    }
}
