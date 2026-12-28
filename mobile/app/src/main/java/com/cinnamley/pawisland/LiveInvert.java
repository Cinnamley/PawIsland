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
    // Only the composited screen is available. Interpolate across covered runs
    // using clear pixels on both sides, never the previous negative itself.
    static void repair(int[] pixels,int w,int h,byte[] covered){
        for(int x=0;x<w;x++){
            int y=0;
            while(y<h){
                if(covered[y*w+x]==0){y++;continue;}
                int start=y;
                while(y<h&&covered[y*w+x]!=0)y++;
                if(start==0&&y==h)continue;
                int a=pixels[(start==0?y:start-1)*w+x];
                int b=y==h?a:pixels[y*w+x];
                for(int k=start;k<y;k++){
                    int f=(k-start+1)*256/(y-start+1);
                    int rb=(((a&0xff00ff)*(256-f)+(b&0xff00ff)*f)>>>8)&0xff00ff;
                    int g=(((a&0xff00)*(256-f)+(b&0xff00)*f)>>>8)&0xff00;
                    pixels[k*w+x]=0xff000000|rb|g;
                }
            }
        }
    }

    /** Worker-owned scratch arrays. Publish only the requested cropped bitmap. */
    static final class Samples {
        private int[] pixels=new int[0];
        private byte[] blocked=new byte[0];
        Bitmap band(ByteBuffer rgba,int stride,int w,int h,int top,int bottom,LiveInvert map,LiveInvert previous){
            int lo=Math.max(0,top-h/20),hi=Math.min(h,bottom+h/20);
            int size=(hi-lo)*w;
            if(pixels.length<size){pixels=new int[size];blocked=new byte[size];}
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
            repair(pixels,w,hi-lo,blocked);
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
