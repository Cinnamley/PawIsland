package com.cinnamley.pawisland;

import android.graphics.*;

/** Runs on the existing media worker. Keep only two opaque accent colors. */
final class AlbumColors {
    private final int[] pixels=new int[24*24],votes=new int[24];
    private final float[] hsv=new float[3];
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect tile=new Rect(0,0,24,24);
    private final Bitmap small=Bitmap.createBitmap(24,24,Bitmap.Config.ARGB_8888);
    private final Canvas canvas=new Canvas(small);
    private int signature;
    private long cached;
    long extract(Bitmap cover){
        if(cover==null||cover.isRecycled())return 0;
        Bitmap source=cover;
        try{
            if(cover.getConfig()==Bitmap.Config.HARDWARE){
                source=cover.copy(Bitmap.Config.ARGB_8888,false);
                if(source==null)return 0;
            }
            small.eraseColor(0);
            canvas.drawBitmap(source,null,tile,paint);
            small.getPixels(pixels,0,24,0,0,24,24);
            int hash=java.util.Arrays.hashCode(pixels);
            if(hash==signature&&cached!=0)return cached;
            java.util.Arrays.fill(votes,0);
            for(int pixel:pixels){
                if(Color.alpha(pixel)<160)continue;
                Color.colorToHSV(pixel,hsv);
                if(hsv[1]<.14f||hsv[2]<.14f)continue;
                votes[Math.round(hsv[0]/15)%24]+=Math.round(100*hsv[1]*hsv[2]);
            }
            int a=0,b=-1;
            for(int i=1;i<24;i++)if(votes[i]>votes[a])a=i;
            if(votes[a]==0)return 0;
            for(int i=0;i<24;i++){
                int distance=Math.abs(i-a);
                if(distance>=3&&distance<=21&&votes[i]>votes[a]/12&&(b<0||votes[i]>votes[b]))b=i;
            }
            signature=hash;
            int primary=color(a,.66f),secondary=color(b<0?(a+3)%24:b,.52f);
            return cached=((long)primary<<32)|(secondary&0xffffffffL);
        }catch(RuntimeException badCover){return 0;}
        finally{if(source!=null&&source!=cover)source.recycle();}
    }
    private int color(int bin,float saturation){
        hsv[0]=bin*15;hsv[1]=saturation;hsv[2]=1;return Color.HSVToColor(hsv);
    }
}
