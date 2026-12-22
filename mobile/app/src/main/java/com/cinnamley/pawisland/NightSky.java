package com.cinnamley.pawisland;

import android.graphics.*;

// Theme swatches and landscape coordinates from prefs.ts and Hub.tsx.
final class NightSky {
    static final int[][] COLORS={
        {0xffffb7c6,0xff241925,0xff524964,0xffe9cad4,0xff7c6d87,0xff574b66,0xff372e45},
        {0xff99dfc5,0xff122326,0xff446270,0xffcde2dc,0xff5d7e87,0xff3e5c66,0xff243b45},
        {0xffffb58d,0xff271b1c,0xff625368,0xfff0d2c2,0xff8c727c,0xff624d5a,0xff3d2f3a},
        {0xffb7c8ff,0xff141724,0xff47577c,0xffcbd4e4,0xff6c7c9e,0xff4b5978,0xff2d3752}
    };
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path moon=new Path(),cut=new Path(),hills=new Path(),mid=new Path(),trees=new Path();
    private final Shader glow=new RadialGradient(39,78,64,0x66fff5de,0x00fff5de,Shader.TileMode.CLAMP);
    private Shader dusk,fade;
    private int[] last;
    NightSky(){
        moon.addCircle(39,78,16,Path.Direction.CW);cut.addCircle(50,72,15,Path.Direction.CW);
        moon.op(cut,Path.Op.DIFFERENCE);
        int[] points={0,137,27,151,55,134,80,142,98,132,133,147,161,125,173,128,202,107,202,266,0,266};
        hills.moveTo(0,137);
        for(int i=2;i<points.length;i+=2)hills.lineTo(points[i],points[i+1]);
        hills.close();
        mid.moveTo(0,155);mid.quadTo(14,150,38,165);mid.quadTo(62,180,96,165);
        mid.lineTo(141,149);mid.lineTo(153,151);mid.lineTo(202,129);mid.lineTo(202,266);mid.lineTo(0,266);mid.close();
        for(int i=0;i<21;i++){
            float x=i*10,y=140+39*(float)Math.sin(i/6.)+(i*13)%19,s=.6f+(i%5)*.22f;
            for(int k=0;k<3;k++){
                float w=(5+3*k)*s,top=y+10*k*s;
                trees.moveTo(x,top);trees.lineTo(x+w,top+14*s);trees.lineTo(x-w,top+14*s);trees.close();
            }
            trees.addRect(x-s,y+31*s,x+s,266,Path.Direction.CW);
        }
        trees.moveTo(0,179);trees.quadTo(100,229,202,166);trees.lineTo(202,266);trees.lineTo(0,266);trees.close();
    }
    // A feathered static landscape is cached so the pet can animate independently.
    private Bitmap ridge;
    private int[] ridgeTheme;
    private boolean ridgeStars;
    private final Paint layer=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF target=new RectF();
    void landscape(Canvas c,int[] colors,boolean stars,float height,int transparency){
        if(ridge==null||ridgeTheme!=colors||ridgeStars!=stars){
            ridgeTheme=colors;ridgeStars=stars;
            if(ridge==null)ridge=Bitmap.createBitmap(404,532,Bitmap.Config.ARGB_8888);
            ridge.eraseColor(Color.TRANSPARENT);
            Canvas off=new Canvas(ridge);off.scale(2,2);
            draw(off,colors,stars,266);
            Paint mask=new Paint();
            mask.setShader(new LinearGradient(68,0,202,0,Color.WHITE,Color.TRANSPARENT,Shader.TileMode.CLAMP));
            mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            off.drawRect(0,0,202,266,mask);
        }
        target.set(0,0,202,height);
        layer.setAlpha(Math.round(255*(1-transparency/100f)));
        c.drawBitmap(ridge,null,target,layer);
    }
    void draw(Canvas c,int[] colors,boolean stars,float height){
        if(last!=colors){
            last=colors;
            dusk=new LinearGradient(0,0,50,266,new int[]{colors[1],colors[2],colors[3],colors[5]},
                new float[]{0,.34f,.69f,1},Shader.TileMode.CLAMP);
            fade=new LinearGradient(108,0,202,0,colors[1]&0xffffff,colors[1],Shader.TileMode.CLAMP);
        }
        c.save();c.scale(1,height/266);
        p.setShader(dusk);c.drawRect(0,0,202,266,p);
        p.setShader(glow);c.drawCircle(39,78,64,p);p.setShader(null);
        p.setColor(0xfffff2cd);c.drawPath(moon,p);
        if(stars)for(int i=0;i<58;i++)c.drawCircle((i+3)*83%191,6+(i*i+4)*29%142,.34f+(i%4)*.24f,p);
        p.setColor(0x38ffebf1);c.drawOval(-33,116,55,122,p);c.drawOval(110,89,194,95,p);
        p.setColor(colors[4]);c.drawPath(hills,p);p.setColor(colors[5]);c.drawPath(mid,p);
        p.setColor(colors[6]);c.drawPath(trees,p);p.setShader(fade);c.drawRect(108,0,203,266,p);
        p.setShader(null);c.restore();
    }
}
