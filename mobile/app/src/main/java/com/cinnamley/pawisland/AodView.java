package com.cinnamley.pawisland;

import android.content.*;
import android.graphics.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.*;
import android.text.*;
import android.view.*;
import java.util.*;

/** A black, event-driven face shared by the foreground clock and Android's screen saver. */
final class AodView extends View {
    private final SharedPreferences settings;
    private final PetView pet=new PetView();
    private final SoundScene scene=new SoundScene();
    private final DeviceState battery=new DeviceState();
    private final BatteryBadge badge=new BatteryBadge();
    private final TextPaint ink=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface thin=Typeface.create("sans-serif-light",Typeface.NORMAL);
    private final Typeface medium=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private final Media media;
    private final MediaSessionManager manager;
    private MediaController controller;
    private final boolean showPet,showSong;
    private boolean listening,attached;
    private String hour="",minute="",day="",song="";
    private long minuteNumber;
    private final int tint;
    private final MediaController.Callback events=new MediaController.Callback(){
        @Override public void onMetadataChanged(MediaMetadata value){syncSong();}
        @Override public void onPlaybackStateChanged(PlaybackState state){syncSong();}
        @Override public void onSessionDestroyed(){syncSong();}
    };
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions=list->syncSong();
    private final BroadcastReceiver updates=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())){
                int status=i.getIntExtra(BatteryManager.EXTRA_STATUS,-1);
                battery.update(i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),
                    i.getIntExtra(BatteryManager.EXTRA_SCALE,100),i.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0,
                    status==BatteryManager.BATTERY_STATUS_CHARGING,status==BatteryManager.BATTERY_STATUS_FULL);
            }
            tick(System.currentTimeMillis());
        }
    };
    AodView(Context c){
        super(c);
        setBackgroundColor(Color.BLACK);
        settings=c.getSharedPreferences("island",0);
        tint=NightSky.COLORS[settings.getInt("theme",3)][0];
        showPet=settings.getBoolean("aodPet",true);
        showSong=settings.getBoolean("aodSong",false);
        pet.useLayered=settings.getInt("skin",0)==1;
        media=new Media(c);
        manager=c.getSystemService(MediaSessionManager.class);
        tick(System.currentTimeMillis());
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();attached=true;
        IntentFilter filter=new IntentFilter(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(Intent.ACTION_DATE_CHANGED);filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        if(Build.VERSION.SDK_INT>=33)getContext().registerReceiver(updates,filter,Context.RECEIVER_NOT_EXPORTED);
        else getContext().registerReceiver(updates,filter);
        if(showSong&&manager!=null){
            try{
                manager.addOnActiveSessionsChangedListener(sessions,new ComponentName(getContext(),MediaAccess.class));
                listening=true;syncSong();
            }catch(SecurityException ignored){}
        }
        if(showPet)new Thread(()->{
            try{PetView.load(getContext().getAssets());postInvalidate();}
            catch(Exception ignored){}
        },"paw-clock-art").start();
    }
    @Override protected void onDetachedFromWindow(){
        attached=false;
        getContext().unregisterReceiver(updates);
        if(listening){manager.removeOnActiveSessionsChangedListener(sessions);listening=false;}
        watch(null);
        super.onDetachedFromWindow();
    }
    private void watch(MediaController next){
        if(controller==next||controller!=null&&next!=null&&controller.getSessionToken().equals(next.getSessionToken()))return;
        if(controller!=null)controller.unregisterCallback(events);
        controller=next;
        if(next!=null)next.registerCallback(events);
    }
    private void syncSong(){
        if(!attached||!showSong)return;
        String title="";
        try{
            Media.Snapshot snapshot=media.read();
            watch(snapshot.player);
            if(snapshot.state!=null&&snapshot.state.getState()==PlaybackState.STATE_PLAYING){
                title=Media.value(snapshot.info,MediaMetadata.METADATA_KEY_TITLE);
                String artist=Media.value(snapshot.info,MediaMetadata.METADATA_KEY_ARTIST);
                if(!artist.isEmpty()&&!title.isEmpty())title+="  ·  "+artist;
            }
        }catch(RuntimeException ignored){watch(null);}
        song=title.replace('\n',' ').replace('\r',' ');
        tick(System.currentTimeMillis());
    }
    void tick(long now){
        Calendar cal=Calendar.getInstance();cal.setTimeInMillis(now);
        minuteNumber=now/60000;
        hour=String.format(Locale.ROOT,"%02d",cal.get(Calendar.HOUR_OF_DAY));
        minute=String.format(Locale.ROOT,"%02d",cal.get(Calendar.MINUTE));
        day=new java.text.SimpleDateFormat("EEEE, d 'tháng' M",Locale.forLanguageTag("vi-VN")).format(cal.getTime());
        day=Character.toUpperCase(day.charAt(0))+day.substring(1);
        setContentDescription(hour+":"+minute+", "+day+(battery.percent<0?"":", "+battery.percent+"%")+
            (song.isEmpty()?"":", "+song));
        invalidate();
    }
    private void star(Canvas c,float x,float y,float size){
        ink.setStrokeWidth(1.6f);ink.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(x-size,y,x+size,y,ink);c.drawLine(x,y-size,x,y+size,ink);
    }
    @Override protected void onDraw(Canvas c){
        int w=getWidth(),h=getHeight();
        if(w<=0||h<=0)return;
        float scale=Math.min(getResources().getDisplayMetrics().density*1.28f,
            Math.min(w/350f,h/380f));
        // Move a few dp once per minute. No continuous redraw loop.
        float dx=((minuteNumber*7)%17)-8,dy=((minuteNumber*11)%23)-11;
        c.save();c.translate(w*.5f,h*.5f);c.scale(scale,scale);
        c.translate(dx,dy+(showPet?12:-26)-(song.isEmpty()?0:12));
        if(showPet){
            ink.setColor(tint);ink.setAlpha(145);
            star(c,-64,-91,3.4f);star(c,58,-114,4.3f);star(c,72,-99,1.8f);
            pet.draw(c,-49,-46,98,0,0,scene,0);
        }
        ink.setTextAlign(Paint.Align.CENTER);ink.setTypeface(thin);
        ink.setFontFeatureSettings("tnum");ink.setTextSize(103);
        ink.setColor(0xffebf0fa);
        c.drawText(hour,-72,39,ink);
        ink.setColor(tint);c.drawText(minute,72,39,ink);
        c.drawCircle(0,-8,3.7f,ink);c.drawCircle(0,19,3.7f,ink);
        ink.setTypeface(medium);ink.setTextSize(17);ink.setColor(0xffabb5cb);
        c.drawText(day,0,78,ink);
        if(battery.percent>=0){
            float width=(battery.charging?39:31)+String.valueOf(battery.percent).length()*8.6f+13;
            badge.draw(c,battery,-width*.5f,109,1,tint,0,false);
        }
        if(!song.isEmpty()){
            ink.setTypeface(Typeface.DEFAULT);ink.setTextSize(15);ink.setColor(tint);
            String line=TextUtils.ellipsize(song,ink,275,TextUtils.TruncateAt.END).toString();
            c.drawText(line,0,149,ink);
        }
        c.restore();
    }
}
