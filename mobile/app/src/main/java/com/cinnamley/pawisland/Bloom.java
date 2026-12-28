package com.cinnamley.pawisland;

import android.graphics.*;
import android.os.Build;

/**
 * Post-process only PawIsland's emitting layer. Both paths extract bright pixels,
 * diffuse them, and screen the result over the unmodified source.
 */
final class Bloom {
    private Gpu gpu;
    private Software software;
    private float x,y,lastRadius,lastSense,lastGain;
    private ColorMatrixColorFilter bright,gain;
    private boolean hardware;

    Canvas begin(Canvas target,Vfx.Effect fx,float left,float top,float width,float height,float radius){
        if(fx==null||!fx.on||fx.gain<=0||width<=0||height<=0)return target;
        x=left;y=top;
        int w=(int)Math.ceil(width),h=(int)Math.ceil(height);
        float spread=Math.max(1,Math.min(32,radius*fx.width));
        if(bright==null||lastSense!=fx.sense||lastGain!=fx.gain){
            lastSense=fx.sense;lastGain=fx.gain;
            // Alpha = saturate(2.4 * (Rec.709 luminance + coverage - 1 - threshold)).
            // Neither transparent pixels nor opaque black can seed the blur.
            float threshold=Math.max(.04f,.52f-.30f*lastSense);
            bright=new ColorMatrixColorFilter(new float[]{
                1,0,0,0,0, 0,1,0,0,0, 0,0,1,0,0,
                .51024f,1.71648f,.17328f,2.4f,-255*2.4f*(1+threshold)});
            gain=new ColorMatrixColorFilter(new float[]{
                1,0,0,0,0, 0,1,0,0,0, 0,0,1,0,0, 0,0,0,2.25f*lastGain,0});
            lastRadius=0;
        }
        hardware=Build.VERSION.SDK_INT>=31&&target.isHardwareAccelerated();
        Canvas layer;
        if(hardware){
            if(gpu==null)gpu=new Gpu();
            if(lastRadius!=spread){
                gpu.configure(bright,gain,spread);
                lastRadius=spread;
            }
            layer=gpu.begin(w,h);
        }else{
            if(software==null)software=new Software();
            softwareRadius=spread;
            layer=software.begin(w,h);
            layer.save();
        }
        layer.translate(-x,-y);
        return layer;
    }
    void end(Canvas target,Canvas layer){
        if(layer==target)return;
        target.save();
        target.translate(x,y);
        if(hardware)gpu.end(target);
        else{
            layer.restore();
            software.end(target,bright,gain,softwareRadius);
        }
        target.restore();
    }
    private float softwareRadius;

    @android.annotation.TargetApi(31)
    private static final class Gpu {
        private final RenderNode node=new RenderNode("PawIsland light");
        void configure(ColorFilter bright,ColorFilter gain,float radius){
            RenderEffect highlights=RenderEffect.createColorFilterEffect(bright);
            RenderEffect blur=RenderEffect.createBlurEffect(radius,radius,highlights,Shader.TileMode.DECAL);
            RenderEffect wide=RenderEffect.createBlurEffect(radius*1.95f,radius*1.95f,highlights,Shader.TileMode.DECAL);
            RenderEffect combined=RenderEffect.createBlendModeEffect(wide,blur,BlendMode.SCREEN);
            RenderEffect halo=RenderEffect.createColorFilterEffect(gain,combined);
            RenderEffect source=RenderEffect.createOffsetEffect(0,0);
            node.setRenderEffect(RenderEffect.createBlendModeEffect(source,halo,BlendMode.SCREEN));
        }
        Canvas begin(int w,int h){
            node.setPosition(0,0,w,h);
            return node.beginRecording(w,h);
        }
        void end(Canvas target){
            node.endRecording();
            target.drawRenderNode(node);
        }
    }

    /** Android 8–11 and software canvases. Reuse a small bilinear image pyramid. */
    private static final class Software {
        private final Bitmap[] images=new Bitmap[7];
        private final Canvas[] levels=new Canvas[7];
        private final Paint filter=new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint screen=new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Rect bounds=new Rect();
        Software(){
            filter.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
            screen.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
        }
        private Canvas level(int index,int w,int h){
            Bitmap b=images[index];
            if(b==null||b.getWidth()!=w||b.getHeight()!=h){
                images[index]=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                levels[index]=new Canvas(images[index]);
            }
            return levels[index];
        }
        Canvas begin(int w,int h){
            Canvas c=level(0,w,h);
            images[0].eraseColor(Color.TRANSPARENT);
            return c;
        }
        void end(Canvas target,ColorFilter bright,ColorFilter gain,float radius){
            target.drawBitmap(images[0],0,0,null);
            int w=images[0].getWidth(),h=images[0].getHeight();
            int i=0;
            for(int factor=1;factor<radius*1.6f&&i<images.length-1;factor*=2){
                w=(w+1)/2;h=(h+1)/2;
                bounds.set(0,0,w,h);
                filter.setColorFilter(i==0?bright:null);
                level(i+1,w,h).drawBitmap(images[i],null,bounds,filter);
                i++;
            }
            screen.setColorFilter(gain);
            bounds.set(0,0,images[0].getWidth(),images[0].getHeight());
            target.drawBitmap(images[i],null,bounds,screen);
        }
    }
}
