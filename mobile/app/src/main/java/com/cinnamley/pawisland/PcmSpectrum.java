package com.cinnamley.pawisland;

import java.util.Arrays;

/** Share one captured window between the contour and light. This also works
 * on drivers that deliver waveform samples but reject native FFT reads. */
final class PcmSpectrum {
    private final int n;
    private final int[] reversed;
    private final float[] re,im,cos,sin,window;
    PcmSpectrum(int size){
        if(size<2||Integer.bitCount(size)!=1)throw new IllegalArgumentException("capture size");
        n=size;
        re=new float[n];im=new float[n];window=new float[n];
        reversed=new int[n];cos=new float[n/2];sin=new float[n/2];
        int shift=32-Integer.numberOfTrailingZeros(n);
        for(int i=0;i<n;i++){
            reversed[i]=Integer.reverse(i)>>>shift;
            double angle=2*Math.PI*i/n;
            window[i]=(float)(.5-.5*Math.cos(angle));
            if(i<n/2){cos[i]=(float)Math.cos(angle);sin[i]=(float)-Math.sin(angle);}
        }
    }
    boolean transform(byte[] pcm,byte[] fft){
        int total=0,max=0,min=255;
        for(byte sample:pcm){
            int b=sample&255;
            total+=b;min=Math.min(min,b);max=Math.max(max,b);
        }
        if(max-min<3){Arrays.fill(fft,(byte)0);return false;}
        float dc=total/(float)n;
        for(int i=0;i<n;i++)re[reversed[i]]=((pcm[i]&255)-dc)*window[i];
        for(int half=1;half<n;half*=2){
            int stride=n/(half*2);
            for(int start=0;start<n;start+=half*2){
                for(int j=0,k=0;j<half;j++,k+=stride){
                    int i=start+j,pair=i+half;
                    float x=cos[k]*re[pair]-sin[k]*im[pair],y=sin[k]*re[pair]+cos[k]*im[pair];
                    re[pair]=re[i]-x;im[pair]=im[i]-y;
                    re[i]+=x;im[i]+=y;
                }
            }
        }
        // Match Visualizer's signed pairs. Hann's coherent gain is 1/2.
        float scale=4f/n;
        fft[0]=fft[1]=0;
        for(int k=1;k<n/2;k++){
            fft[2*k]=quantize(re[k]*scale);
            fft[2*k+1]=quantize(im[k]*scale);
        }
        Arrays.fill(re,0);Arrays.fill(im,0);
        return true;
    }
    private static byte quantize(float n){return (byte)Math.max(-127,Math.min(127,Math.round(n)));}
}
