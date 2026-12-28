package com.cinnamley.pawisland;

import android.app.KeyguardManager;
import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import android.text.*;
import android.view.*;

/** A single touch-through window inset from both edge strips. */
final class CenterLyric extends View {
    private final WindowManager windows;
    private final SharedPreferences prefs;
    private final TextPaint ink=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix=new Matrix();
    private final ColorMatrixColorFilter invert=new ColorMatrixColorFilter(new float[]{
        -1,0,0,0,255, 0,-1,0,0,255, 0,0,-1,0,255, 0,0,0,1,0});
    private Lrc.Line line;
    private SlashCapture source;
    private StaticLayout layout;
    private Bitmap snapshot;
    private long started;
    private boolean attached;
    private final Runnable cancel=()->{if(source!=null)source.caption(null);};
    CenterLyric(Context context){
        super(context);
        windows=context.getSystemService(WindowManager.class);
        prefs=context.getSharedPreferences("island",0);
        ink.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void sync(Lrc.Line next){
        if(next!=null&&(!prefs.getBoolean("centerInvert",true)||
            !android.animation.ValueAnimator.areAnimatorsEnabled()||
            getContext().getSystemService(KeyguardManager.class).isKeyguardLocked()))next=null;
        if(next==line&&(next==null||source==StereoService.slash))return;
        timer.removeCallbacks(cancel);cancel.run();
        if(attached){try{windows.removeViewImmediate(this);}catch(IllegalArgumentException ignored){}attached=false;}
        line=next;source=null;snapshot=null;layout=null;ink.setShader(null);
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
            started=SystemClock.elapsedRealtime();
            try{windows.addView(this,lp);attached=true;invalidate();}catch(RuntimeException ignored){snapshot=null;}
        });
        postTimeout();
    }
    private final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
    private void postTimeout(){timer.postDelayed(cancel,200);}
    @Override protected void onDraw(Canvas c){
        if(snapshot==null||line==null)return;
        int w=getWidth(),h=getHeight();
        if(layout==null){
            float size=Math.min(w*.127f,h*.36f);
            do{
                ink.setTextSize(size);
                layout=StaticLayout.Builder.obtain(line.text,0,line.text.length(),ink,w)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).build();
                size*=.87f;
            }while(layout.getHeight()>h*.9f&&size>5);
            BitmapShader shader=new BitmapShader(snapshot,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
            float scale=getResources().getDisplayMetrics().widthPixels/(float)snapshot.getWidth();
            matrix.setScale(scale,scale);
            matrix.postTranslate((w-snapshot.getWidth()*scale)/2,(layout.getHeight()-snapshot.getHeight()*scale)/2);
            shader.setLocalMatrix(matrix);ink.setShader(shader);
        }
        float t=(SystemClock.elapsedRealtime()-started)/1000f;
        float alpha=Math.min(1,Math.min(t/.12f,(2.28f-t)/.32f));
        if(alpha<=0&&t>1)return;
        c.translate(0,(h-layout.getHeight())*.5f);
        BitmapShader shader=(BitmapShader)ink.getShader();
        ink.setShader(null);ink.setColorFilter(null);ink.setColor(Color.BLACK);
        ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(ink.getTextSize()*.065f);
        ink.setAlpha((int)(175*alpha));layout.draw(c);
        ink.setStyle(Paint.Style.FILL);ink.setShader(shader);ink.setColorFilter(invert);
        ink.setAlpha((int)(255*alpha));layout.draw(c);
        postInvalidateOnAnimation();
    }
}
