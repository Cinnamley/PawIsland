package com.cinnamley.pawisland;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;

/** Both modes use only two narrow, touch-through edge windows. */
final class EdgeLights {
    private final Context context;
    private final WindowManager wm;
    private final SharedPreferences settings,placement;
    private final Strip[] strips=new Strip[2];
    private final GlitchMotion motion=new GlitchMotion();
    private long retry;
    private final Vfx config=new Vfx();
    private int primary,secondary;
    void palette(int a,int b){primary=a;secondary=b;}
    private long chargeStart=-2000;
    private boolean audio=true;
    void charge(){
        chargeStart=SystemClock.elapsedRealtime();sync(true);
    }
    EdgeLights(Context context){
        palette(SoundScene.primary(1,0),SoundScene.secondary(1,0));
        motion.configure(config);
        this.context=context;
        wm=context.getSystemService(WindowManager.class);
        settings=context.getSharedPreferences("island",0);
        placement=context.getSharedPreferences("placement",0);
    }
    void sync(boolean visible){
        Rhythm.Frame frame=OutputSpectrum.latest;
        boolean stereo=Build.VERSION.SDK_INT>=29&&StereoService.selected;
        boolean available=stereo?StereoService.contentVisible&&StereoService.latest!=null:
            placement.getBoolean("spectrum",false)&&frame!=null&&frame.fresh(SystemClock.elapsedRealtime());
        int glow=settings.getInt("glow",100);
        audio=available&&placement.getBoolean("edgeLight",false);
        boolean charging=SystemClock.elapsedRealtime()-chargeStart<960&&Vfx.enabled(settings,Vfx.CHARGE);
        if(!visible||glow==0||
            settings.getBoolean("reduced",false)||
            !android.animation.ValueAnimator.areAnimatorsEnabled()||
            (!audio&&!charging)){
            close();return;
        }
        if(SystemClock.uptimeMillis()<retry)return;
        config.read(settings);
        float gain=settings.getInt("strength",100)*.01f;

        int width=Ui.dp(context,GlitchMotion.edgeWidth(stereo,
            settings.getInt("edgeWidth",GlitchMotion.DEFAULT_EDGE_DP)));

        try{
            for(int i=0;i<2;i++){
                if(strips[i]==null){
                    Strip strip=new Strip(context,i==1,this);
                    WindowManager.LayoutParams lp=new WindowManager.LayoutParams(width,-1,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,PixelFormat.TRANSLUCENT);
                    OverlayWindow.fit(lp,true);
                    lp.gravity=Gravity.TOP|(i==0?Gravity.LEFT:Gravity.RIGHT);
                    lp.alpha=.58f;
                    wm.addView(strip,lp);
                    strips[i]=strip;
                }else{
                    WindowManager.LayoutParams lp=(WindowManager.LayoutParams)strips[i].getLayoutParams();
                    if(lp.width!=width){
                        lp.width=width;
                        wm.updateViewLayout(strips[i],lp);
                    }
                }
                strips[i].colors(primary,secondary);
                strips[i].trails=settings.getBoolean("trails",true);
                strips[i].gain=gain;
                strips[i].brightness=glow*.01f;
                // Restart the draw loop when fresh FFT data follows a short gap.
                strips[i].postInvalidateOnAnimation();
            }
        }catch(RuntimeException error){
            close();retry=SystemClock.uptimeMillis()+15000;
        }
    }
    GlitchMotion sample(long now){
        if(!audio||strips[0]==null||Build.VERSION.SDK_INT<29||!StereoService.active||
            !StereoService.selected||!StereoService.contentVisible)return null;
        StereoBass.Levels pair=StereoService.latest;
        if(pair==null)return null;
        float gain=settings.getInt("strength",100)*settings.getInt("glow",100)/10000f;
        motion.pan=pair.pan()*pair.fade(now);
        motion.update(now,pair.value(now,false),pair.value(now,true),gain,
            settings.getInt("glitchThreshold",GlitchMotion.DEFAULT_THRESHOLD));
        return motion;
    }
    void close(){
        chargeStart=-2000;motion.reset();audio=false;
        for(int i=0;i<2;i++)if(strips[i]!=null){
            try{wm.removeView(strips[i]);}catch(IllegalArgumentException ignored){}
            strips[i]=null;
        }
    }
    static final class Strip extends View {
        final boolean right;
        private final EdgeLights owner;
        private boolean trails;
        private final ScreenGlitch glitch=new ScreenGlitch();
        private final EdgeRenderer renderer=new EdgeRenderer();
        float gain=1,brightness=1;
        Strip(Context context,boolean right,EdgeLights owner){
            super(context);this.right=right;this.owner=owner;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void colors(int a,int b){renderer.colors(a,b);}
        @Override protected void onDraw(Canvas c){
            long now=SystemClock.elapsedRealtime();
            if(!renderer.ready())return;
            GlitchMotion fx=owner.sample(now);
            int w=getWidth(),h=getHeight(),side=right?1:0;
            float light=0,mid=0,air=0,sub=0,direction=0;
            if(fx!=null){
                light=fx.glow(side);
                StereoBass.Levels levels=StereoService.latest;
                if(levels!=null){
                    sub=levels.water(now,right)*gain;direction=levels.waterPan();
                    mid=levels.band(now,right,1)*gain*brightness;
                    air=levels.band(now,right,2)*gain*brightness;
                }
            }else if(owner.audio&&(Build.VERSION.SDK_INT<29||!StereoService.selected)){
                Rhythm.Frame f=OutputSpectrum.latest;
                if(f!=null&&f.fresh(now)){
                    light=Math.min(1,f.light(now,gain)*brightness);
                    sub=f.bass*gain;
                    mid=f.middle*gain*brightness;air=f.high*gain*brightness;
                }
            }
            float charge=(now-owner.chargeStart)/960f;
            renderer.draw(c,w,h,owner.config,now,right,light,mid,air,fx==null?0:fx.pan,
                fx!=null,charge,trails,sub,direction);
            if(fx!=null&&fx.strength(side)>0&&StereoService.feed!=null)
                glitch.draw(c,this,fx,side,StereoService.feed.current());
            // Follow the analyser, with no repeating sweep or beat lockout.
            if(owner.audio||charge<1)postInvalidateOnAnimation();
        }
    }
}
