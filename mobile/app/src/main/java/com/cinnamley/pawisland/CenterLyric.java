package com.cinnamley.pawisland;

import android.app.KeyguardManager;
import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;

/** A single touch-through window inset from both edge strips. */
final class CenterLyric extends View {
    private final WindowManager windows;
    private final SharedPreferences prefs;
    private final IslandView player;
    private WallScene scene;
    private Lrc.Line line;
    private SlashCapture source;
    private Bitmap snapshot;
    private boolean attached;
    private final Runnable cancel=()->{if(source!=null)source.caption(null);};
    CenterLyric(Context context,IslandView player){
        super(context);
        windows=context.getSystemService(WindowManager.class);
        prefs=context.getSharedPreferences("island",0);
        this.player=player;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void sync(Lrc.Line next){
        if(next!=null&&(!prefs.getBoolean("centerInvert",true)||
            !android.animation.ValueAnimator.areAnimatorsEnabled()||
            getContext().getSystemService(KeyguardManager.class).isKeyguardLocked()))next=null;
        if(next==line&&(next==null||source==StereoService.slash))return;
        timer.removeCallbacks(cancel);cancel.run();
        if(attached){try{windows.removeViewImmediate(this);}catch(IllegalArgumentException ignored){}attached=false;}
        line=next;source=null;snapshot=null;scene=null;
        if(next==null)return;
        source=StereoService.slash;
        if(source==null)return;
        source.caption(bitmap->{
            timer.removeCallbacks(cancel);
            snapshot=bitmap;
            android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
            int width=dm.widthPixels-2*Ui.dp(getContext(),Vfx.MAX_EDGE_DP+6);
            if(width<64)return;
            int height=dm.heightPixels/4;
            WindowManager.LayoutParams lp=new WindowManager.LayoutParams(width,height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,PixelFormat.TRANSLUCENT);
            OverlayWindow.fit(lp,true);lp.gravity=Gravity.CENTER;lp.alpha=.78f;

            try{windows.addView(this,lp);attached=true;invalidate();}catch(RuntimeException ignored){snapshot=null;}
        });
        postTimeout();
    }
    private final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
    private void postTimeout(){timer.postDelayed(cancel,200);}
    @Override protected void onDraw(Canvas c){
        if(snapshot==null||line==null)return;
        if(scene==null)scene=new WallScene(line,snapshot,getResources().getDisplayMetrics().widthPixels,getWidth(),getHeight());
        MusicInput music=MusicInput.read(SystemClock.elapsedRealtime());
        scene.draw(c,player.lyricClock()-line.time,music.peak());
        postInvalidateOnAnimation();
    }
}
