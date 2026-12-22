package com.cinnamley.pawisland;

import android.graphics.*;

/** Local x follows the waterline. Positive simulated height points out of the liquid. */
final class WaterSurface {
    final WaterField field=new WaterField();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path line=new Path(),body=new Path(),glints=new Path();
    private void ink(int color,float alpha,float size){
        p.setColor(color);p.setAlpha(Math.round(255*Math.max(0,Math.min(1,alpha))));
        p.setStyle(size==0?Paint.Style.FILL:Paint.Style.STROKE);
        p.setStrokeWidth(size);
    }
    private static float heightAt(float value){
        return value*1.75f/(1+.75f*Math.abs(value));
    }
    void draw(Canvas c,float width,float depth,int first,int second,float opacity){
        if(opacity<=.002f||width<=0||depth<=0)return;
        float dx=width/WaterField.END,amp=depth*.98f,weight=Math.max(.65f,Math.min(depth*.08f,width/132));
        float[] h=field.height;
        line.rewind();line.moveTo(0,0);glints.rewind();
        for(int i=1;i<=WaterField.END;i++){
            float x=i*dx,y=-amp*heightAt(h[i]);
            line.lineTo(x,y);
            if(h[i]-h[i-1]>.019f){
                glints.moveTo(x-dx,-amp*heightAt(h[i-1]));glints.lineTo(x,y);
            }
        }
        body.set(line);body.lineTo(width,depth);body.lineTo(0,depth);body.close();
        ink(second,opacity*.26f,0);c.drawPath(body,p);
        ink(first,opacity*.22f,weight*4);c.drawPath(line,p);
        ink(first,opacity*.94f,weight*1.45f);c.drawPath(line,p);
        ink(0xffeeffff,opacity,weight);c.drawPath(glints,p);
        ink(0xffedffff,opacity,0);
        for(int i=0;i<field.alive.length;i++)if(field.alive[i])
            c.drawCircle(field.x[i]*dx,-amp*field.y[i],weight*(.64f+.21f*(i%3)),p);
    }
    void island(Canvas c,float x,float y,float width,float half,int a,int b){
        c.save();c.clipRect(x,y-half,x+width,y+half);
        c.translate(x,y+half*.12f);
        draw(c,width,half,a,b,.32f+.68f*field.energy);
        c.restore();
    }
}
