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
    EdgeLights(Context context){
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
        if(!visible||!placement.getBoolean("edgeLight",false)||glow==0||
            settings.getBoolean("reduced",false)||
            !android.animation.ValueAnimator.areAnimatorsEnabled()||
            !available){
            close();return;
        }
        if(SystemClock.uptimeMillis()<retry)return;
        float gain=settings.getInt("strength",100)*.01f;
        int filter=settings.getInt("filter",1);
        int width=Ui.dp(context,GlitchMotion.edgeWidth(stereo,
            settings.getInt("edgeWidth",GlitchMotion.DEFAULT_EDGE_DP)));
        int color=NightSky.COLORS[settings.getInt("theme",3)][0];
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
                strips[i].colors(SoundScene.primary(filter,color),SoundScene.secondary(filter,color));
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
        if(strips[0]==null||Build.VERSION.SDK_INT<29||!StereoService.active||
            !StereoService.selected||!StereoService.contentVisible)return null;
        StereoBass.Levels pair=StereoService.latest;
        if(pair==null)return null;
        float gain=settings.getInt("strength",100)*settings.getInt("glow",100)/10000f;
        motion.update(now,pair.value(now,false),pair.value(now,true),gain,
            settings.getInt("glitchThreshold",GlitchMotion.DEFAULT_THRESHOLD));
        return motion;
    }
    void close(){
        for(int i=0;i<2;i++)if(strips[i]!=null){
            try{wm.removeView(strips[i]);}catch(IllegalArgumentException ignored){}
            strips[i]=null;
        }
    }
    static final class Strip extends View {
        final boolean right;
        private final EdgeLights owner;
        private boolean trails;
        private final PulseTrail trail=new PulseTrail();
        private final ScreenGlitch glitch=new ScreenGlitch();
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private Shader low,high;
        private int first,second;
        float gain=1,brightness=1;
        Strip(Context context,boolean right,EdgeLights owner){
            super(context);this.right=right;this.owner=owner;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void colors(int a,int b){
            if(first==a&&second==b)return;
            first=a;second=b;
            low=new RadialGradient(0,0,1,a,a&0xffffff,Shader.TileMode.CLAMP);
            high=new RadialGradient(0,0,1,b,b&0xffffff,Shader.TileMode.CLAMP);
        }
        private void bloom(Canvas c,float y,float width,float length,Shader color,float alpha){
            c.save();c.translate(0,y);c.scale(width,length);
            paint.setShader(color);paint.setAlpha(Math.min(255,Math.round(alpha*255)));
            c.drawCircle(0,0,1,paint);
            c.restore();
        }
        @Override protected void onDraw(Canvas c){
            long now=SystemClock.elapsedRealtime();
            if(low==null)return;
            GlitchMotion fx=owner.sample(now);
            int w=getWidth(),h=getHeight(),side=right?1:0;
            float light;
            if(fx!=null)light=fx.glow(side);
            else{
                if(Build.VERSION.SDK_INT>=29&&StereoService.selected)return;
                Rhythm.Frame f=OutputSpectrum.latest;
                if(f==null||!f.fresh(now))return;
                light=Math.min(1,f.light(now,gain)*brightness);
            }
            if(light>0){
                c.save();
                if(right){c.translate(w,0);c.scale(-1,1);}
                float center=h*(.57f-.12f*light);
                bloom(c,center,w*(.39f+.61f*light),h*(.36f+.33f*light),low,light);
                bloom(c,h-center,w*.79f,h*.41f,high,light*.68f);
                bloom(c,center,w*.23f,h*.52f,high,light);
                c.restore();
            }
            if(trails){
                c.save();
                if(right){c.translate(w,0);c.scale(-1,1);}
                trail.draw(c,w,h,light,now,second);c.restore();
            }
            if(fx!=null&&fx.strength(side)>0&&StereoService.feed!=null)
                glitch.draw(c,this,fx,side,StereoService.feed.current());
            // Follow the analyser, with no repeating sweep or beat lockout.
            postInvalidateDelayed(16);
        }
    }
}
