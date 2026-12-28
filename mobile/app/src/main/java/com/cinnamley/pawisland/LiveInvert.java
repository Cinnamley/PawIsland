package com.cinnamley.pawisland;

import android.graphics.Bitmap;
import java.nio.ByteBuffer;

/** A low-resolution coverage map, never a screenshot. Published once per sample. */
final class LiveInvert {
    static final int INTERVAL=50, MAX_AGE=240;
    final int width,height;
    final byte[] coverage;
    final long time;
    final Lrc.Line line;
    final SlashBeat.Hit hit;
    LiveInvert(int width,int height,byte[] coverage,long time,Lrc.Line line,SlashBeat.Hit hit){
        this.width=width;this.height=height;this.coverage=coverage;
        this.time=time;this.line=line;this.hit=hit;
    }
    static boolean due(long now,long last,boolean changed){
        return changed||now-last>=INTERVAL;
    }
    private static int mix(int a,int b,int weight){
        int rb=(((a&0xff00ff)*(256-weight)+(b&0xff00ff)*weight)>>>8)&0xff00ff;
        int g=(((a&0xff00)*(256-weight)+(b&0xff00)*weight)>>>8)&0xff00;
        return 0xff000000|rb|g;
    }
    static void repair(int[] pixels,int w,int h,byte[] covered){
        repair(pixels,w,h,covered,new short[w*h]);
    }
    // Blend vertical and horizontal estimates. Prefer the shorter gap, so
    // long vertical stems no longer stretch a distant background into stripes.
    private static void repair(int[] pixels,int w,int h,byte[] covered,short[] spans){
        for(int axis=0;axis<2;axis++){
            int count=axis==0?w:h,length=axis==0?h:w,step=axis==0?w:1;
            for(int i=0;i<count;i++){
                int base=axis==0?i:i*w;
                int k=0;
                while(k<length){
                    if(covered[base+k*step]==0){k++;continue;}
                    int start=k;
                    while(k<length&&covered[base+k*step]!=0)k++;
                    if(start==0&&k==length){
                        if(axis==0)for(int j=0;j<length;j++)spans[base+j*step]=0;
                        continue;
                    }
                    int a=pixels[base+(start==0?k:start-1)*step];
                    int b=k==length?a:pixels[base+k*step];
                    int span=k-start+1;
                    for(int j=start;j<k;j++){
                        int pos=base+j*step;
                        int color=mix(a,b,(j-start+1)*256/span);
                        if(axis==0){
                            pixels[pos]=color;spans[pos]=(short)span;
                        }else{
                            int v=spans[pos];
                            int weight=v==0?256:Math.round(256f*v*v/(v*v+span*span));
                            pixels[pos]=mix(pixels[pos],color,weight);
                        }
                    }
                }
            }
        }
    }

    /** Worker-owned scratch arrays. Publish only the requested cropped bitmap. */
    static final class Samples {
        private int[] pixels=new int[0];
        private short[] spans=new short[0];
        private byte[] blocked=new byte[0];
        Bitmap band(ByteBuffer rgba,int stride,int w,int h,int top,int bottom,LiveInvert map,LiveInvert previous){
            int lo=Math.max(0,top-h/20),hi=Math.min(h,bottom+h/20);
            int size=(hi-lo)*w;
            if(pixels.length<size){pixels=new int[size];blocked=new byte[size];spans=new short[size];}
            java.util.Arrays.fill(blocked,0,size,(byte)0);
            int offset=rgba.position();
            rgba=rgba.duplicate().order(java.nio.ByteOrder.BIG_ENDIAN);
            int pad=Math.max(1,w/map.width);
            for(int y=lo;y<hi;y++){
                int row=offset+y*stride,base=(y-lo)*w;
                int my=y*map.height/h;
                for(int x=0;x<w;x++){
                    int v=rgba.getInt(row+x*4);
                    pixels[base+x]=0xff000000|(v>>>8);
                    int mx=x*map.width/w;
                    if(!map.blocks(mx,my)&&!(previous!=null&&previous.width==map.width&&
                        previous.height==map.height&&previous.blocks(mx,my)))continue;
                    for(int k=Math.max(0,x-pad);k<=Math.min(w-1,x+pad);k++)blocked[base+k]=1;
                }
            }
            repair(pixels,w,hi-lo,blocked,spans);
            Bitmap out=Bitmap.createBitmap(pixels,(top-lo)*w,w,w,bottom-top,Bitmap.Config.ARGB_8888);
            java.util.Arrays.fill(pixels,0,size,0);
            return out;
        }
    }
    private boolean blocks(int x,int y){
        int p=y*width+x;
        return coverage[p]!=0||(y>0&&coverage[p-width]!=0)||(y+1<height&&coverage[p+width]!=0);
    }
}
