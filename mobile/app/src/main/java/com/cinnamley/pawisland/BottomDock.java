package com.cinnamley.pawisland;

import android.app.KeyguardManager;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;

/** Non-interactive overlay above system navigation. Consumes existing media and projection data. */
final class BottomDock extends FrameLayout {
    private final IslandView island;
    private final WindowManager wm;
    private final KeyguardManager lock;
    private final SharedPreferences prefs,placement;
    private final KaraokeText label;
    private final WaterSurface water=new WaterSurface();
    private final GlitchMotion tear=new GlitchMotion();
    private final Vfx style=new Vfx();
    private final Paint glass=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect src=new Rect(),visibleFrame=new Rect();
    private final RectF dst=new RectF();
    private final int[] xy=new int[2];
    private final Point screen=new Point();
    private boolean attached,lyrics,waves,optics,auto,hidden,stereo;
    private float gain,brightness;
    private int threshold;
    private long retry;
    private final float d;
    BottomDock(Context context,IslandView island){
        super(context);
        this.island=island;tear.configure(style);
        d=getResources().getDisplayMetrics().density;
        wm=context.getSystemService(WindowManager.class);
        lock=context.getSystemService(KeyguardManager.class);
        prefs=context.getSharedPreferences("island",0);
        placement=context.getSharedPreferences("placement",0);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        label=new KaraokeText(context,0xffe5fff8,4*d,true);
        label.setTextColor(Color.WHITE);label.setTextSize(16);
        label.setSingleLine(true);label.setHorizontallyScrolling(true);
        label.setIncludeFontPadding(false);label.setShadowLayer(3*d,0,d,Color.BLACK);
        label.setPadding(dp(14),0,dp(14),0);
        GradientDrawable bg=new GradientDrawable();
        bg.setCornerRadius(dp(20));bg.setColor(0xbb070c15);
        label.setBackground(bg);
        LayoutParams p=new LayoutParams(-2,dp(38),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        p.leftMargin=p.rightMargin=dp(16);p.bottomMargin=dp(29);
        addView(label,p);
        setOnApplyWindowInsetsListener((v,insets)->{updateHidden(insets);return insets;});
    }
    private int dp(float v){return Math.round(v*d);}
    void sync(boolean visible){
        style.read(prefs);
        lyrics=prefs.getBoolean("bottomLyrics",true);
        auto=prefs.getBoolean("bottomAuto",true);
        stereo=Build.VERSION.SDK_INT>=29&&StereoService.active&&StereoService.selected;
        waves=prefs.getBoolean("bottomWater",true)&&!prefs.getBoolean("reduced",false)
            &&android.animation.ValueAnimator.areAnimatorsEnabled()
            &&(placement.getBoolean("spectrum",false)||stereo);
        optics=prefs.getBoolean("refraction",true);
        gain=prefs.getInt("strength",100)*.01f;
        brightness=prefs.getInt("glow",100)*.01f;
        threshold=prefs.getInt("glitchThreshold",65);
        water.field.sensitivity=prefs.getInt("waterGain",160)*.01f;
        if(!visible||!island.dockPlaying()||lock.isKeyguardLocked()||(!lyrics&&!waves)){
            close();return;
        }
        if(!attached){
            if(SystemClock.elapsedRealtime()<retry)return;
            WindowManager.LayoutParams p=new WindowManager.LayoutParams(-1,dp(74),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,PixelFormat.TRANSLUCENT);
            OverlayWindow.fit(p,false);p.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;
            // Combined with either .58-alpha edge, obscuring opacity remains below .80.
            p.alpha=.50f;
            p.softInputMode=WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
            try{wm.addView(this,p);attached=true;}
            catch(RuntimeException error){retry=SystemClock.elapsedRealtime()+5000;return;}
        }
        updateHidden(getRootWindowInsets());
        updateCaption();
        invalidate();
    }
    private void updateHidden(WindowInsets insets){
        boolean keyboard=false,immersive=false;
        if(insets!=null&&Build.VERSION.SDK_INT>=30){
            keyboard=insets.isVisible(WindowInsets.Type.ime());
            immersive=!insets.isVisible(WindowInsets.Type.statusBars())&&
                !insets.isVisible(WindowInsets.Type.navigationBars());
        }else if(isAttachedToWindow()){
            getWindowVisibleDisplayFrame(visibleFrame);
            keyboard=getResources().getDisplayMetrics().heightPixels-visibleFrame.bottom>dp(120);
            immersive=(getWindowSystemUiVisibility()&SYSTEM_UI_FLAG_HIDE_NAVIGATION)!=0;
        }
        hidden=WaterOptics.hidden(island.dockPlaying(),lock.isKeyguardLocked(),keyboard,immersive,auto);
        island.dockCaption(attached&&lyrics&&!hidden);
        if(hidden){water.field.clear();tear.reset();}
        invalidate();
    }
    void close(){
        if(!attached)return;
        attached=false;island.dockCaption(false);
        try{wm.removeViewImmediate(this);}catch(IllegalArgumentException ignored){}
        label.setText("");water.field.clear();tear.reset();
    }
    private void updateCaption(){
        if(hidden||!lyrics){label.setVisibility(GONE);return;}
        label.setVisibility(VISIBLE);
        island.bindDock(label);
    }
    @Override protected void dispatchDraw(Canvas c){
        if(!attached||hidden||!island.dockPlaying())return;
        updateCaption();
        if(waves)drawWater(c,SystemClock.elapsedRealtime());
        super.dispatchDraw(c);
        if(waves&&water.field.energy>0)postInvalidateOnAnimation();
        else if(waves)postInvalidateDelayed(32);
        else postInvalidateDelayed(65);
    }
    private void drawWater(Canvas c,long now){
        float bass=0,left=0,right=0;
        Bitmap frame=null;
        if(stereo&&Build.VERSION.SDK_INT>=29){
            if(!StereoService.active||!StereoService.contentVisible||!StereoService.selected)return;
            StereoBass.Levels pair=StereoService.latest;
            if(pair!=null){
                bass=Math.max(pair.waterL,pair.waterR)*pair.fade(now)*gain;
                left=pair.value(now,false);right=pair.value(now,true);
                if(StereoService.feed!=null&&pair.fade(now)>0)frame=StereoService.feed.current();
            }
        }else{
            Rhythm.Frame f=OutputSpectrum.latest;
            if(f!=null&&f.fresh(now))bass=f.bass*gain;
        }
        water.field.advance(now,bass,0,1,0,1);
        tear.update(now,left,right,gain*brightness,threshold);
        float e=water.field.energy;
        if(e<=0||brightness<=0)return;
        float depth=dp(13);
        c.save();c.translate(0,getHeight()-depth);
        if(frame!=null&&!frame.isRecycled()&&getDisplay()!=null){
            getDisplay().getRealSize(screen);getLocationOnScreen(xy);
            if(screen.x>0&&screen.y>0&&Math.abs(frame.getWidth()*(float)screen.y/(frame.getHeight()*screen.x)-1)<.025f)
                refract(c,frame,depth);
        }
        water.refraction=optics;
        water.draw(c,getWidth(),depth,island.primary(),island.secondary(),Math.min(1,brightness*(float)Math.sqrt(e)));
        c.restore();
    }
    private void refract(Canvas c,Bitmap frame,float depth){
        float scaleX=frame.getWidth()/(float)screen.x,scaleY=frame.getHeight()/(float)screen.y;
        int w=getWidth(),base=xy[1]+getHeight()-Math.round(depth);
        float[] h=water.field.height;
        glass.setAlpha(165);
        for(int i=0;i<WaterField.END;i+=2){
            int side=i<WaterField.END/2?0:1;
            float x0=w*i/(float)WaterField.END,x1=w*(i+2)/(float)WaterField.END;
            float top=-depth*.98f*WaterSurface.heightAt(h[i+1]);
            float slope=depth*(WaterSurface.heightAt(h[i+2])-WaterSurface.heightAt(h[i]))/(x1-x0);
            float shift=optics?WaterOptics.offset(slope,depth-top):0;
            int glitch=tear.offsetPx(side,i/2,dp(24));
            if(Math.abs(shift)<.35f&&glitch==0)continue;
            int sw=Math.max(1,Math.round((x1-x0)*scaleX)),sh=Math.max(1,Math.round((depth-top)*scaleY));
            int sx=WaterOptics.source(Math.round((xy[0]+x0+shift-glitch)*scaleX),sw,frame.getWidth());
            int sy=WaterOptics.source(Math.round((base+top)*scaleY),sh,frame.getHeight());
            src.set(sx,sy,sx+sw,sy+sh);dst.set(x0,top,x1,depth);
            c.drawBitmap(frame,src,dst,glass);
        }
    }
}
