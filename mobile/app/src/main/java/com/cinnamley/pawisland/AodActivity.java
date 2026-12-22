package com.cinnamley.pawisland;

import android.app.Activity;
import android.os.*;
import android.view.*;
import android.widget.Toast;

/** Manually opened clock. Respect the user's keyguard and power button. */
public final class AodActivity extends Activity {
    private final Handler main=new Handler(Looper.getMainLooper());
    private long deadline;
    private final Runnable expire=this::finish;
    private boolean entered;
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        var settings=getSharedPreferences("island",0);
        int minutes=new int[]{5,30,0}[settings.getInt("aodTimer",1)];
        deadline=saved!=null?saved.getLong("until"):minutes==0?0:SystemClock.elapsedRealtime()+60000L*minutes;
        Window w=getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams params=w.getAttributes();
        params.screenBrightness=new float[]{.025f,.07f,.16f}[settings.getInt("aodLight",1)];
        w.setAttributes(params);
        AodView face=new AodView(this);
        face.setOnClickListener(v->finish());
        setContentView(face);
        if(saved==null)Toast.makeText(this,"Chạm để thoát AOD",Toast.LENGTH_SHORT).show();
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(!focus)return;
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController bars=getWindow().getInsetsController();
            if(bars!=null){
                bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                bars.hide(WindowInsets.Type.systemBars());
            }
        }else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }
    @Override protected void onStart(){
        super.onStart();
        IslandService.ambientVisible(this,true);entered=true;
        if(deadline!=0)main.postDelayed(expire,Math.max(0,deadline-SystemClock.elapsedRealtime()));
    }
    @Override protected void onSaveInstanceState(Bundle out){
        out.putLong("until",deadline);super.onSaveInstanceState(out);
    }
    @Override protected void onStop(){
        main.removeCallbacks(expire);
        if(entered){IslandService.ambientVisible(this,false);entered=false;}
        if(!isFinishing()&&!isChangingConfigurations())finish();
        super.onStop();
    }
}
