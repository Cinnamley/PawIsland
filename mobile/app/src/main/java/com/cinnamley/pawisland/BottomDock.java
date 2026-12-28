package com.cinnamley.pawisland;

import android.app.KeyguardManager;
import android.content.*;
import android.graphics.*;

import android.os.*;
import android.view.*;


/** Touch-through dock behind the navigation bar or above it by preference. Uses playback metadata and audio levels. */
final class BottomDock extends View {
    private final IslandView island;
    private final WindowManager wm;
    private final KeyguardManager lock;
    private final SharedPreferences prefs,placement;
    private final DockScore score=new DockScore();
    private final WaterSurface water=new WaterSurface();
    private final Vfx style=new Vfx();
    private final Rect visibleFrame=new Rect();
    private boolean embedded;
    private boolean attached,lyrics,waves,optics,auto,hidden,stereo;
    private float gain,brightness;
    private int scoreOffset;
    private long retry;
    private final float d;
    BottomDock(Context context,IslandView island){
        super(context);
        this.island=island;
        d=getResources().getDisplayMetrics().density;
        wm=context.getSystemService(WindowManager.class);
        lock=context.getSystemService(KeyguardManager.class);
        prefs=context.getSharedPreferences("island",0);
        placement=context.getSharedPreferences("placement",0);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setOnApplyWindowInsetsListener((v,insets)->{updateHidden(insets);return insets;});
    }
    private int dp(float v){return Math.round(v*d);}
    void embed(boolean value){
        if(embedded==value)return;
        close();
        embedded=value;
    }
    void sync(boolean visible){
        style.read(prefs);
        lyrics=prefs.getBoolean("bottomLyrics",true);
        auto=prefs.getBoolean("bottomAuto",true);
        stereo=Build.VERSION.SDK_INT>=29&&StereoService.active;
        waves=prefs.getBoolean("bottomWater",true)&&!prefs.getBoolean("reduced",false)
            &&android.animation.ValueAnimator.areAnimatorsEnabled()
            &&(placement.getBoolean("spectrum",false)||stereo);
        water.bloom=style.bloom;
        water.chevrons=style.chevrons;
        optics=style.refraction;
        gain=prefs.getInt("strength",100)*.01f;
        brightness=prefs.getInt("glow",100)*.01f;
        water.field.sensitivity=prefs.getInt("waterGain",160)*.01f;
        if(!visible||!island.dockPlaying()||lock.isKeyguardLocked()||(!lyrics&&!waves)){
            close();return;
        }
        // Reserve room for the optional text lift without moving the wave or changing
        // the overlay size on every navigation bar visibility animation.
        int reserve=lyrics&&style.dockMode==DockPlacement.READABLE?dp(88):0;
        int height=dp(lyrics?104+style.lift:28)+reserve;
        if(embedded){
            attached=true;
            return;
        }
        float alpha=placement.getBoolean("edgeLight",false)?.51f:.78f;
        if(!attached){
            if(SystemClock.elapsedRealtime()<retry)return;
            WindowManager.LayoutParams p=new WindowManager.LayoutParams(-1,height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,PixelFormat.TRANSLUCENT);
            DockPlacement.fit(p,style.dockMode);p.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;
            // Combined with either .58-alpha edge, obscuring opacity remains below .80.
            p.alpha=alpha;
            p.softInputMode=WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
            try{wm.addView(this,p);attached=true;}
            catch(RuntimeException error){retry=SystemClock.elapsedRealtime()+5000;return;}
        }
        WindowManager.LayoutParams lp=(WindowManager.LayoutParams)getLayoutParams();
        boolean moved=lp!=null&&DockPlacement.fit(lp,style.dockMode);
        if(lp!=null&&(moved||lp.height!=height||lp.alpha!=alpha)){
            lp.height=height;lp.alpha=alpha;
            try{wm.updateViewLayout(this,lp);if(moved)requestApplyInsets();}catch(RuntimeException lost){close();return;}
        }
        updateHidden(getRootWindowInsets());
        invalidate();
    }
    private void updateHidden(WindowInsets insets){
        scoreOffset=Math.min(dp(88),DockPlacement.textOffset(style.dockMode,
            DockPlacement.navigation(insets,false),style.lift,d));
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
        if(hidden){water.field.clear();}
        invalidate();
    }
    void close(){
        if(!attached)return;
        attached=false;island.dockCaption(false);
        if(!embedded)try{wm.removeViewImmediate(this);}catch(IllegalArgumentException ignored){}
        water.field.clear();
    }
    void drawEmbedded(Canvas c,int width,int height,WindowInsets insets){
        if(!embedded||!attached)return;
        int bottom=DockPlacement.previewBottom(style.dockMode,height,DockPlacement.navigation(insets,false));
        int reserve=lyrics&&style.dockMode==DockPlacement.READABLE?dp(88):0;
        int h=dp(lyrics?104+style.lift:28)+reserve;
        if(getWidth()!=width||getHeight()!=h)layout(0,0,width,h);
        updateHidden(insets);
        int save=c.save();
        c.translate(0,bottom-h);
        c.clipRect(0,0,width,h);
        onDraw(c);
        c.restoreToCount(save);
    }
    @Override protected void onDraw(Canvas c){
        if(!attached||hidden||!island.dockPlaying()||getWidth()==0)return;
        long now=SystemClock.elapsedRealtime();
        if(lyrics){
            c.save();c.scale(d,d);
            island.drawScore(c,score,getWidth()/d,(getHeight()-scoreOffset)/d,now,style);
            c.restore();
        }
        if(waves)drawWater(c,now);
        if(embedded)return;
        if(waves&&water.field.energy>0)postInvalidateOnAnimation();
        else if(waves)postInvalidateDelayed(32);
        else postInvalidateDelayed(48);
    }
    private void drawWater(Canvas c,long now){
        MusicInput input=MusicInput.read(now);
        water.field.advance(now,input.peak()*gain,0,1,0,1);
        float e=water.field.energy;
        if(e<=0||brightness<=0)return;
        float depth=dp(style.chevrons?12:11);
        c.save();c.translate(0,getHeight()-depth);
        water.refraction=optics;
        water.draw(c,getWidth(),depth,island.primary(),island.secondary(),Math.min(1,brightness*(float)Math.sqrt(e)));
        c.restore();
    }

}
