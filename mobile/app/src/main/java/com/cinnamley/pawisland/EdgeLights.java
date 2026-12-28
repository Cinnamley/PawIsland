package com.cinnamley.pawisland;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;

/** One touch-through overlay for the full perimeter. Slash owns its own surface. */
final class EdgeLights {
    private final Context context;
    private final WindowManager wm;
    private final SharedPreferences settings,placement;
    private final Strip[] strips=new Strip[2];
    private Border border;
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
        if((stereo&&StereoService.slash!=null)||!visible||glow==0||
            settings.getBoolean("reduced",false)||
            !android.animation.ValueAnimator.areAnimatorsEnabled()||
            (!audio&&!charging)){
            close();return;
        }
        if(SystemClock.uptimeMillis()<retry)return;
        config.read(settings);

        float opacity=.58f;
        float gain=settings.getInt("strength",100)*.01f;

        int width=Ui.dp(context,Vfx.edgeWidth(stereo,
            settings.getInt("edgeWidth",Vfx.DEFAULT_EDGE_DP)));

        try{
            if(border==null){
                border=new Border(context);
                WindowManager.LayoutParams lp=new WindowManager.LayoutParams(-1,-1,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,PixelFormat.TRANSLUCENT);
                OverlayWindow.fit(lp,true);
                lp.gravity=Gravity.TOP|Gravity.LEFT;
                lp.alpha=opacity;
                for(int i=0;i<2;i++){
                    strips[i]=new Strip(context,i==1,this);
                    border.addView(strips[i],new FrameLayout.LayoutParams(width,-1,i==0?Gravity.LEFT:Gravity.RIGHT));
                }
                wm.addView(border,lp);
            }
            for(int i=0;i<2;i++){
                if(strips[i].getLayoutParams().width!=width){
                    strips[i].getLayoutParams().width=width;
                    strips[i].requestLayout();
                }
                strips[i].colors(primary,secondary);
                strips[i].trails=settings.getBoolean("trails",true);
                strips[i].gain=gain;
                strips[i].brightness=glow*.01f;
                // Restart the draw loop when fresh FFT data follows a short gap.
                strips[i].postInvalidateOnAnimation();
            }
            border.postInvalidateOnAnimation();
        }catch(RuntimeException error){
            close();retry=SystemClock.uptimeMillis()+15000;
        }
    }
    void close(){

        chargeStart=-2000;audio=false;
        if(border!=null){
            try{wm.removeView(border);}catch(IllegalArgumentException ignored){}
            border=null;
            strips[0]=strips[1]=null;
        }
    }
    private final class Border extends FrameLayout {
        private final PerimeterGlow perimeter=new PerimeterGlow();
        Border(Context context){
            super(context);
            setWillNotDraw(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        @Override protected void onDraw(Canvas c){
            if(!audio||strips[0]==null)return;
            long now=SystemClock.elapsedRealtime();
            MusicInput input=MusicInput.read(now);
            float gain=strips[0].gain*strips[0].brightness;
            perimeter.draw(c,getWidth(),getHeight(),strips[0].getWidth(),now,primary,secondary,
                input.lightL*gain,input.lightR*gain,input.pan,input.elevation,input.spread);
            postInvalidateOnAnimation();
        }
    }
    static final class Strip extends View {
        final boolean right;
        private final EdgeLights owner;
        private boolean trails;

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
            // Follow the analyser, with no repeating sweep or beat lockout.
            if(owner.audio||charge<1)postInvalidateOnAnimation();
        }
    }
}
