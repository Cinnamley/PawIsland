package com.cinnamley.pawisland;

import android.content.*;
import android.graphics.*;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

final class IslandView extends FrameLayout {
    private final DeviceState device=new DeviceState();
    private final BatteryBadge badge=new BatteryBadge();
    private boolean showBattery,watchingBattery,chargeRing,trails;
    String batteryInfo(){
        return device.percent<0?device.label():device.percent+"%  ·  "+device.label();
    }
    private String cardTitle,cardDetail;
    private boolean appCard;
    private android.graphics.drawable.Drawable cardIcon;
    private long cardSince;
    private int cardDuration,cardColor;
    private final Runnable expireCard=this::dismissCard;
    private final BroadcastReceiver batteryEvents=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent i){
            int status=i.getIntExtra(android.os.BatteryManager.EXTRA_STATUS,-1);
            int event=device.update(i.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL,-1),
                i.getIntExtra(android.os.BatteryManager.EXTRA_SCALE,100),
                i.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED,0)!=0,
                status==android.os.BatteryManager.BATTERY_STATUS_CHARGING,
                status==android.os.BatteryManager.BATTERY_STATUS_FULL);
            invalidate();
            if(event==DeviceState.PLUG&&allowCard()&&motion()&&Vfx.enabled(settings,Vfx.CHARGE))
                IslandService.chargePulse();
            if(event==DeviceState.NONE||!settings.getBoolean("powerBanner",true)||!allowCard())return;
            String title=event==DeviceState.UNPLUG?"Đã rút sạc":device.label();
            appCard=false;
            showCard(title,"Pin thiết bị  ·  "+device.percent+"%",context.getDrawable(R.drawable.ic_paw),
                event==DeviceState.LOW?0xffff8888:0xff70ffbe,3000);
        }
    };
    private boolean allowCard(){
        return !preview&&!open&&!dead&&!paused&&isShown()&&IslandService.acceptingNotices()
            &&!getContext().getSystemService(android.app.KeyguardManager.class).isKeyguardLocked();
    }
    void appNotice(String pkg,int count){
        if(!allowCard()||!settings.getBoolean("notices",false))return;
        android.content.pm.PackageManager pm=getContext().getPackageManager();
        String name=pkg;
        android.graphics.drawable.Drawable icon=getContext().getDrawable(R.drawable.ic_paw);
        try{
            android.content.pm.ApplicationInfo app=pm.getApplicationInfo(pkg,0);
            name=pm.getApplicationLabel(app).toString();icon=pm.getApplicationIcon(app);
        }catch(android.content.pm.PackageManager.NameNotFoundException|RuntimeException ignored){}
        appCard=true;
        showCard(name,count==1?"Thông báo mới":count+" thông báo mới",icon,accent,4000);
    }
    private void showCard(String name,String detail,android.graphics.drawable.Drawable icon,int color,int duration){
        removeCallbacks(expireCard);cardSince=SystemClock.uptimeMillis();cardDuration=duration;
        cardTitle=name;cardDetail=detail;cardIcon=icon;cardColor=color;
        postDelayed(expireCard,duration);rebuild();
    }
    private void clearCard(){
        removeCallbacks(expireCard);cardTitle=null;cardDetail=null;cardIcon=null;
    }
    void dismissCard(){
        if(cardTitle==null)return;
        clearCard();if(!dead&&!paused)rebuild();
    }
    private final boolean preview;
    private final Runnable close;
    private final SharedPreferences settings;
    private final Media media;
    private final Focus focus;
    private final PetView pet=new PetView();
    private final TrackLyrics lyrics;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private boolean reading;
    private final NightSky sky=new NightSky();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path outline=new Path(),triangle=new Path();
    private final SoundScene scene=new SoundScene();
    private final AlbumColors album=new AlbumColors();
    private final Vfx vfx=new Vfx();
    private final VfxPainter rim=new VfxPainter();
    private long albumColors;
    private float leftLight,rightLight,pan;
    private boolean stereoLive;
    long emberPalette(){return albumColors;}
    int primary(){return scene.first();}
    int secondary(){return scene.second();}
    private final Halo halo=new Halo();
    private final SharedPreferences placement;
    private CameraDock dock;
    private boolean mini,hasCaption,folding,pulling,closing;
    private float unfold,origin,swipeY,swipeX;
    private long transition=-1;
    private int glow,transparency,backing;
    private final Runnable foldLater=()->mini(false);
    private final Runnable finishFold=()->{
        folding=false;mini=false;transition=-1;unfold=0;rebuild();
    };
    private final Rect crop=new Rect();
    private final RectF coverBounds=new RectF();
    private static final int WHITE=0xfff7f7ff,MUTED=0xffbfc5d9;
    private static final int MUSIC=0,LYRICS=1,FOCUS=2,SPACE=3,STYLE=4,HUB=5;
    private int page,accent,theme,browse=-1,active=-1;
    private boolean open,paused,dead,playing,dance,stars,pill;
    private float panelWidth,panelHeight,scale=1,rate,rotation;
    private long actions;
    private long lastFrame,position=-1,duration;
    private final PlaybackClock playback=new PlaybackClock();
    private String title="",artist="",key="",clock="",timer="",caption="";
    private MediaController controller;
    private Bitmap art;
    private TextView clockView,dateView,focusView,followView,trackTime,captionView;
    private final TextView[] rows=new TextView[5];
    private final Ambient ambient;
    private int[] palette;
    private int speed,washColor,filter,strength;
    private boolean reduced,waveEnabled;
    private boolean waterEnabled;
    private final WaterSurface water=new WaterSurface();
    private void drawWave(Canvas canvas,float x,float y,float width,float half){
        if(!waveEnabled||!motion())return;
        if(waterEnabled)water.island(canvas,x,y,width,half,scene.first(),scene.second());
        else scene.wave.draw(canvas,x,y,width,half,scene);
    }
    private int waveSpace(){return waveEnabled&&!reduced?46:0;}
    private int sung=-1;
    private boolean motion(){return !reduced&&android.animation.ValueAnimator.areAnimatorsEnabled();}
    private Shader wash;
    IslandView(Context c,boolean preview,Runnable close){
        super(c);
        miniClock.setColor(WHITE);miniClock.setTextAlign(Paint.Align.CENTER);miniClock.setTextSize(17);
        miniClock.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        this.preview=preview;this.close=close;open=preview;
        settings=c.getSharedPreferences("island",0);
        placement=c.getSharedPreferences("placement",0);
        ambient=Ambient.shared(c);media=new Media(c);focus=new Focus(c);lyrics=new TrackLyrics(this);
        setWillNotDraw(false);setClipChildren(true);
        worker.execute(()->{
            try{PetView.load(c.getAssets());}catch(Exception e){android.util.Log.e("PawIsland","Pet art",e);}
            postInvalidate();
        });
        clock=android.text.format.DateFormat.format("HH:mm",System.currentTimeMillis()).toString();
        timer=focus.label();
        prefs();dimensions();
    }
    private void prefs(){
        trails=settings.getBoolean("trails",true);
        chargeRing=settings.getBoolean("chargeRing",true);
        showBattery=settings.getBoolean("showBattery",true);
        theme=settings.getInt("theme",3);palette=NightSky.COLORS[theme];accent=palette[0];
        stars=settings.getBoolean("stars",true);dance=settings.getBoolean("dance",true);
        filter=settings.getInt("filter",1);
        strength=settings.getInt("strength",100);
        reduced=settings.getBoolean("reduced",false);
        glow=settings.getInt("glow",100);
        readBackground();
        vfx.read(settings);water.bloom=vfx.bloom;water.refraction=vfx.refraction;water.chevrons=vfx.chevrons;
        scene.configure(filter,accent,Vfx.enabled(settings,Vfx.ALBUM)?albumColors:0);
        pet.useLayered=settings.getInt("skin",0)==1;
        scene.dance=dance;
        waterEnabled=settings.getBoolean("water",true);
        scene.wave.style=settings.getInt("waveStyle",0);
        waveEnabled=placement.getBoolean("spectrum",false)||
            (android.os.Build.VERSION.SDK_INT>=29&&StereoService.active);
        speed=settings.getInt("speed",100);pill=settings.getBoolean("pill",true);
    }
    boolean atCamera(){return dock!=null&&!open;}
    private void dimensions(){
        dock=OverlayWindow.camera(getContext(),placement);
        hasCaption=!open&&showPill();
        int extra=cardTitle!=null&&!open?50:0;
        if(atCamera()){
            panelWidth=dock.width(mini,hasCaption||extra>0);
            if(mini&&showBattery)panelWidth=Math.max(panelWidth,Math.min(224,dock.width(true,true)));
            panelHeight=dock.height(mini,hasCaption)+extra;
            return;
        }
        panelWidth=open?(page==MUSIC||page==FOCUS?460:484):294;
        panelHeight=open?switch(page){
            case MUSIC -> title.isEmpty()?266:344+waveSpace();
            case LYRICS -> 380;
            case FOCUS -> 284;
            case SPACE -> 412;
            case STYLE -> 366;
            default -> 322;
        }:(hasCaption?88:46)+extra;
    }
    private void scheduleFold(){
        removeCallbacks(foldLater);
        if(mini&&!folding&&placement.getBoolean("autoFold",true)
            &&!getContext().getSystemService(android.view.accessibility.AccessibilityManager.class).isTouchExplorationEnabled())
            postDelayed(foldLater,1000L*Math.max(3,Math.min(20,placement.getInt("foldSeconds",6))));
    }
    private void clearMini(){
        removeCallbacks(foldLater);removeCallbacks(finishFold);
        mini=false;folding=false;pulling=false;transition=-1;unfold=0;
    }
    void alignCamera(){
        if(dead)return;
        if(dock!=null){
            closing=false;
            show(MUSIC,false);
        }
    }
    private void readBackground(){
        transparency=settings.getInt("transparency",40);
        backing=Ui.backing(transparency);
    }
    void backgroundChanged(){
        readBackground();
        if(!open&&captionView!=null)layoutPanel();
        invalidate();
    }
    void styleChanged(){prefs();rebuild();}
    void glowChanged(){glow=settings.getInt("glow",100);invalidate();}
    void placementChanged(){
        if(dead)return;
        clearMini();rebuild();
    }
    private void mini(boolean expand){
        if(!atCamera()||expand==(mini&&!folding))return;
        removeCallbacks(foldLater);removeCallbacks(finishFold);
        origin=unfold;
        transition=motion()?SystemClock.uptimeMillis():-1;
        if(expand){
            mini=true;folding=false;
            if(transition<0)unfold=1;
            rebuild();scheduleFold();
        }else if(transition>=0){
            folding=true;postDelayed(finishFold,210);
        }else finishFold.run();
        invalidate();
    }
    private float opening(long now){
        if(transition<0)return unfold;
        float t=(now-transition)/(folding?204f:360f);
        if(t>=1){transition=-1;return unfold=folding?0:1;}
        t=Math.max(0,t);
        return unfold=folding?origin*(1-t*t):origin+(1-origin)*CameraDock.reveal(t);
    }
    // Limit horizontal skips to the record and vertical folding to the header.
    // Lyrics and the seek bar retain their independent touch streams.
    private boolean headerTouch,recordTouch,swiped;
    private float touchX,touchY;
    private String touchTrack;
    private boolean panelGesture(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            swiped=false;touchX=e.getX();touchY=e.getY();touchTrack=key;
            float x=touchX-left;
            headerTouch=!preview&&touchY<px(52)&&x>=0&&x<px(panelWidth);
            recordTouch=page==MUSIC&&!title.isEmpty()&&x>=px(11)&&x<px(170)&&touchY>=px(64)&&touchY<px(209);
            return false;
        }
        if(!headerTouch&&!recordTouch)return false;
        float dx=e.getX()-touchX,dy=e.getY()-touchY;
        boolean up=headerTouch&&-dy>Math.abs(dx);
        boolean skip=recordTouch&&Math.abs(dx)>Math.abs(dy);
        if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_CANCEL){
            boolean consume=swiped;
            headerTouch=recordTouch=swiped=false;
            return consume;
        }
        if(!swiped&&(up||skip)&&Math.max(Math.abs(dx),Math.abs(dy))>ViewConfiguration.get(getContext()).getScaledTouchSlop()){
            MotionEvent cancel=MotionEvent.obtain(e);
            cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
            swiped=true;
        }
        if(action==MotionEvent.ACTION_UP){
            boolean consume=swiped;
            headerTouch=recordTouch=swiped=false;
            if(consume&&up&&-dy>=px(24))change(MUSIC,false);
            if(consume&&skip&&Math.abs(dx)>=px(36)&&touchTrack.equals(key)){
                long command=dx<0?PlaybackState.ACTION_SKIP_TO_NEXT:PlaybackState.ACTION_SKIP_TO_PREVIOUS;
                if(Media.supports(controller,command)){
                    if(dx<0)controller.getTransportControls().skipToNext();
                    else controller.getTransportControls().skipToPrevious();
                }else notice("Trình phát không hỗ trợ chuyển bài này.");
            }
            return consume;
        }
        return swiped;
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(closing)return true;
        if(open&&panelGesture(e))return true;
        if(open&&page==LYRICS&&rows[2]!=null&&browseGesture(e))return true;
        if(atCamera()){
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                getParent().requestDisallowInterceptTouchEvent(true);
                swipeX=e.getRawX();swipeY=e.getRawY();pulling=false;removeCallbacks(foldLater);
            }
            float dy=e.getRawY()-swipeY;
            if(action==MotionEvent.ACTION_MOVE&&mini&&!folding&&motion()&&
                (pulling||dy<-px(5)&&-dy>Math.abs(e.getRawX()-swipeX))){
                pulling=true;transition=-1;
                unfold=Math.max(.08f,Math.min(1,1+dy/Math.max(1,px(42))));
                invalidate();return true;
            }
            if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP){
                getParent().requestDisallowInterceptTouchEvent(false);scheduleFold();
            }
            if(pulling&&(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP)){
                pulling=false;
                MotionEvent cancel=MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
                if(action==MotionEvent.ACTION_UP&&dy<-px(14))mini(false);
                else{origin=unfold;transition=SystemClock.uptimeMillis();invalidate();}
                return true;
            }
            if(action==MotionEvent.ACTION_UP){
                if(Math.abs(dy)>px(14)&&Math.abs(dy)>Math.abs(e.getRawX()-swipeX)){
                    MotionEvent cancel=MotionEvent.obtain(e);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);cancel.recycle();
                    if(dy<0)mini(false);
                    else if(mini)change(MUSIC,true);
                    else mini(true);
                    return true;
                }
            }
        }
        return super.dispatchTouchEvent(e)||(open&&headerTouch);
    }
    private boolean dockOwnsCaption;
    boolean dockPlaying(){return !dead&&!paused&&playing&&!title.isEmpty();}
    void dockCaption(boolean owns){
        if(dockOwnsCaption==owns)return;
        dockOwnsCaption=owns;
        post(()->{if(!dead&&!paused&&!open)rebuild();});
    }
    long lyricClock(){return current()+lyrics.shift;}
    Lrc.Line spotlight(){
        if(!dockPlaying()||lyrics.plain||reduced)return null;
        long pos=current(),t=pos+lyrics.shift;
        if(pos<0||(duration>0&&pos>=duration))return null;
        int i=Lrc.indexAt(lyrics.lines,t);
        if(i<0)return null;
        Lrc.Line line=lyrics.lines.get(i);
        return Lrc.visible(line,t)&&t-line.time<WallScene.duration(line)?line:null;
    }
    private Lrc.Line dockCue(long pos){
        if(pos<0||lyrics.plain||(duration>0&&pos>=duration))return null;
        long time=pos+lyrics.shift;
        int i=Lrc.displayIndex(lyrics.lines,time);
        return i>=0&&Lrc.visible(lyrics.lines.get(i),time)?lyrics.lines.get(i):null;
    }
    void bindDock(KaraokeText label){
        long pos=current();
        Lrc.Line cue=dockCue(pos);
        String value=cue==null?title:cue.text;
        if(!android.text.TextUtils.equals(label.getText(),value))label.setText(value);
        label.highlight(cue,pos+lyrics.shift);
    }
    void drawScore(Canvas c,DockScore score,float width,float height,long now,Vfx cfg){
        long pos=current(),time=pos+lyrics.shift;
        Lrc.Line line=dockCue(pos);
        boolean words=line!=null;
        String next="";
        if(cfg.following){
            if(!words)next=artist;
            else{
                int i=Lrc.displayIndex(lyrics.lines,time)+1;
                if(i>0&&i<lyrics.lines.size()&&lyrics.lines.get(i).time-time<9000)
                    next=lyrics.lines.get(i).text;
            }
        }
        float progress=cfg.progress&&duration>0&&pos>=0?Math.min(1,pos/(float)duration):-1;
        score.draw(c,width,height,now,words?line.text:title,next,words?null:art,
            words?line.progress(time):-1,progress,primary(),cfg.font,cfg.lift,motion());
    }
    private boolean showPill(){
        if(dockOwnsCaption)return false;
        long pos=current();
        if(!pill||!playing||lyrics.plain||pos<0||duration>0&&pos>=duration)return false;
        int i=Lrc.displayIndex(lyrics.lines,pos+lyrics.shift);
        return i>=0&&Lrc.visible(lyrics.lines.get(i),pos+lyrics.shift);
    }
    private void change(int target,boolean expand){
        if(closing)return;
        if(open&&!expand&&dock!=null&&motion()){
            animate().cancel();closing=true;setPivotX(getWidth()/2f);setPivotY(0);
            animate().scaleX(.28f).scaleY(.12f).setDuration(190)
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(()->{
                    closing=false;
                    if(!dead)show(target,false);
                }).start();
        }else show(target,expand);
    }
    private void show(int target,boolean expand){
        if(expand)clearCard();
        boolean fromDock=atCamera();
        clearMini();headerTouch=recordTouch=swiped=false;open=expand;page=target;browse=-1;choosing=false;rebuild();
        animate().cancel();
        setScaleX(1);setScaleY(1);
        if(open&&motion()){
            setPivotY(0);setScaleY(fromDock?.48f:.985f);setScaleX(fromDock?.61f:.985f);
            animate().scaleY(1).scaleX(1).setDuration(fromDock?320:160)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f)).start();
        }
    }
    private void rebuild(){
        if(dead)return;
        dimensions();resize();layoutPanel();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        IntentFilter filter=new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        if(android.os.Build.VERSION.SDK_INT>=33)getContext().registerReceiver(batteryEvents,filter,Context.RECEIVER_NOT_EXPORTED);
        else getContext().registerReceiver(batteryEvents,filter);
        watchingBattery=true;
        post(this::rebuild);
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        super.onSizeChanged(w,h,ow,oh);
        setPivotX(w/2f);
        if(preview)post(this::rebuild);
        else post(this::layoutPanel);
    }
    private final MediaController.Callback sessionEvents=new MediaController.Callback(){
        @Override public void onPlaybackStateChanged(PlaybackState state){requestRead();}
        @Override public void onMetadataChanged(MediaMetadata metadata){requestRead();}
        @Override public void onSessionDestroyed(){requestRead();}
    };
    private final TrackTransition trackChange=new TrackTransition();
    private final Runnable retryMedia=this::requestRead;
    private final android.media.session.MediaSessionManager.OnActiveSessionsChangedListener sessionsChanged=list->requestRead();
    private boolean listening;
    private void listen(boolean enable){
        if(listening==enable)return;
        try{
            var manager=getContext().getSystemService(android.media.session.MediaSessionManager.class);
            if(enable)manager.addOnActiveSessionsChangedListener(sessionsChanged,new ComponentName(getContext(),MediaAccess.class));
            else manager.removeOnActiveSessionsChangedListener(sessionsChanged);
            listening=enable;
        }catch(RuntimeException unavailable){listening=false;}
    }
    private MediaController watched;
    private boolean reread;
    private void requestRead(){
        if(reading)reread=true;
        else refresh();
    }
    private void watch(MediaController next){
        if(watched==next||watched!=null&&next!=null&&watched.getSessionToken().equals(next.getSessionToken()))return;
        if(watched!=null)try{watched.unregisterCallback(sessionEvents);}catch(RuntimeException ignored){}
        watched=next;
        if(next!=null)try{next.registerCallback(sessionEvents);}catch(RuntimeException gone){watched=null;}
    }
    void onPause(){
        dismissCard();paused=true;listen(false);removeCallbacks(retryMedia);watch(null);
        removeCallbacks(textTick);textPending=false;
    }
    void onResume(){paused=false;listen(true);requestRead();prefs();post(this::rebuild);invalidate();scheduleText();}
    void destroy(){dead=true;listen(false);removeCallbacks(retryMedia);removeCallbacks(textTick);animate().cancel();clearMini();watch(null);worker.shutdownNow();lyrics.destroy();}
    void refresh(){
        if(dead)return;
        if(cardTitle!=null&&(!allowCard()||appCard&&(
            !settings.getBoolean("notices",false)||
            getContext().getSystemService(android.app.NotificationManager.class).getCurrentInterruptionFilter()
                !=android.app.NotificationManager.INTERRUPTION_FILTER_ALL)))dismissCard();
        if((!preview||!IslandService.running)&&SleepTimer.armed()&&SleepTimer.left()==0){
            android.media.session.MediaSession.Token token=SleepTimer.expire();
            if(token!=null)worker.execute(()->SleepTimer.checkPlayer(media,token));
        }
        if(open&&!paused&&getVisibility()==VISIBLE&&
            (page==HUB&&SleepTimer.armed()!=(sleepView!=null)||
             page==SPACE&&mixOn!=ambient.playing()||
             page==FOCUS&&(focusHeld!=focus.paused()||focusRunning!=(focus.remaining()>0)))){
            timer=focus.label();layoutPanel();
        }
        if(paused||getVisibility()!=VISIBLE||reading)return;
        listen(true);
        reading=true;
        worker.execute(()->{
            try{
                Media.Snapshot current=media.read();
                MediaController mc=current.player;
                MediaMetadata meta=current.info;
                String name=Media.value(meta,MediaMetadata.METADATA_KEY_TITLE);
                String by=Media.value(meta,MediaMetadata.METADATA_KEY_ARTIST),id=Media.key(mc,meta);
                PlaybackState state=current.state;
                long reportedLength=meta==null?0:Math.max(0,meta.getLong(MediaMetadata.METADATA_KEY_DURATION));
                long pos=state==null?-1:state.getPosition();
                long stamp=state==null?0:state.getLastPositionUpdateTime();
                boolean running=state!=null&&state.getState()==PlaybackState.STATE_PLAYING;
                Bitmap cover=meta==null?null:meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if(cover==null&&meta!=null)cover=meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
                if(cover==null&&meta!=null)cover=meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
                final Bitmap bitmap=cover;
                long colors=(Vfx.enabled(settings,Vfx.ALBUM)||settings.getBoolean("embers",true))?album.extract(cover):0;
                String time=android.text.format.DateFormat.format("HH:mm",System.currentTimeMillis()).toString();
                post(()->{
                    if(dead||paused||getVisibility()!=VISIBLE)return;
                    long now=SystemClock.elapsedRealtime();
                    boolean same=controller!=null&&mc!=null&&mc.getSessionToken().equals(controller.getSessionToken());
                    removeCallbacks(retryMedia);
                    if(trackChange.waitForPair(!key.isEmpty(),id.isEmpty(),state==null,
                            state==null?PlaybackState.STATE_NONE:state.getState(),now)){
                        postDelayed(retryMedia,160);return;
                    }
                    float incoming=state==null?1:state.getPlaybackSpeed();
                    boolean previouslyUnknown=position<0;
                    boolean accepted=trackChange.apply(playback,id,same,pos,stamp,incoming,running,now,reportedLength);
                    long len=trackChange.duration();
                    if(!accepted){
                        if(running!=playing)return;
                    }else{
                        position=trackChange.estimated()?0:pos;rate=incoming;
                    }
                    if(!id.equals(key)&&mc!=null)postDelayed(retryMedia,150);
                    watch(mc);
                    long controls=state==null?0:state.getActions();
                    boolean changed=!name.equals(title)||!by.equals(artist)||controls!=actions||previouslyUnknown!=(position<0)||!id.equals(key)||running!=playing||duration!=len;
                    if(!id.equals(key)){dragging=false;browse=-1;choosing=false;choicePage=0;}
                    boolean newPalette=albumColors!=colors;
                    albumColors=colors;
                    actions=controls;title=name;artist=by;controller=mc;art=bitmap;key=id;playing=running;
                    duration=len;
                    if(dateView!=null&&!clock.equals(time))text(dateView,dayLabel());
                    timer=focus.label();clock=time;
                    if(page==FOCUS||!motion())invalidate();
                    int oldTransparency=transparency,oldTheme=theme,oldSpeed=speed,oldFilter=filter,oldStrength=strength;
                    boolean oldWave=waveEnabled,oldPill=pill,oldDance=dance,oldStars=stars,oldReduced=reduced;
                    prefs();
                    if(newPalette){invalidate();if(!preview)IslandService.syncEffects();}
                    int oldShift=lyrics.shift;
                    lyrics.update(key,title,artist,duration);
                    if(shiftView!=null&&oldShift!=lyrics.shift)text(shiftView,shiftLabel());
                    if(changed&&(!open||page==MUSIC||page==LYRICS)||oldWave!=waveEnabled||oldTransparency!=transparency||oldFilter!=filter||oldReduced!=reduced||oldStrength!=strength||theme!=oldTheme||oldPill!=pill||oldSpeed!=speed||oldDance!=dance||oldStars!=stars)rebuild();
                    syncText();
                });
            }catch(RuntimeException e){android.util.Log.w("PawIsland","Media session changed",e);}
            finally{
                post(()->{
                    reading=false;
                    if(reread){reread=false;refresh();}
                });
            }
        });
    }
    void lyricsChanged(){
        browse=-1;
        if(open&&page!=MUSIC&&page!=LYRICS)return;
        if(dragging){syncText();return;}
        rebuild();
    }
    private long current(){
        return playback.read(SystemClock.elapsedRealtime(),duration);
    }
    String timingStatus(){
        if(title.isEmpty())return "Đang chờ phiên phát nhạc hoặc video";
        long now=current();
        String positionLabel=now<0?"Chưa có vị trí phát":time(now)+(duration>0?" / "+time(duration):"");
        String speedLabel=playing&&rate>0&&Float.isFinite(rate)?" · "+rate+"×":"";
        return "MediaSession · "+positionLabel+speedLabel+"\n"+lyrics.message;
    }
    private void seek(long ms){
        if(Media.supports(controller,PlaybackState.ACTION_SEEK_TO)){
            long target=Math.max(0,duration>0?Math.min(ms,duration):ms);
            controller.getTransportControls().seekTo(target);
            position=target;playback.seek(target,SystemClock.elapsedRealtime());browse=-1;syncText();
        }
    }
    static boolean isA56(){
        return OverlayWindow.model();
    }
    void resize(){
        if(getLayoutParams()==null)return;
        float density=getResources().getDisplayMetrics().density;
        if(preview){
            if(getWidth()==0)return;
            ViewGroup.LayoutParams params=getLayoutParams();
            int height=(int)Math.ceil(panelHeight*Math.min(density,getWidth()/(atCamera()?panelWidth:520f)));
            if(params.height!=height){params.height=height;setLayoutParams(params);}
            return;
        }
        if(!isAttachedToWindow())return;
        WindowManager wm=getContext().getSystemService(WindowManager.class);
        WindowManager.LayoutParams lp=(WindowManager.LayoutParams)getLayoutParams();
        boolean refit=OverlayWindow.fit(lp,atCamera());
        if(atCamera()){
            int width=(int)Math.ceil(panelWidth*density),height=(int)Math.ceil(panelHeight*density);
            int x=dock.x((int)panelWidth);
            if(refit||lp.x!=x||lp.y!=0||lp.width!=width||lp.height!=height){
                lp.x=x;lp.y=0;lp.width=width;lp.height=height;
                wm.updateViewLayout(this,lp);
            }
            setAlpha(1f);
            return;
        }
        Point space=new Point();
        SharedPreferences settings=getContext().getSharedPreferences("placement",Context.MODE_PRIVATE);
        boolean a56=settings.getBoolean("a56",isA56());
        int extra=OverlayWindow.enabled(settings)?0:Ui.dp(getContext(),settings.getInt("cameraGap",0));
        int[] cut=new int[4], bars=new int[4];
        if(android.os.Build.VERSION.SDK_INT>=30){
            WindowMetrics metrics=wm.getCurrentWindowMetrics();
            Insets safe=metrics.getWindowInsets().getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            bars=new int[]{safe.left,safe.top,safe.right,safe.bottom};
            DisplayCutout camera=metrics.getWindowInsets().getDisplayCutout();
            if(camera!=null){
                cut=new int[]{camera.getSafeInsetLeft(),camera.getSafeInsetTop(),
                    camera.getSafeInsetRight(),camera.getSafeInsetBottom()};
                Rect bounds=metrics.getBounds();
                for(Rect r:camera.getBoundingRects()){
                    int[] distances={r.centerX(),r.centerY(),bounds.width()-r.centerX(),bounds.height()-r.centerY()};
                    int edge=0;
                    for(int i=1;i<4;i++)if(distances[i]<distances[edge])edge=i;
                    int[] depths={r.right,r.bottom,bounds.width()-r.left,bounds.height()-r.top};
                    cut[edge]=Math.max(cut[edge],depths[edge]);
                }
            }
            space.set(metrics.getBounds().width()-safe.left-safe.right,
                      metrics.getBounds().height()-safe.top-safe.bottom);
        }else{
            wm.getDefaultDisplay().getSize(space);
        }
        if(space.x<1||space.y<1)return;
        CameraSpace margin=new CameraSpace(space.x,space.y,wm.getDefaultDisplay().getRotation(),
            bars,cut,extra,a56&&!OverlayWindow.enabled(settings)?Ui.dp(getContext(),40):0);
        Placement box=new Placement(space.x-margin.left-margin.right,space.y-margin.top-margin.bottom,density,panelWidth,panelHeight,
            settings.getInt("size",100),dock!=null?50:settings.getInt("x",50),dock!=null?0:settings.getInt("y",0));
        if(refit||lp.width!=box.width||lp.height!=box.height||lp.x!=box.x+margin.left||lp.y!=box.y+margin.top){
            lp.width=box.width;lp.height=box.height;lp.x=box.x+margin.left;lp.y=box.y+margin.top;
            wm.updateViewLayout(this,lp);
        }
        setAlpha(1f);
    }
    private int px(float v){return Math.round(scale*v);}
    private int left;
    private void put(View v,int x,int y,int w,int h){
        LayoutParams lp=new LayoutParams(px(w),px(h));
        lp.leftMargin=left+px(x);lp.topMargin=px(y);addView(v,lp);
    }
    private TextView label(String s,int x,int y,int w,int h,int size,int color,boolean bold){
        return label(new TextView(getContext()),s,x,y,w,h,size,color,bold);
    }
    private TextView label(TextView v,String s,int x,int y,int w,int h,int size,int color,boolean bold){
        v.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
        v.setShadowLayer(Math.max(1,scale*2),0,scale*.7f,0xb0000000);
        v.setText(s);v.setTextColor(color);v.setSingleLine();v.setIncludeFontPadding(false);
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size*scale);
        v.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        if(!(v instanceof KaraokeText))v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        put(v,x,y,w,h);return v;
    }
    private TextView button(String s,String desc,int x,int y,int w,int h,int size,int bg,Runnable task){
        TextView v=label(s,x,y,w,h,size,WHITE,true);v.setGravity(Gravity.CENTER);
        return clickable(v,desc,bg,task);
    }
    private TextView lineButton(String desc,int x,int y,int w,int h,int size,int bg,boolean center,Runnable task){
        KaraokeText v=new KaraokeText(getContext(),accent,Math.max(1,px(5)),center);
        label(v,"",x,y,w,h,size,WHITE,true);
        return clickable(v,desc,bg,task);
    }
    private TextView clickable(TextView v,String desc,int bg,Runnable task){
        v.setContentDescription(desc);v.setFocusable(true);
        android.graphics.drawable.GradientDrawable body=new android.graphics.drawable.GradientDrawable();
        body.setCornerRadius(px(10));body.setColor(bg);
        android.graphics.drawable.GradientDrawable mask=new android.graphics.drawable.GradientDrawable();
        mask.setCornerRadius(px(10));mask.setColor(WHITE);
        v.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x23ffffff),body,mask));
        v.setOnClickListener(b->task.run());return v;
    }
    private TextView action(String desc,Glyph.Mark mark,int x,int y,int width,Runnable task){
        TextView v=button("",desc,x,y,width,58,18,0,task);
        int size=px(26);
        v.setPadding((px(width)-size)/2,0,0,0);
        v.setCompoundDrawables(new Glyph(mark,WHITE,size),null,null,null);
        return v;
    }
    private TextView row(String title,Glyph.Mark mark,int x,int y,int width,int height,Runnable task){
        TextView v=button(title,title,x,y,width,height,20,0,task);
        v.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        v.setCompoundDrawablePadding(px(13));v.setPadding(px(6),0,px(4),0);
        v.setCompoundDrawables(new Glyph(mark,accent,px(24)),null,null,null);
        return v;
    }
    private TextView option(String name,int x,int y,int width,int height,boolean selected,Runnable task){
        TextView v=button(name,name,x,y,width,height,17,0,task);
        Ui.mark(v,selected?accent:0,px(18),Math.max(1,px(2)));
        v.setTextColor(selected?accent:WHITE);v.setSelected(selected);
        return v;
    }
    private void rule(int y){
        View line=new View(getContext());line.setBackgroundColor(0x14ffffff);
        put(line,24,y,(int)panelWidth-48,1);
    }
    private boolean updateShown;
    private void header(int w){
        if(page==MUSIC){
            updateShown=Updates.available;
            if(updateShown)button("Cập nhật","Mở cập nhật",8,1,116,54,18,0,
                ()->getContext().startActivity(Updates.intent(getContext())));
            if(!title.isEmpty()){
                if(!updateShown)clockView=label(clock,26,1,76,58,20,WHITE,true);
                TextView words=row("Lời",Glyph.Mark.WORDS,w-226,1,92,58,()->change(LYRICS,true));
                words.setContentDescription("Lời bài hát");
            }
        }else{
            boolean tools=page==FOCUS||page==SPACE||page==STYLE;
            action(tools?"Tiện ích":"Về đảo",Glyph.Mark.BACK,6,1,60,()->change(tools?HUB:MUSIC,true));
            String heading=switch(page){
                case LYRICS -> title;
                case FOCUS -> "Tập trung";
                case SPACE -> "Không gian";
                case STYLE -> "Giao diện";
                default -> "Tiện ích";
            };
            int end=page==STYLE?195:page==SPACE?265:w-141;
            label(heading,68,1,end-68,58,21,WHITE,true);
        }
        if(page==MUSIC||page==LYRICS)
            action("Tiện ích",Glyph.Mark.MORE,w-130,1,62,()->change(HUB,true));
        action("Thu gọn",Glyph.Mark.UP,w-68,1,62,()->change(MUSIC,false));
    }
    private void layoutPanel(){
        if(dead||getWidth()<1||getHeight()<1)return;
        scale=Math.min(getWidth()/panelWidth,getHeight()/panelHeight);
        if(atCamera())scale=Math.min(scale,dock.density);
        else if(preview)scale=Math.min(scale,getWidth()/520f);
        left=(getWidth()-px(panelWidth))/2;
        removeAllViews();dragging=false;progress=null;manualDrag=trackingRows=false;
        Arrays.fill(rows,null);sleepView=clockView=dateView=focusView=trackTime=captionView=shiftView=followView=null;
        int w=(int)panelWidth,h=(int)panelHeight;
        if(atCamera()){
            cameraPanel(w);
        }else if(!open){
            petButton(6,0,62,46);
            clockView=label(clock,72,0,76,46,16,WHITE,true);
            button("","Mở đảo",68,0,w-68,46,15,0,()->change(MUSIC,true));
            if(hasCaption){
                captionView=lineButton("Xem lời bài hát",0,52,w,36,16,backing,true,()->change(LYRICS,true));
                captionView.setPadding(px(10),0,px(10),0);
            }
        }else{
            header(w);
            int pw=petSize();
            if(pw>0)petButton(petLeft(),h-pw,pw,pw);
            switch(page){
                case MUSIC:musicPanel();break;
                case LYRICS:lyricsPanel();break;
                case FOCUS:focusPanel();break;
                case STYLE:stylePanel();break;
                case SPACE:spacePanel();break;
                case HUB:hubPanel();break;
            }
        }
        if(!open&&cardTitle!=null){
            DeviceCard card=new DeviceCard(getContext(),scale,motion());
            card.bind(cardTitle,cardDetail,cardIcon,cardColor,cardSince,cardDuration);
            card.setOnClickListener(v->dismissCard());
            put(card,0,h-46,w,46);
        }
        syncText();invalidate();
    }
    private void cameraPanel(int w){
        int cx=w/2,top=dock.upper;
        if(mini){
            button("","Thu về camera",cx-36,0,72,top,12,0,()->mini(false));
            int half=miniHalf();
            petButton(cx-half+3,top,38,38);
            if(idleMini()){
                button("","Mở đảo",cx-48,top,96,38,12,0,()->change(MUSIC,true));
            }else{
                button("","Bài trước",cx-48,top,32,38,12,0,()->{
                    if(Media.supports(controller,PlaybackState.ACTION_SKIP_TO_PREVIOUS))controller.getTransportControls().skipToPrevious();
                }).setEnabled((actions&PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0);
                button("",playing?"Tạm dừng":"Phát",cx-16,top,32,38,12,0,()->Media.toggle(controller))
                    .setEnabled((actions&playAction())!=0);
                button("","Bài sau",cx+16,top,32,38,12,0,()->{
                    if(Media.supports(controller,PlaybackState.ACTION_SKIP_TO_NEXT))controller.getTransportControls().skipToNext();
                }).setEnabled((actions&PlaybackState.ACTION_SKIP_TO_NEXT)!=0);
            }
            button("","Mở đảo",cx+48,top,half-48,38,12,0,()->change(MUSIC,true));
        }else button("","Mở mini",cx-28,0,56,top+18,12,0,()->mini(true));
        if(hasCaption){
            captionView=lineButton("Xem lời bài hát",0,dock.body(mini)+2,w,32,14,backing,true,()->change(LYRICS,true));
            captionView.setPadding(px(10),0,px(10),0);
        }
    }
    private void petButton(int x,int y,int w,int h){
        TextView area=button("","Vuốt ve thú cưng",x,y,w,h,14,0,this::pat);
        area.setOnTouchListener((v,event)->{
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_DOWN)
                pet.look(event.getX()/Math.max(1,v.getWidth()),event.getY()/Math.max(1,v.getHeight()),SystemClock.uptimeMillis());
            return false;
        });
    }
    private void pat(){
        long now=SystemClock.uptimeMillis();
        pet.pat(now);
        if(motion())halo.touch(atCamera()?panelWidth/2-miniHalf()+23:open?petLeft()+petSize()*.5f:37,
            atCamera()?dock.upper+25:open?panelHeight-petSize()*.5f:30,now);
        invalidate();
    }
    private int petSize(){
        if(page==MUSIC)return title.isEmpty()?191:73;
        return page==FOCUS||page==SPACE?135:0;
    }
    private int petLeft(){return page==MUSIC&&!title.isEmpty()?18:4;}
    private static String dayLabel(){
        return java.text.DateFormat.getDateInstance(java.text.DateFormat.FULL,
            Locale.forLanguageTag("vi-VN")).format(new Date()).replaceFirst(",? [0-9]{4}$","");
    }
    private void musicPanel(){
        if(title.isEmpty()){
            clockView=button(clock,"Thu gọn",201,49,232,69,58,0,()->change(MUSIC,false));
            clockView.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));
            clockView.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            clockView.setLetterSpacing(-.046f);
            clockView.setFontFeatureSettings("tnum");
            String date=dayLabel();
            dateView=label(date,205,120,243,29,17,MUTED,false);
            focusView=row("Tập trung",Glyph.Mark.CLOCK,200,153,240,50,()->change(FOCUS,true));
            row("Không gian",Glyph.Mark.RAIN,200,204,240,50,()->change(SPACE,true));
            return;
        }
        button("","Mở lời bài hát",11,64,159,145,16,0,()->change(LYRICS,true));
        int x=183,w=250;
        TextView name=label(title,x,62,w,56,24,WHITE,true);
        name.setLetterSpacing(-.02f);
        boolean wrap=name.getPaint().measureText(title)>px(w)*1.2f;
        name.setHorizontallyScrolling(false);
        if(wrap){
            name.setSingleLine(false);name.setMaxLines(2);
            name.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
        }else name.setGravity(Gravity.BOTTOM|Gravity.START);
        name.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1,px(18)),Math.max(2,px(25)),1,android.util.TypedValue.COMPLEX_UNIT_PX);
        label(artist,x,120,w,27,18,MUTED,false);
        captionView=lineButton("Mở lời bài hát",x,150,w,49,18,0,false,()->change(LYRICS,true));
        captionView.setTextColor(accent);
        progress=new Timeline(getContext(),scale,accent);
        progress.setEnabled(duration>0&&(actions&PlaybackState.ACTION_SEEK_TO)!=0);
        progress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int n,boolean user){
                if(!user)return;
                if(dragging)syncText();
                else seek(duration*n/1000);
            }
            public void onStartTrackingTouch(SeekBar b){
                dragging=true;b.getParent().requestDisallowInterceptTouchEvent(true);
            }
            public void onStopTrackingTouch(SeekBar b){
                dragging=false;
                if(!((Timeline)b).cancelled())seek(duration*b.getProgress()/1000);
                syncText();
            }
        });
        put(progress,29,210+waveSpace(),400,36);
        trackTime=label("",29,246+waveSpace(),94,20,15,MUTED,false);
        label(duration>0?time(duration):"–:––",335,246+waveSpace(),94,20,15,MUTED,false)
            .setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        transportButton("Bài trước",113,PlaybackState.ACTION_SKIP_TO_PREVIOUS,
            ()->controller.getTransportControls().skipToPrevious());
        transportButton(playing?"Tạm dừng":"Phát",197,playAction(),()->Media.toggle(controller));
        transportButton("Bài sau",281,PlaybackState.ACTION_SKIP_TO_NEXT,
            ()->controller.getTransportControls().skipToNext());
    }
    private void transportButton(String desc,int x,long action,Runnable callback){
        TextView b=button("",desc,x,266+waveSpace(),66,66,20,0,()->{
            if(Media.supports(controller,action))callback.run();
        });
        b.setEnabled((actions&action)!=0);
    }
    private Timeline progress;
    private boolean dragging;
    private long displayTime(){
        return dragging&&progress!=null?duration*progress.getProgress()/1000:current();
    }
    private static String time(long ms){
        if(ms<0)return "–:––";
        long s=Math.max(0,ms)/1000;return s/60+":"+(s%60<10?"0":"")+s%60;
    }
    private boolean choosing;
    private int choicePage;
    private TextView shiftView;
    private void choose(int start){
        choicePage=Math.max(0,start);choosing=true;layoutPanel();
    }
    private void lyricsPanel(){
        boolean list=!lyrics.choices.isEmpty()&&(choosing||lyrics.lines.isEmpty());
        String status=position<0&&!lyrics.lines.isEmpty()?"Trình phát chưa gửi vị trí":lyrics.message;
        boolean other=!lyrics.choices.isEmpty()&&(!list||!lyrics.lines.isEmpty()||choicePage>0);
        label(status,26,56,other?260:344,44,16,accent,false);
        if(!lyrics.localFile){
            if(other)option(list?(lyrics.lines.isEmpty()?"Đầu trang":"Quay lại"):"Bản khác",286,52,98,52,false,()->{
                if(list&&!lyrics.lines.isEmpty()){choosing=false;layoutPanel();}
                else choose(0);
            });
            if(placement.getBoolean("lrclib",false)||placement.getBoolean("lastwave",false))
                option("Tìm lại",384,52,83,52,false,()->{choosing=false;lyrics.retry();});
        }
        rule(105);
        if(list){
            if(choicePage>=lyrics.choices.size())choicePage=0;
            for(int i=0;i<4&&i+choicePage<lyrics.choices.size();i++){
                Match m=lyrics.choices.get(i+choicePage);
                String line=m.source()+" · "+m.artist+" · "+m.title;
                int y=107+50*i;
                TextView v=button(line,line,25,y,343,50,17,0,()->{choosing=false;lyrics.select(m);});
                v.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
                label((m.words?"Từ ":m.synced?"♫ ":"")+time(m.seconds*1000L),368,y,90,50,16,
                    !m.confident?0xffffc38f:m.synced?accent:MUTED,true).setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
            }
            if(choicePage>0)option("‹ Trước",18,313,100,54,false,()->choose(choicePage-4));
            label((choicePage/4+1)+" / "+((lyrics.choices.size()+3)/4),136,313,65,54,16,MUTED,true);
            if(choicePage+4<lyrics.choices.size())option("Sau ›",208,313,92,54,false,()->choose(choicePage+4));
            row("Nạp LRC",Glyph.Mark.IMPORT,333,313,135,54,this::importFile);
            return;
        }
        if(lyrics.lines.isEmpty()){
            label(artist,20,163,444,43,21,WHITE,true).setGravity(Gravity.CENTER);
            boolean online=!lyrics.localFile&&(placement.getBoolean("lrclib",false)||placement.getBoolean("lastwave",false));
            if(online)option("Sửa tên bài",58,225,175,54,true,this::correctSong);
            option("Nạp tệp LRC",online?251:155,225,174,54,!online,this::importFile);
            return;
        }
        for(int i=0;i<5;i++){
            final int row=i;
            Runnable jump=()->{
                int index=active+row-2;
                if(!lyrics.plain&&index>=0&&index<lyrics.lines.size())seek(lyrics.lines.get(index).time-lyrics.shift);
            };
            int y=110+i*40;
            rows[i]=i==2?lineButton("Dòng lời",24,y,436,40,25,0,true,jump)
                :button("","Dòng lời",24,y,436,40,19,0,jump);
            if(!lyrics.plain)rows[i].setOnLongClickListener(v->align(active+row-2));
            rows[i].setTextColor(i==2?WHITE:MUTED);
            rows[i].setAlpha(i==0||i==4?.52f:i==2?1:.86f);
        }
        rule(315);
        action("Câu trước",Glyph.Mark.UP,9,316,48,()->scroll(-1));
        action("Câu sau",Glyph.Mark.DOWN,57,316,48,()->scroll(1));
        if(!lyrics.plain){
            followView=option("Theo nhạc",105,316,139,58,false,()->{browse=-1;syncText();});
            button("−","Lời muộn hơn 100 ms",245,316,47,58,24,0,()->adjust(-100));
            shiftView=button(shiftLabel(),"Đặt lại độ lệch",292,316,76,58,16,0,()->adjust(-lyrics.shift));
            button("+","Lời sớm hơn 100 ms",368,316,47,58,24,0,()->adjust(100));
        }
        action("Nạp LRC",Glyph.Mark.IMPORT,415,316,58,this::importFile);
    }
    private boolean trackingRows,manualDrag;
    private int initialRow;
    private boolean browseGesture(MotionEvent event){
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            trackingRows=event.getY()>=px(110)&&event.getY()<px(310)&&
                event.getX()>=left&&event.getX()<left+px(panelWidth);
            if(trackingRows){
                swipeY=event.getY();initialRow=active;
                getParent().requestDisallowInterceptTouchEvent(true);
            }
        }
        if(!trackingRows)return false;
        if(action==MotionEvent.ACTION_MOVE){
            float dy=swipeY-event.getY();
            if(!manualDrag&&Math.abs(dy)>ViewConfiguration.get(getContext()).getScaledTouchSlop()){
                MotionEvent cancel=MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
                manualDrag=true;
            }
            if(manualDrag)browseTo(initialRow+Math.round(dy/(40*scale)));
        }
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
            getParent().requestDisallowInterceptTouchEvent(false);
            boolean consume=manualDrag;manualDrag=trackingRows=false;
            return consume;
        }
        return manualDrag;
    }
    private void browseTo(int index){
        if(lyrics.lines.isEmpty())return;
        browse=Math.max(0,Math.min(lyrics.lines.size()-1,index));
        syncText();
    }
    private void scroll(int step){browseTo(active+step);}
    private boolean align(int index){
        long now=current();
        if(index<0||index>=lyrics.lines.size()||now<0)return true;
        Lrc.Line line=lyrics.lines.get(index);
        if(line.text.isEmpty())return true;
        long delta=line.time-now;
        if(Math.abs(delta)>120000){
            Toast.makeText(getContext(),"Chọn câu cách vị trí phát tối đa 2 phút",Toast.LENGTH_SHORT).show();
            return true;
        }
        adjust((int)delta-lyrics.shift);
        return true;
    }
    private String shiftLabel(){return String.format(Locale.ROOT,"%+.1fs",lyrics.shift/1000f);}
    private void adjust(int delta){
        lyrics.nudge(lyrics.shift+delta);text(shiftView,shiftLabel());browse=-1;syncText();
    }
    private void highlight(){
        long pos=displayTime();
        Lrc.Line line=sung>=0&&sung<lyrics.lines.size()&&pos>=0?lyrics.lines.get(sung):null;
        if(rows[2]!=null)((KaraokeText)rows[2]).highlight(browse<0?line:null,pos+lyrics.shift);
        if(captionView!=null)((KaraokeText)captionView).highlight(caption.isEmpty()?null:line,pos+lyrics.shift);
    }
    private void correctSong(){
        if(preview)((MainActivity)getContext()).correctSong();
        else getContext().startActivity(new Intent(getContext(),MainActivity.class).putExtra("correctSong",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
    private void importFile(){
        if(preview)((MainActivity)getContext()).pickLyrics();
        else getContext().startActivity(new Intent(getContext(),MainActivity.class).putExtra("pickLrc",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
    private TextView sleepView;
    private boolean focusHeld,focusRunning,mixOn;
    private void focusChanged(){
        timer=focus.label();layoutPanel();
    }
    private void focusPanel(){
        focusHeld=focus.paused();focusRunning=focus.remaining()>0;
        focusView=label(timer,152,65,287,76,focusRunning?55:34,WHITE,true);
        focusView.setGravity(Gravity.CENTER);
        focusView.setFontFeatureSettings("tnum");
        int[] mins={15,25,45};
        for(int i=0;i<3;i++){
            int n=mins[i];
            option(n+" phút",153+i*96,156,92,54,focusRunning&&focus.duration()==n*60000L,()->{
                focus.start(n);focusChanged();
            });
        }
        if(focusRunning){
            option(focusHeld?"Tiếp tục":"Tạm dừng",145,220,116,54,true,()->{focus.toggle();focusChanged();});
            action("Đặt lại",Glyph.Mark.RESET,263,218,56,()->{focus.reset();focusChanged();});
            option("Không gian",319,220,129,54,false,()->change(SPACE,true));
        }else{
            row("Đặt lại",Glyph.Mark.RESET,149,216,125,54,()->{focus.reset();focusChanged();});
            row("Không gian",Glyph.Mark.RAIN,277,216,169,54,()->change(SPACE,true));
        }
    }
    private void hubPanel(){
        rule(60);
        row("Tập trung",Glyph.Mark.CLOCK,23,74,210,66,()->change(FOCUS,true));
        row("Không gian",Glyph.Mark.RAIN,248,74,213,66,()->change(SPACE,true));
        row("Giao diện",Glyph.Mark.MIX,23,143,210,66,()->change(STYLE,true));
        if(close!=null)row("Tắt đảo",Glyph.Mark.POWER,248,143,213,66,close);
        else row(dock==null?"Đảo nhỏ":"Thử mini",Glyph.Mark.CAMERA,248,143,213,66,()->{
            show(MUSIC,false);
            if(atCamera())mini(true);
        });
        rule(218);
        if(SleepTimer.armed()){
            sleepView=label("",27,236,269,62,20,WHITE,true);
            option("Hủy hẹn",312,240,147,54,true,()->{SleepTimer.cancel();layoutPanel();});
        }else{
            label("Hẹn dừng",27,236,128,60,19,MUTED,false);
            for(int i=0;i<3;i++){
                int n=15*(1<<i);
                option(n+" phút",149+105*i,236,102,60,false,()->{
                    if(!SleepTimer.arm(controller,ambient.playing(),n)){
                        notice("Hãy phát nhạc có thể tạm dừng hoặc bật âm nền.");return;
                    }
                    if(preview&&!IslandService.running)notice("Bật đảo để giữ hẹn giờ khi rời ứng dụng.");
                    layoutPanel();
                });
            }
        }
    }
    private void notice(String message){
        Toast.makeText(getContext(),message,Toast.LENGTH_SHORT).show();
    }
    private void toggle(String name,boolean value){
        settings.edit().putBoolean(name,!value).apply();prefs();rebuild();
    }
    private void setOption(String name,int value){
        settings.edit().putInt(name,value).apply();prefs();layoutPanel();
    }
    private void stylePanel(){
        option("Giảm chuyển động",201,6,205,48,reduced,()->toggle("reduced",reduced));
        rule(60);
        for(int i=0;i<4;i++){
            int id=i;
            TextView v=option(Ui.THEMES[i],19+i*112,74,108,49,i==theme,()->setOption("theme",id));
            v.setTextColor(NightSky.COLORS[i][0]);
            option(SoundScene.FILTERS[i],19+i*112,128,108,49,filter==i,()->setOption("filter",id));
        }
        rule(189);
        label("Cường độ nhạc",25,195,159,52,18,MUTED,false);
        label("Tốc độ pet",25,248,159,52,18,MUTED,false);
        for(int i=0;i<3;i++){
            int value=75+i*25,gain=50+i*50;
            option(gain+"%",181+i*95,196,92,48,strength==gain,()->setOption("strength",gain));
            option(value+"%",181+i*95,249,92,48,speed==value,()->setOption("speed",value));
        }
        option("Sao",20,305,125,49,stars,()->toggle("stars",stars));
        option("Lời nổi",159,305,139,49,pill,()->toggle("pill",pill));
        option("Theo nhạc",312,305,150,49,dance,()->toggle("dance",dance));
    }
    private void spacePanel(){
        mixOn=ambient.playing();
        option(mixOn?"Tạm dừng":"Phát nền",274,4,134,52,mixOn,()->{
            if(ambient.playing())ambient.stop();
            else if(!ambient.start()){notice("Tăng âm tổng và ít nhất một lớp âm.");return;}
            if(ambient.playing()&&preview&&!IslandService.running)notice("Bật đảo để nghe khi rời ứng dụng.");
            layoutPanel();
        });
        String[] presets={"Mưa êm","Bếp lửa","Tán cây"};
        for(int i=0;i<presets.length;i++){
            int n=i;boolean match=true;
            for(int j=0;j<SoundMix.LAYERS;j++)match&=ambient.level(j)==Ambient.PRESETS[i][j];
            option(presets[i],141+109*i,61,106,50,match,()->{ambient.preset(n);layoutPanel();});
        }
        String[] names={"Mưa đêm","Lửa trại","Gió rừng","Ồn nâu","Âm tổng"};
        for(int i=0;i<names.length;i++){
            int n=i,y=114+46*i;
            label(names[i],146,y,97,46,18,n==4?accent:WHITE,n==4);
            TextView value=label(ambient.level(n)+"%",401,y,59,46,16,MUTED,false);
            value.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
            value.setFontFeatureSettings("tnum");
            SeekBar volume=new SeekBar(getContext());volume.setMax(100);volume.setProgress(ambient.level(n));
            volume.setContentDescription(names[i]);
            volume.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
            volume.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));
            volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                boolean touch;
                public void onProgressChanged(SeekBar bar,int level,boolean user){
                    if(!user)return;
                    ambient.level(n,level);text(value,level+"%");
                    if(!touch)ambient.save();
                }
                public void onStartTrackingTouch(SeekBar bar){touch=true;}
                public void onStopTrackingTouch(SeekBar bar){touch=false;ambient.save();bar.post(IslandView.this::layoutPanel);}
            });
            put(volume,236,y,174,46);
        }
        row("Hẹn dừng",Glyph.Mark.CLOCK,145,347,149,53,()->change(HUB,true));
        option("Tập trung",298,347,160,53,false,()->change(FOCUS,true));
    }
    private static void text(TextView v,String value){
        if(v!=null&&!android.text.TextUtils.equals(v.getText(),value))v.setText(value);
    }
    private void syncText(){
        if(open&&page==MUSIC&&updateShown!=Updates.available){rebuild();return;}
        text(clockView,clock);
        if(sleepView!=null)text(sleepView,"Dừng sau  "+time(SleepTimer.left()+999));
        text(focusView,page==MUSIC&&timer.equals("Chưa bắt đầu")?"Tập trung":timer);
        if(followView!=null){
            text(followView,browse<0?"Đang theo nhạc":"Theo nhạc");
            followView.setTextColor(browse<0?MUTED:accent);
        }
        long pos=displayTime();
        if(trackTime!=null){
            text(trackTime,(trackChange.estimated()?"≈":"")+time(pos));
            if(!dragging)progress.setProgress(duration>0&&pos>0?(int)Math.min(1000,pos*1000/duration):0);
        }
        boolean known=pos>=0&&(duration==0||pos<duration);
        pos+=lyrics.shift;
        int previous=active;
        sung=!known||lyrics.plain?-1:Lrc.displayIndex(lyrics.lines,pos);
        Lrc.Line cue=sung<0?null:lyrics.lines.get(sung);
        String next=cue!=null&&Lrc.visible(cue,pos)?cue.text:"";
        boolean newLine=!caption.equals(next);
        caption=next;
        if(!open&&(pill&&playing&&!caption.isEmpty())!=hasCaption&&showPill()!=hasCaption){
            rebuild();return;
        }
        text(captionView,caption.isEmpty()&&open?lyrics.message:caption);
        if(captionView!=null&&newLine&&!dragging&&!caption.isEmpty()&&motion()){
            captionView.animate().cancel();
            captionView.setAlpha(.52f);captionView.setTranslationY(px(5));
            captionView.animate().alpha(1).translationY(0).setDuration(165).start();
        }
        active=Math.max(0,Math.min(lyrics.lines.size()-1,browse>=0?browse:Math.max(0,sung)));
        if(rows[0]!=null)for(int i=0;i<5;i++){
            int index=active+i-2;
            String line=index>=0&&index<lyrics.lines.size()?lyrics.lines.get(index).text:"";
            if(!android.text.TextUtils.equals(rows[i].getText(),line)){
                text(rows[i],line);rows[i].setContentDescription(line);
                if(!manualDrag&&Math.abs(previous-active)==1&&previous>=0&&motion()){
                    rows[i].animate().cancel();
                    rows[i].setTranslationY(px(13)*(active-previous));
                    rows[i].animate().translationY(0).setDuration(210).start();
                }
            }
        }
        lastText=SystemClock.uptimeMillis();
        highlight();
        scheduleText();
    }
    private long lastText;
    private boolean textPending;
    private void scheduleText(){
        if(dead||paused||textPending||!playing||!isShown()||!isAttachedToWindow())return;
        boolean timed=!lyrics.lines.isEmpty()&&!lyrics.plain&&position>=0;
        if(open?page!=MUSIC&&page!=LYRICS:!pill||!timed)return;
        if(page==LYRICS&&open&&(rows[2]==null||!timed||browse>=0))return;
        textPending=true;
        if(timed&&motion()&&(rows[2]!=null||captionView!=null&&!caption.isEmpty()))
            // Prevent a second callback in the same frame on a coarse uptime clock.
            postOnAnimationDelayed(textTick,1);
        else postDelayed(textTick,timed?55:200);
    }
    private final Runnable textTick=new Runnable(){
        public void run(){
            textPending=false;
            if(dead||paused||!playing||!isAttachedToWindow()||!isShown())return;
            // Only the karaoke paint needs display-rate updates.
            if(SystemClock.uptimeMillis()-lastText>=48)syncText();
            else{highlight();scheduleText();}
        }
    };
    @Override protected void onDetachedFromWindow(){
        listen(false);removeCallbacks(retryMedia);
        if(watchingBattery){getContext().unregisterReceiver(batteryEvents);watchingBattery=false;}
        clearCard();clearMini();removeCallbacks(textTick);textPending=false;super.onDetachedFromWindow();
    }

    private long playAction(){
        return PlaybackState.ACTION_PLAY_PAUSE|(playing?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY);
    }
    private void transport(Canvas c,float x,boolean backwards,boolean skip){
        c.save();c.translate(x,230);if(backwards)c.scale(-1,1);
        paint.setColor(skip?WHITE:atCamera()?accent:0xff10131b);
        long action=skip?(backwards?PlaybackState.ACTION_SKIP_TO_PREVIOUS:PlaybackState.ACTION_SKIP_TO_NEXT):playAction();
        if((actions&action)==0)paint.setAlpha(112);
        if(!skip&&playing){
            c.drawRoundRect(-7,-9,-2,9,1,1,paint);c.drawRoundRect(2,-9,7,9,1,1,paint);
        }else{
            triangle.rewind();triangle.moveTo(-7,-9);triangle.lineTo(7,0);triangle.lineTo(-7,9);triangle.close();
            c.drawPath(triangle,paint);
            if(skip)c.drawRect(8,-9,10,9,paint);
        }
        c.restore();
    }
    private boolean idleMini(){return !playing&&title.isEmpty()&&actions==0;}
    private final Paint miniClock=new Paint(Paint.ANTI_ALIAS_FLAG);
    private int miniHalf(){return showBattery&&panelWidth>=220?110:85;}
    private void drawCamera(Canvas c,float dt,long now,boolean animate){
        float cx=panelWidth*.5f,amount=opening(now);
        c.save();c.translate(left,0);c.scale(scale,scale);
        halo.lens(c,dock,cx,amount,scene,mini,backing);
        float radius=dock.radius+4;
        aura(c,cx-radius,dock.cy-radius,radius*2,radius*2,radius,now);
        if(mini&&amount>.01f){
            float top=dock.upper+1;
            c.save();
            c.translate(cx,top);
            c.scale(.23f+.77f*amount,amount);
            paint.setColor(backing);
            int half=miniHalf();
            c.drawRoundRect(-half,0,half,36,18,18,paint);
            if(transparency<100&&!vfx.aura.on)halo.border(c,-half,0,2*half,36,18,true);
            aura(c,-half,0,half*2,36,18,now);
            if(idleMini()){
                scene.clockLight(c,0,18,40,20);
                c.drawText(clock,0,24,miniClock);
            }else{
                paint.setColor((accent&0xffffff)|0x33000000);
                c.drawCircle(0,18,13.2f+scene.light,paint);
                c.save();c.translate(0,18);c.scale(.66f,.66f);c.translate(0,-230);
                transport(c,-48,true,true);transport(c,0,false,false);transport(c,48,false,true);
                c.restore();
            }
            if(half==110&&device.percent>=0)badge.compact(c,device,68,18,accent);
            halo.chevron(c,half-16,18,false);
            pet.draw(c,6-half,34,35,animate?dt:0,now,scene,speed/100f);
            c.restore();
        }
        if(motion())halo.sparks(c,now);
        if(animate&&trails&&!preview){
            badge.beats(c,cx,dock.cy,dock.radius+5.6f,leftLight,rightLight,scene.first(),scene.second());
        }
        if(chargeRing&&device.percent>=0)badge.ring(c,device,cx,dock.cy,dock.radius+3.6f,accent,now,animate);
        if(showBattery&&device.percent>=0){
            float y=dock.upper+7;
            if(!mini){
                paint.setStyle(Paint.Style.FILL);paint.setColor(0xff0b101b);
                c.drawRoundRect(cx-19,y-8,cx+19,y+8,7,7,paint);
                badge.compact(c,device,cx,y,accent);
            }
        }
        halo.maskLens(c,dock,cx);
        c.restore();
    }
    private void aura(Canvas c,float x,float y,float w,float h,float round,long now){
        rim.aura(c,x,y,w,h,round,scene.first(),scene.second(),vfx,leftLight,rightLight,pan,stereoLive,now);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(dead||paused||getWidth()==0)return;
        long now=SystemClock.uptimeMillis();
        float dt=Math.min(.04f,Math.max(0,(now-lastFrame)/1000f));lastFrame=now;
        long elapsed=SystemClock.elapsedRealtime();
        Rhythm.Frame data=OutputSpectrum.latest;
        boolean animate=motion();
        if(!waveEnabled||data!=null&&!data.fresh(elapsed))data=null;
        scene.update(data,elapsed,dt,strength/100f,animate,glow);
        MusicInput input=MusicInput.read(elapsed);
        stereoLive=animate&&waveEnabled&&input.stereo;
        float scaleLight=strength*glow/10000f;
        leftLight=stereoLive?Math.min(1,input.lightL*scaleLight):scene.light;
        rightLight=stereoLive?Math.min(1,input.lightR*scaleLight):scene.light;
        float target=stereoLive?input.pan:0;
        pan+=(target-pan)*(1-(float)Math.exp(-dt*vfx.flow.speed*16));
        if(stereoLive){scene.light=Math.max(leftLight,rightLight);scene.bass=input.peak();}
        if(animate&&waveEnabled&&waterEnabled){
            water.field.sensitivity=vfx.waterGain;
            water.field.advance(elapsed,input.peak()*strength*.01f,input.waterPan,1,0,1);
        }else water.field.clear();
        halo.step(scene,dt,glow,animate);
        if(atCamera()){
            drawCamera(c,dt,now,animate);
            if(isShown()&&(animate||transition>=0)){
                if(!mini&&data==null)postInvalidateDelayed(33);
                else postInvalidateOnAnimation();
            }
            return;
        }
        float h=open?panelHeight:46,w=panelWidth,r=open?26:16;
        c.save();c.translate(left,0);c.scale(scale,scale);
        outline.rewind();outline.addRoundRect(0,0,w,h,r,r,Path.Direction.CW);c.clipPath(outline);
        c.drawColor(backing);
        boolean player=open&&page==MUSIC&&!title.isEmpty();
        if(open&&page==LYRICS&&transparency<100){
            if(wash==null||washColor!=accent){
                washColor=accent;
                wash=new RadialGradient(245,210,295,accent&0xffffff|0x20000000,0,Shader.TileMode.CLAMP);
            }
            paint.setShader(wash);paint.setColor(WHITE);c.drawRect(0,0,w,h,paint);paint.setShader(null);
        }
        if(open&&petSize()>0&&!player&&transparency<100)sky.landscape(c,palette,stars,h,transparency);
        if(transparency<100&&(!open||page==MUSIC))scene.sky(c,w,h,stars,!open);
        if(open&&page==FOCUS){
            paint.setColor(0x35ffffff);c.drawRoundRect(164,143,428,147,2,2,paint);
            float done=focus.progress();
            if(done>0){
                paint.setColor(accent);c.drawRoundRect(164,143,164+264*done,147,2,2,paint);
            }
        }
        if(open&&page==MUSIC&&!player){
            scene.clockLight(c,290,93,116,48);
            if(waveEnabled&&!reduced)drawWave(c,199,30,120,17);
        }
        if(showBattery&&open&&page==MUSIC)badge.draw(c,device,updateShown?126:player?105:28,30,1.02f,accent,now,animate);
        if(player){
            scene.clockLight(c,66,30,53,25);
            if(waveSpace()>0)drawWave(c,28,231,404,19);
            scene.vinyl(c);
            paint.setColor(0xff08090e);c.drawCircle(90,141,73,paint);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(.7f);paint.setColor(0x36ffffff);
            for(int i=56;i<74;i+=3)c.drawCircle(90,141,i,paint);
            if(playing&&animate)rotation=(rotation+dt*(22+scene.bass*9))%360;
            paint.setStrokeWidth(15);paint.setColor(0x13ffffff);
            for(int i=0;i<2;i++)c.drawArc(26,77,154,205,rotation+i*180,25,false,paint);
            paint.setStyle(Paint.Style.FILL);
            c.save();
            outline.rewind();outline.addCircle(90,141,53,Path.Direction.CW);c.clipPath(outline);
            if(art!=null&&!art.isRecycled()){
                int side=Math.min(art.getWidth(),art.getHeight());
                int x=(art.getWidth()-side)/2,y=(art.getHeight()-side)/2;
                crop.set(x,y,x+side,y+side);
                coverBounds.set(37,88,143,194);paint.setColor(WHITE);paint.setColorFilter(scene.tone);
                c.drawBitmap(art,crop,coverBounds,paint);paint.setColorFilter(null);
            }else{
                c.translate(32,40);c.scale(.84f,.84f);sky.draw(c,palette,stars,266);
            }
            c.restore();
            c.save();c.translate(230,299+waveSpace());c.scale(1.22f,1.22f);c.translate(0,-230);
            paint.setColor(accent);
            if((actions&playAction())==0)paint.setAlpha(106);
            c.drawCircle(0,230,25,paint);
            transport(c,-69,true,true);transport(c,0,false,false);transport(c,69,false,true);
            c.restore();
        }else if(!open){
            scene.clockLight(c,110,23,45,21);
            if(showBattery&&device.percent>=0){
                drawWave(c,144,23,35,12);
                badge.draw(c,device,188,23,.90f,accent,now,animate);
            }else drawWave(c,149,23,100,16);
            paint.setColor(MUTED);paint.setStrokeWidth(1.6f);
            c.drawLine(261,21,266,26,paint);c.drawLine(266,26,271,21,paint);
        }
        if(!open||petSize()>0)
            pet.draw(c,open?petLeft():12,h,open?petSize():52,animate?dt:0,now,scene,speed/100f);
        if(animate&&(!open||petSize()>0))halo.sparks(c,now);
        if(!vfx.aura.on&&(!open||player)&&transparency<100)halo.border(c,0,0,w,h,r,!open);
        aura(c,0,0,w,h,r,now);
        c.restore();
        if(animate&&isShown()&&(!open||petSize()>0||(vfx.aura.on||waterEnabled)&&waveEnabled))postInvalidateOnAnimation();
    }
}
