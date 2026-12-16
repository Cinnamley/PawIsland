package com.cinnamley.pawisland;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;

/** Two thin, non-interactive strips. No window covers the middle of the display. */
final class EdgeLights {
    private final Context context;
    private final WindowManager wm;
    private final SharedPreferences settings,placement;
    private final Strip[] strips=new Strip[2];
    private long retry;
    EdgeLights(Context context){
        this.context=context;
        wm=context.getSystemService(WindowManager.class);
        settings=context.getSharedPreferences("island",0);
        placement=context.getSharedPreferences("placement",0);
    }
    void sync(boolean visible){
        Rhythm.Frame frame=OutputSpectrum.latest;
        int glow=settings.getInt("glow",100);
        if(!visible||!placement.getBoolean("edgeLight",false)||glow==0||
            settings.getBoolean("reduced",false)||!settings.getBoolean("dance",true)||
            !android.animation.ValueAnimator.areAnimatorsEnabled()||
            !placement.getBoolean("spectrum",false)||frame==null||!frame.fresh(SystemClock.elapsedRealtime())){
            close();return;
        }
        if(SystemClock.uptimeMillis()<retry)return;
        int filter=settings.getInt("filter",1);
        int color=NightSky.COLORS[settings.getInt("theme",3)][0];
        try{
            for(int i=0;i<2;i++){
                if(strips[i]==null){
                    Strip strip=new Strip(context,i==1);
                    WindowManager.LayoutParams lp=new WindowManager.LayoutParams(Ui.dp(context,18),-1,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,PixelFormat.TRANSLUCENT);
                    lp.gravity=Gravity.TOP|(i==0?Gravity.LEFT:Gravity.RIGHT);
                    lp.alpha=.58f;
                    wm.addView(strip,lp);
                    strips[i]=strip;
                }
                strips[i].colors(SoundScene.primary(filter,color),SoundScene.secondary(filter,color));
                strips[i].gain=glow*.01f*settings.getInt("strength",100)*.01f;
                // Restart the draw loop when fresh FFT data follows a short gap.
                strips[i].postInvalidateOnAnimation();
            }
        }catch(RuntimeException error){
            close();retry=SystemClock.uptimeMillis()+15000;
        }
    }
    void close(){
        for(int i=0;i<2;i++)if(strips[i]!=null){
            try{wm.removeView(strips[i]);}catch(IllegalArgumentException ignored){}
            strips[i]=null;
        }
    }
    static final class Strip extends View {
        final boolean right;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private Shader low,high;
        private int first,second;
        float gain=1,smoothed;
        Strip(Context context,boolean right){
            super(context);this.right=right;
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
            Rhythm.Frame f=OutputSpectrum.latest;
            if(f==null||!f.fresh(now)||low==null)return;
            int w=getWidth(),h=getHeight();
            float beat=f.impulse(now);
            float target=Math.min(1,gain*(.5f*f.bass+.3f*f.middle+.55f*beat));
            smoothed+=(target-smoothed)*(target>smoothed?.64f:.19f);
            if(right){c.translate(w,0);c.scale(-1,1);}
            float travel=(float)Math.sin((now%6000)*Math.PI/3000);
            float center=h*(.47f+.19f*travel);
            bloom(c,center,w*(.58f+.42f*beat),h*.56f,low,smoothed);
            bloom(c,h-center,w*.78f,h*.34f,high,smoothed*.52f+Math.min(.45f,f.high*.47f*gain));
            bloom(c,center,w*.22f,h*.42f,high,smoothed);
            postInvalidateDelayed(32);
        }
    }
}
