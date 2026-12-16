package com.cinnamley.pawisland;

import android.graphics.*;

/** Canvas in panel coordinates. All paths, point arrays and paints are reused. */
final class Wave2D {
    static final String[] STYLES={"Dải lụa","Đối xứng","Nét mảnh"};
    final WaveMotion motion=new WaveMotion();
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path main=new Path(),back=new Path(),silk=new Path(),fill=new Path();
    private final Matrix matrix=new Matrix();
    private final float[] top=new float[WaveSignal.POINTS],bottom=new float[WaveSignal.POINTS],middle=new float[WaveSignal.POINTS];
    private Shader ink,haze;
    private int a,b;
    int style;
    Wave2D(){
        brush.setStrokeCap(Paint.Cap.ROUND);
        brush.setStrokeJoin(Paint.Join.ROUND);
    }
    private void palette(int first,int second){
        if(ink!=null&&first==a&&second==b)return;
        a=first;b=second;
        float[] stops={0,.10f,.34f,.54f,.78f,.93f,1};
        ink=new LinearGradient(0,0,1,0,
            new int[]{a&0xffffff,a,Color.rgb((Color.red(a)+255)/2,(Color.green(a)+255)/2,(Color.blue(a)+255)/2),
                0xffeeffff,b,b,b&0xffffff},stops,Shader.TileMode.CLAMP);
        haze=new LinearGradient(0,0,1,0,new int[]{a&0xffffff,a,a,b,b,b&0xffffff},
            new float[]{0,.1f,.35f,.7f,.9f,1},Shader.TileMode.CLAMP);
    }
    private void line(Canvas c,Path path,Shader color,float width,float opacity){
        if(opacity<1)return;
        brush.setShader(color);brush.setStyle(Paint.Style.STROKE);
        brush.setStrokeWidth(width);brush.setAlpha(Math.min(255,Math.round(opacity)));
        c.drawPath(path,brush);
    }
    // Quadratic midpoint interpolation keeps the curve inside its sample bounds.
    private static void curve(Path path,float[] y,float width,int step,boolean reverse){
        int end=y.length-1;
        float dx=width/end;
        if(!reverse){path.rewind();path.moveTo(0,0);}
        for(int n=step;n<end;n+=step){
            int i=reverse?end-n:n,j=reverse?i-step:i+step;
            path.quadTo(i*dx,y[i],(i+j)*dx*.5f,(y[i]+y[j])*.5f);
        }
        path.lineTo(reverse?0:width,0);
    }
    void draw(Canvas c,float x,float y,float width,float halfHeight,SoundScene scene){
        if(width<4)return;
        palette(scene.first(),scene.second());
        boolean tiny=width<50,slim=style==2;
        float weight=tiny?.82f:width<150?1.1f:1.48f;
        matrix.setScale(width,1);
        ink.setLocalMatrix(matrix);haze.setLocalMatrix(matrix);
        c.save();c.translate(x,y);
        if(motion.level==0){
            brush.setShader(haze);brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeWidth(weight);brush.setAlpha(tiny?0:85);
            c.drawLine(0,0,width,0,brush);
            c.restore();return;
        }
        float energy=scene.light;
        float amp=halfHeight*Math.min(1,motion.level*.92f+.08f*energy);
        int end=top.length-1;
        int step=tiny?4:width<150?2:1;
        for(int i=0;i<=end;i+=step){
            float wave=motion.front[i],trail=motion.echo[i],counter=motion.front[end-i];
            if(style==1){
                top[i]=-amp*(Math.abs(wave)*.82f+Math.abs(trail)*.18f);
                bottom[i]=-top[i];middle[i]=amp*trail*.56f;
            }else{
                top[i]=-amp*wave;
                bottom[i]=amp*(.43f*wave+.41f*trail-.14f*counter);
                middle[i]=-amp*(.48f*counter+.21f*trail);
            }
        }
        curve(main,top,width,step,false);
        if(!slim){
            curve(back,bottom,width,step,false);
            fill.set(main);curve(fill,bottom,width,step,true);fill.close();
            brush.setShader(haze);brush.setStyle(Paint.Style.FILL);
            brush.setAlpha((int)(32+35*motion.level+24*energy));
            c.drawPath(fill,brush);
            if(!tiny){
                curve(silk,middle,width,step,false);
                line(c,silk,ink,weight*.57f,112);
            }
            line(c,back,haze,weight*(style==1?1:.72f),style==1?208:163);
        }
        if(energy>0){
            if(!tiny)line(c,main,haze,weight*(6+energy*4),energy*22);
            line(c,main,haze,weight*(2.1f+energy*2.2f),energy*57);
            if(!slim&&!tiny)line(c,back,haze,weight*3,energy*31);
        }
        line(c,main,ink,slim?weight*.8f:weight,248);
        c.restore();
    }
}
