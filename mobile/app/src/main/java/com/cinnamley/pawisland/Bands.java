package com.cinnamley.pawisland;

final class Bands {
    // Visualizer FFT packs signed real/imaginary pairs, except DC and Nyquist.
    static int[] levels(byte[] fft,int hz){
        int[] levels=new int[24];
        int start=1;
        for(int i=0;i<levels.length;i++){
            double edge=180*(Math.pow(1+16000.0/180,(i+1)/24.0)-1);
            int end=Math.min(fft.length/2,Math.max(start+1,(int)Math.round(edge*fft.length/hz)));
            int peak=0;
            for(int k=start;k<end;k++){
                int re=fft[2*k],im=fft[2*k+1];
                peak=Math.max(peak,re*re+im*im);
            }
            levels[i]=Math.min(100,(int)Math.round(100*Math.log1p(Math.sqrt(peak))/Math.log(128)));
            start=end;
        }
        return levels;
    }
}
