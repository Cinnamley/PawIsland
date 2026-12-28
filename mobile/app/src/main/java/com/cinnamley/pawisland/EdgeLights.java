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
    private long retry;
    private final Vfx config=new Vfx();
    private int primary,secondary;
    void palette(int a,int b){primary=a;secondary=b;}
    private long chargeStart=-2000;
    private boolean audio=true;
    private float slashSense;
    void charge(){
        chargeStart=SystemClock.elapsedRealtime();sync(true);
    }
    EdgeLights(Context context){
        palette(SoundScene.primary(1,0),SoundScene.secondary(1,0));
        this.context=context;
        wm=context.getSystemService(WindowManager.class);
        settings=context.getSharedPreferences("island",0);
        placement=context.getSharedPreferences("placement",0);
    }
    void sync(boolean visible){
        Rhythm.Frame frame=OutputSpectrum.latest;
        boolean stereo=Build.VERSION.SDK_INT>=29&&StereoService.active;
        boolean available=stereo?StereoService.latest!=null:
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
        slashSense=settings.getInt("slashSense",100)*.01f;
        float opacity=stereo&&StereoService.slash!=null?.78f:.58f;
        float gain=settings.getInt("strength",100)*.01f;

        int width=Ui.dp(context,Vfx.edgeWidth(stereo,
            settings.getInt("edgeWidth",Vfx.DEFAULT_EDGE_DP)));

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
                    lp.alpha=opacity;
                    wm.addView(strip,lp);
                    strips[i]=strip;
                }else{
                    WindowManager.LayoutParams lp=(WindowManager.LayoutParams)strips[i].getLayoutParams();
                    if(lp.width!=width||lp.alpha!=opacity){
                        lp.alpha=opacity;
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
    void close(){
        if(Build.VERSION.SDK_INT>=29&&StereoService.slash!=null&&strips[0]!=null)StereoService.slash.hide();
        chargeStart=-2000;audio=false;
        for(int i=0;i<2;i++)if(strips[i]!=null){
            try{wm.removeView(strips[i]);}catch(IllegalArgumentException ignored){}
            strips[i]=null;
        }
    }
    static final class Strip extends View {
        final boolean right;
        private final EdgeLights owner;
        private boolean trails;
        private final SlashPainter slash=new SlashPainter();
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
            int w=getWidth(),h=getHeight();
            MusicInput input=MusicInput.read(now);
            float sub=owner.audio?(right?input.right:input.left)*gain:0;
            float light=owner.audio?Math.min(1,(right?input.lightR:input.lightL)*gain*brightness):0;
            float charge=(now-owner.chargeStart)/960f;
            renderer.draw(c,w,h,owner.config,now,right,light,input.pan,input.stereo,charge,trails,sub);
            if(owner.audio&&input.stereo&&StereoService.slash!=null){
                slash.draw(this,c,StereoService.slash.tick(now,w,owner.slashSense),now);
            }
            // Follow the analyser, with no repeating sweep or beat lockout.
            if(owner.audio||charge<1)postInvalidateOnAnimation();
        }
    }
}
