package com.cinnamley.pawisland;

import android.app.*;
import android.content.*;
import android.graphics.PixelFormat;
import android.os.*;
import android.provider.Settings;
import android.view.*;

public final class IslandService extends Service {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private IslandView island;
    private OutputSpectrum spectrum;
    static boolean running;
    private static boolean inSettings;
    private static IslandService current;
    static void settingsVisible(boolean visible){
        inSettings=visible;
        if(current!=null&&current.island!=null){
            current.island.setVisibility(visible?View.GONE:View.VISIBLE);
            if(!visible){current.island.refresh();current.island.post(current.island::resize);current.island.invalidate();}
        }
    }
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!Settings.canDrawOverlays(IslandService.this)) { stopSelf(); return; }
            if (island != null) island.refresh();
            if(spectrum!=null)spectrum.sync();
            handler.postDelayed(this, 500);
        }
    };
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "stop".equals(intent.getAction())) { stopSelf(); return START_NOT_STICKY; }
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("island", "Đảo nổi PawIsland", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 1, new Intent(this,MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop = PendingIntent.getService(this, 2, new Intent(this,IslandService.class).setAction("stop"),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this,"island")
                .setSmallIcon(com.cinnamley.pawisland.R.drawable.ic_paw).setContentTitle("PawIsland đang nổi")
                .setContentText("Chạm để mở cài đặt").setContentIntent(open).setOngoing(true)
                .addAction(new Notification.Action.Builder(null,"Tắt đảo",stop).build()).build();
        startForeground(10,n);
        if (island == null) {
            wm = getSystemService(WindowManager.class);
            island = new IslandView(this,false,this::stopSelf);
            int screen = getResources().getDisplayMetrics().widthPixels;
            int width = Math.min(Ui.dp(this, 520), screen);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(width,Ui.dp(this, 56),
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.LEFT;
            if(Build.VERSION.SDK_INT>=28)
                lp.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;
            if(Build.VERSION.SDK_INT>=30){
                lp.setFitInsetsTypes(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                lp.setFitInsetsIgnoringVisibility(true);
            }
            island.setAlpha(0f);
            try { wm.addView(island,lp); }
            catch (RuntimeException failure) { island = null; stopSelf(); return START_NOT_STICKY; }
            current=this;settingsVisible(inSettings);
            spectrum=new OutputSpectrum(this);
            running = true; handler.post(tick);
            getSharedPreferences("placement",MODE_PRIVATE).registerOnSharedPreferenceChangeListener(changes);
        }
        return START_NOT_STICKY;
    }
    private final SharedPreferences.OnSharedPreferenceChangeListener changes=(prefs,key)->{
        if(island!=null)island.resize();
    };
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);
        if(island!=null)island.post(island::resize);
    }
    @Override public void onDestroy() {
        getSharedPreferences("placement",MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(changes);
        handler.removeCallbacksAndMessages(null);
        if(current==this)current=null;
        if(spectrum!=null)spectrum.close();
        if (island != null && wm != null) { try { wm.removeView(island); } catch (IllegalArgumentException ignored) {} }
        if (island != null) island.destroy(); island = null; running = false;
        stopForeground(STOP_FOREGROUND_REMOVE); super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
