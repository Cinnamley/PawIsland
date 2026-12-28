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
    private EdgeLights edges;
    private BottomDock bottom;
    private CenterLyric center;
    private final Runnable lyricTick=new Runnable(){
        public void run(){
            if(center==null)return;
            boolean live=interactive&&!hidden()&&Build.VERSION.SDK_INT>=29&&StereoService.slash!=null;
            center.sync(live?StereoService.slash:null);
            handler.postDelayed(this,live?250:400);
        }
    };
    static boolean running;
    private static boolean inSettings;
    private static IslandService current;
    private static int ambientWindows;
    static boolean ambientActive(){return ambientWindows>0;}
    private static boolean hidden(){return inSettings||ambientActive();}
    static void ambientVisible(Context context,boolean visible){
        ambientWindows=Math.max(0,ambientWindows+(visible?1:-1));
        if(visible&&Build.VERSION.SDK_INT>=29&&StereoService.active)
            context.stopService(new Intent(context,StereoService.class));
        if(current==null)return;
        current.visibility();
        current.handler.removeCallbacks(current.tick);
        current.handler.post(current.tick);
    }
    static boolean acceptingNotices(){
        return current!=null&&current.interactive&&!hidden()&&current.island!=null;
    }
    static void reportNotice(String pkg,int count){
        if(acceptingNotices())current.island.appNotice(pkg,count);
    }
    static void hideNotice(){
        if(current!=null&&current.island!=null)current.island.dismissCard();
    }
    static void chargePulse(){
        if(acceptingNotices()&&current.edges!=null)current.edges.charge();
    }
    static void syncEffects(){
        if(current!=null&&current.edges!=null){
            current.edges.palette(current.island.primary(),current.island.secondary());
            current.edges.sync(current.interactive&&!hidden());
        }
    }
    static void alignCamera(){
        if(current!=null&&current.island!=null)current.island.alignCamera();
    }
    static void settingsVisible(boolean visible){
        inSettings=visible;
        if(current!=null)current.visibility();
    }
    private boolean interactive,registered;
    private void visibility(){
        if(island==null)return;
        if(!interactive||hidden()){
            if(center!=null)center.sync(null);
            island.onPause();island.setVisibility(View.GONE);
            if(bottom!=null)bottom.close();
            if(edges!=null)edges.close();
        }else{
            island.setVisibility(View.VISIBLE);island.onResume();
            island.refresh();island.post(island::resize);
        }
    }
    private final BroadcastReceiver display=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            interactive=getSystemService(PowerManager.class).isInteractive();
            visibility();handler.removeCallbacks(tick);handler.post(tick);
        }
    };
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!Settings.canDrawOverlays(IslandService.this)) { stopSelf(); return; }
            if(interactive&&!ambientActive()&&Updates.enabled(IslandService.this))Updates.check(IslandService.this,false);
            if(island!=null&&((interactive&&!ambientActive())||SleepTimer.armed()))island.refresh();
            if(spectrum!=null)spectrum.sync();
            if(bottom!=null)bottom.sync(interactive&&!hidden());
            if(edges!=null){edges.palette(island.primary(),island.secondary());edges.sync(interactive&&!hidden());}
            if(interactive&&!hidden()&&island!=null&&Build.VERSION.SDK_INT>=29&&StereoService.active)
                island.postInvalidateOnAnimation();
            long delay=interactive&&!ambientActive()?500:10000;
            if(SleepTimer.armed())delay=Math.min(delay,Math.max(100,SleepTimer.left()));
            handler.postDelayed(this,delay);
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
                .setSmallIcon(com.cinnamley.pawisland.R.drawable.ic_paw).setContentTitle(getApplicationInfo().loadLabel(getPackageManager())+" đang nổi")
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
            OverlayWindow.fit(lp,island.atCamera());
            island.setAlpha(0f);
            try { wm.addView(island,lp); }
            catch (RuntimeException failure) { island.destroy();island = null; stopSelf(); return START_NOT_STICKY; }
            IntentFilter screenEvents=new IntentFilter(Intent.ACTION_SCREEN_ON);
            screenEvents.addAction(Intent.ACTION_SCREEN_OFF);
            if(Build.VERSION.SDK_INT>=33)registerReceiver(display,screenEvents,Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(display,screenEvents);
            registered=true;interactive=getSystemService(PowerManager.class).isInteractive();
            current=this;visibility();
            bottom=new BottomDock(this,island);
            center=new CenterLyric(this,island,bottom);handler.post(lyricTick);
            edges=new EdgeLights(this);edges.palette(island.primary(),island.secondary());
            spectrum=new OutputSpectrum(this,()->{
                if(current!=this||!interactive||hidden())return;
                edges.sync(true);
                island.postInvalidateOnAnimation();
            });
            running = true; handler.post(tick);
            getSharedPreferences("placement",MODE_PRIVATE).registerOnSharedPreferenceChangeListener(changes);
        }
        return START_NOT_STICKY;
    }
    private final SharedPreferences.OnSharedPreferenceChangeListener changes=(prefs,key)->{
        if(island==null)return;
        if("spectrum".equals(key)||"edgeLight".equals(key)){
            if("spectrum".equals(key))island.styleChanged();
            handler.removeCallbacks(tick);handler.post(tick);
        }else if(!"lastwave".equals(key)&&!"lrclib".equals(key))island.placementChanged();
    };
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);
        if(center!=null)center.sync(null);
        if(island!=null)island.post(island::placementChanged);
    }
    @Override public void onDestroy() {
        getSharedPreferences("placement",MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(changes);
        handler.removeCallbacksAndMessages(null);
        if(registered)unregisterReceiver(display);
        if(current==this){current=null;Ambient.endSession();SleepTimer.cancel();}
        if(Build.VERSION.SDK_INT>=29)stopService(new Intent(this,StereoService.class));
        if(center!=null){center.sync(null);center=null;}
        if(edges!=null)edges.close();
        if(bottom!=null)bottom.close();
        if(spectrum!=null)spectrum.close();
        if (island != null && wm != null) { try { wm.removeView(island); } catch (IllegalArgumentException ignored) {} }
        if (island != null) island.destroy(); island = null; running = false;
        stopForeground(STOP_FOREGROUND_REMOVE); super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
