package com.cinnamley.pawisland;

import android.graphics.*;

/** Four feathered rails with a stereo focus. Frequency controls visual elevation only. */
final class PerimeterGlow {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix=new Matrix();
    private final Shader[] wash=new Shader[2],spot=new Shader[2];
    private final int[] colors=new int[2];
    private float x,y,spread;
    private long last=-1;

    private void palette(int i,int color){
        if(wash[i]!=null&&colors[i]==color)return;
        colors[i]=color;
        wash[i]=new LinearGradient(0,0,0,1,color,color&0xffffff,Shader.TileMode.CLAMP);
        spot[i]=new RadialGradient(0,0,1,color,color&0xffffff,Shader.TileMode.CLAMP);
    }

    void draw(Canvas c,int w,int h,int edge,long now,int a,int b,float left,float right,
              float pan,float elevation,float width){
        float power=Math.min(1,Math.max(left,right));
        if(power<=.003f||edge<=0)return;
        palette(0,a);palette(1,b);
        float k=last<0||now-last>180?1:1-(float)Math.exp(-(now-last)/56.);
        last=now;
        x+=(pan-x)*k;y+=(elevation-y)*k;spread+=(width-spread)*k;
        float depth=Math.min(edge,.24f*Math.min(w,h))*(.46f+.54f*power);
        // Local x runs along an edge, y points inward.
        int save=c.save();
        rail(c,w,depth,0,x,power*(.64f-.36f*y));
        c.translate(0,h);c.scale(1,-1);
        rail(c,w,depth,1,x,power*(.64f+.36f*y));
        c.restoreToCount(save);
        save=c.save();c.rotate(90);c.scale(1,-1);
        rail(c,h,depth,0,y,power*(.56f-.44f*x));
        c.translate(0,w);c.scale(1,-1);
        rail(c,h,depth,1,y,power*(.56f+.44f*x));
        c.restoreToCount(save);
    }

    private void rail(Canvas c,float len,float depth,int i,float direction,float intensity){
        matrix.setScale(1,depth);
        wash[i].setLocalMatrix(matrix);
        paint.setShader(wash[i]);paint.setAlpha(Math.round(105*intensity));
        c.drawRect(0,0,len,depth,paint);
        float center=len*(.5f+.46f*direction),span=len*(.31f+.28f*spread);
        matrix.setScale(span,depth);matrix.postTranslate(center,0);
        spot[i].setLocalMatrix(matrix);
        paint.setShader(spot[i]);paint.setAlpha(Math.round(244*intensity));
        c.drawRect(Math.max(0,center-span),0,Math.min(len,center+span),depth,paint);
        paint.setShader(null);paint.setColor(colors[i]);paint.setAlpha(Math.round(218*intensity));
        c.drawRect(0,0,len,Math.max(1,depth*.055f),paint);
    }
}
