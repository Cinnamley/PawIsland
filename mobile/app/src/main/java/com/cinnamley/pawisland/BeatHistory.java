package com.cinnamley.pawisland;

/** Keep each attack alive for its own animation, independent of render size. */
final class BeatHistory {
    // At 25% speed the longest particle lives 2560 ms. Hits are >= 145 ms apart.
    final long[] times=new long[19];
    final float[] levels=new float[times.length];
    int count;
    private long last=-1;
    private float baseline,previous;
    private boolean armed=true;
    void sample(long now,float bass){
        if(last==now)return;
        if(last<0||now<last||now-last>2700){
            count=0;baseline=previous=0;armed=true;
        }
        long dt=Math.max(0,Math.min(400,now-last));
        last=now;
        while(count>0&&now-times[count-1]>=2560)count--;
        float rise=bass-baseline;
        if(rise<.035f||bass<.1f)armed=true;
        if(armed&&rise>.09f&&bass>.12f&&bass>previous&&
                (count==0||now-times[0]>=145)){
            int n=Math.min(count,times.length-1);
            System.arraycopy(times,0,times,1,n);
            System.arraycopy(levels,0,levels,1,n);
            times[0]=now;levels[0]=bass;count=n+1;
            armed=false;
        }
        baseline+=rise*(1-(float)Math.exp(-dt/104.));
        previous=bass;
    }
}
