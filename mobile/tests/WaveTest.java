package com.cinnamley.pawisland;

import java.util.Arrays;

/** No Android dependencies. Run against the exact analyser and interpolation in the APK. */
public final class WaveTest {
    static void check(boolean pass,String what){if(!pass)throw new AssertionError(what);}
    private static float peak(float[] values){
        float peak=0;
        for(float v:values)peak=Math.max(peak,Math.abs(v));
        return peak;
    }
    public static void main(String[] args){
        for(int hz:new int[]{44100,48000,96000})for(int size:new int[]{512,1024,2048}){
            byte[] fft=new byte[size],pcm=new byte[size];
            int low=2*Math.max(1,Math.round(95f*size/hz));
            for(int i=0;i<size;i++)pcm[i]=(byte)(128+90*Math.sin(Math.PI*low*i/size));
            PcmSpectrum analyser=new PcmSpectrum(size);
            check(analyser.transform(pcm,fft),"PCM capture");
            check(Math.abs(fft[low+1]+90)<=1&&Math.abs(fft[low])<=1,"bin amplitude and phase");
            check(new Rhythm().sample(fft,pcm,hz,0).light(0,1)>.90f,"PCM to bass");
            byte[] known=fft.clone();
            check(analyser.transform(pcm,fft)&&Arrays.equals(known,fft),"reused FFT scratch");
            Arrays.fill(pcm,(byte)128);
            check(!analyser.transform(pcm,fft),"silent PCM");
            check(Arrays.equals(fft,new byte[size]),"clear last signal");
            for(int i=0;i<size;i++)pcm[i]=(byte)(128+90*Math.sin(Math.PI*low*i/size));
            Rhythm r=new Rhythm();
            WaveMotion w=new WaveMotion();
            fft[low]=100;
            Rhythm.Frame initial=r.sample(fft,pcm,hz,0);
            check(initial.light(0,1)>.95f,"bass immediately on first packet");
            check(initial.light(0,0)==0,"zero strength");
            check(initial.light(0,.5f)<initial.light(0,1),"strength");
            check(peak(initial.trace)>.5f,"real contour");
            float[] before=initial.trace.clone();
            fft[low]=0;
            Rhythm.Frame gap=r.sample(fft,pcm,hz,22);
            check(gap.light(50,1)<.38f,"release");
            fft[low]=96;
            Rhythm.Frame second=r.sample(fft,pcm,hz,55);
            check(second.light(55,1)>.94f,"double hit without countdown");
            check(second.light(355,1)==0,"stale");
            check(second.light(54,1)==0,"clock reversal");
            check(Arrays.equals(initial.trace,before),"published frames cannot be overwritten");
            for(int fps:new int[]{30,60,90,120}){
                w.update(second,55,1f/fps,1);
                check(peak(w.front)>0&&peak(w.front)<=1,"bounded motion");
                check(w.front[0]==0&&w.front[w.front.length-1]==0,"fixed endpoints");
            }
            w.update(second,355,.01f,1);
            check(w.level==0&&peak(w.front)==0&&peak(w.echo)==0,"no stale animation");
            Arrays.fill(pcm,(byte)128);
            check(peak(r.sample(fft,pcm,hz,400).trace)>0,"flat PCM uses FFT");
            check(peak(r.sample(fft,hz,430).trace)>0,"FFT-only drivers");
            Arrays.fill(fft,(byte)0);
            fft[2*(size/12)]=100;
            Rhythm.Frame treble=r.sample(fft,pcm,hz,820);
            check(treble.light(820,1)==0&&peak(treble.trace)>0,"treble drives line but not glow");
            Arrays.fill(fft,(byte)0);fft[0]=fft[1]=127;
            check(peak(r.sample(fft,pcm,hz,901).trace)==0,"idle DC and Nyquist");
        }
        System.out.println("Wave 2D: 9 audio configurations and 4 display rates passed");
    }
}
