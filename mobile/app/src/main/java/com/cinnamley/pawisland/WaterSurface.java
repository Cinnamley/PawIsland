package com.cinnamley.pawisland;

import android.graphics.*;

/** The surface normal controls both the refracted ray and the narrow specular highlight. */
final class WaterSurface {
    Vfx.Effect bloom;
    private final Bloom halo=new Bloom();
    final ChevronRun arrows=new ChevronRun();
    boolean chevrons;
    final WaterField field=new WaterField();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path line=new Path(),body=new Path(),caustic=new Path(),glints=new Path();
    private final Matrix matrix=new Matrix();
    private Shader wash,ridge;
    private int a,b;
    boolean refraction=true;
    private void palette(int first,int second){
        if(wash!=null&&a==first&&b==second)return;
        a=first;b=second;
        wash=new LinearGradient(0,-1,0,1,first,second&0xffffff,Shader.TileMode.CLAMP);
        ridge=new LinearGradient(0,0,1,0,new int[]{second,first,0xfff6fcff,first,second},
            new float[]{0,.32f,.5f,.68f,1},Shader.TileMode.CLAMP);
    }
    private void ink(int tint,float alpha,float width){
        p.setShader(null);p.setColor(tint);p.setAlpha(Math.round(255*Math.max(0,Math.min(1,alpha))));
        p.setStyle(width==0?Paint.Style.FILL:Paint.Style.STROKE);
        p.setStrokeWidth(width);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);
    }
    static float heightAt(float v){return v*(1.32f-.32f*v);}
    void draw(Canvas c,float width,float depth,int first,int second,float opacity){
        if(opacity<=.002f||width<=0||depth<=0||field.energy<=0)return;
        if(chevrons){arrows.draw(c,field,width,depth,first,second,Math.min(1,opacity),halo,bloom);return;}
        palette(first,second);
        float dx=width/WaterField.END,amp=depth*.98f;
        float weight=Math.max(.65f,Math.min(depth*.087f,width/128));
        float[] h=field.height;
        matrix.setScale(width,depth);ridge.setLocalMatrix(matrix);wash.setLocalMatrix(matrix);
        line.rewind();glints.rewind();caustic.rewind();
        float lastX=0,lastY=0;
        for(int i=0;i<=WaterField.END;i++){
            float x=i*dx,y=-amp*heightAt(h[i]);
            if(i==0)line.moveTo(x,y);
            else line.quadTo(lastX,lastY,(x+lastX)*.5f,(y+lastY)*.5f);
            float slope=(heightAt(h[Math.min(i+1,WaterField.END)])-heightAt(h[Math.max(i-1,0)]))*amp/(2*dx);
            if(refraction&&h[i]>.005f){
                float offset=WaterOptics.offset(slope,depth-y);
                float under=y+(depth-y)*(.42f-.19f*h[i]);
                if(i==0||h[i-1]<=.005f)caustic.moveTo(x+offset,under);
                else caustic.lineTo(x+offset,under);
            }
            if(h[i]>.08f&&slope>.025f){glints.moveTo(lastX,lastY);glints.lineTo(x,y);}
            lastX=x;lastY=y;
        }
        line.lineTo(width,0);
        body.set(line);body.lineTo(width,depth);body.lineTo(0,depth);body.close();
        ink(first,.78f*opacity,0);p.setShader(wash);c.drawPath(body,p);
        if(refraction){
            ink(second,.31f*opacity,weight*3);c.drawPath(caustic,p);
            ink(0xffcdf6ff,.65f*opacity,weight*.62f);c.drawPath(caustic,p);
        }
        halo.stroke(c,line,bloom,first,opacity,weight,depth*.52f);
        ink(first,.2f*opacity,weight*3.6f);c.drawPath(line,p);
        ink(first,opacity,weight);p.setShader(ridge);c.drawPath(line,p);
        ink(0xfffaffff,opacity,weight*.76f);c.drawPath(glints,p);
        ink(0xffeaffff,opacity,0);
        for(int i=0;i<field.alive.length;i++)if(field.alive[i])
            c.drawCircle(field.x[i]*dx,-amp*field.y[i],weight*(.71f+.12f*(i%3)),p);
    }
    void drawUpward(Canvas c,float width,float height,int first,int second,float opacity){
        if(opacity<=.002f||width<=0||height<=0||field.energy<=0)return;
        arrows.drawUpward(c,field,width,height,first,second,Math.min(1,opacity),halo,bloom);
    }
    void island(Canvas c,float x,float y,float width,float half,int a,int b){
        c.save();c.clipRect(x,y-half,x+width,y+half);
        c.translate(x,chevrons?y:y+half*.16f);
        draw(c,width,half,a,b,(float)Math.sqrt(field.energy));
        c.restore();
    }
}
