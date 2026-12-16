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
    private final Path outline=new Path();
    private final SoundScene scene=new SoundScene();
    private final Halo halo=new Halo();
    private final SharedPreferences placement;
    private CameraDock dock;
    private boolean mini,hasCaption,folding,pulling,closing;
    private float unfold,origin,swipeY,swipeX;
    private long transition=-1;
    private int glow;
    private final Runnable foldLater=()->mini(false);
    private final Runnable finishFold=()->{
        folding=false;mini=false;transition=-1;unfold=0;rebuild();
    };
    private final RectF coverBounds=new RectF();
    private static final int WHITE=0xfff7f7ff,MUTED=0xffbfc5d9,CARD=0x19ffffff;
    private static final int MUSIC=0,LYRICS=1,FOCUS=2,SPACE=3,AI=4,STYLE=5,HUB=6;
    private int page,accent,theme,offset,active=-1;
    private boolean open,paused,dead,playing,dance,stars,pill;
    private float panelWidth,panelHeight,scale=1,rate,rotation;
    private long lastFrame,position=-1,duration,anchor;
    private String title="",artist="",key="",clock="",timer="",caption="";
    private MediaController controller;
    private Bitmap art;
    private TextView clockView,focusView,playButton,trackTime,captionView;
    private final TextView[] rows=new TextView[5];
    private final Ambient ambient=new Ambient();
    private int[] palette;
    private int speed,washColor,filter,strength;
    private boolean reduced;
    private int sung=-1;
    private boolean motion(){return !reduced&&android.animation.ValueAnimator.areAnimatorsEnabled();}
    private Shader wash;
    IslandView(Context c,boolean preview,Runnable close){
        super(c);
        this.preview=preview;this.close=close;open=preview;
        settings=c.getSharedPreferences("island",0);
        placement=c.getSharedPreferences("placement",0);
        media=new Media(c);focus=new Focus(c);lyrics=new TrackLyrics(this);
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
        theme=settings.getInt("theme",3);palette=NightSky.COLORS[theme];accent=palette[0];
        stars=settings.getBoolean("stars",true);dance=settings.getBoolean("dance",true);
        filter=settings.getInt("filter",1);
        strength=settings.getInt("strength",100);
        reduced=settings.getBoolean("reduced",false);
        glow=settings.getInt("glow",100);
        scene.configure(filter,accent);
        speed=settings.getInt("speed",100);pill=settings.getBoolean("pill",true);
    }
    boolean atCamera(){return dock!=null&&!open;}
    private void dimensions(){
        dock=OverlayWindow.camera(getContext(),placement);
        hasCaption=!open&&showPill();
        if(atCamera()){
            panelWidth=dock.width(mini,hasCaption);
            panelHeight=dock.height(mini,hasCaption);
            return;
        }
        panelWidth=open?(page==LYRICS||page==AI||page==SPACE||page==STYLE?484:460):294;
        panelHeight=open?(page==STYLE?350:page==LYRICS?332:page==AI||page==SPACE?324:266):hasCaption?88:46;
    }
    private void scheduleFold(){
        removeCallbacks(foldLater);
        if(mini&&!folding&&placement.getBoolean("autoFold",true)
            &&!getContext().getSystemService(android.view.accessibility.AccessibilityManager.class).isTouchExplorationEnabled())
            postDelayed(foldLater,6000);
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
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(closing)return true;
        if(atCamera()){
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                swipeX=e.getRawX();swipeY=e.getRawY();pulling=false;removeCallbacks(foldLater);
            }
            float dy=e.getRawY()-swipeY;
            if(action==MotionEvent.ACTION_MOVE&&mini&&!folding&&motion()&&
                (pulling||dy<-px(5)&&-dy>Math.abs(e.getRawX()-swipeX))){
                pulling=true;transition=-1;
                unfold=Math.max(.08f,Math.min(1,1+dy/Math.max(1,px(42))));
                invalidate();return true;
            }
            if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP)scheduleFold();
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
        return super.dispatchTouchEvent(e);
    }
    private boolean showPill(){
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
        boolean fromDock=atCamera();
        clearMini();open=expand;page=target;offset=0;choosing=false;rebuild();
        animate().cancel();
        setScaleX(1);setScaleY(1);
        if(open&&motion()){
            setPivotY(0);setScaleY(fromDock?.48f:.93f);setScaleX(fromDock?.61f:.97f);
            animate().scaleY(1).scaleX(1).setDuration(fromDock?362:236)
                .setInterpolator(new android.view.animation.OvershootInterpolator(.76f)).start();
        }
    }
    private void rebuild(){
        if(dead)return;
        dimensions();resize();layoutPanel();
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();post(textTick);post(this::rebuild);}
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
    private MediaController watched;
    private boolean reread;
    private void requestRead(){
        if(reading)reread=true;
        else refresh();
    }
    private void watch(MediaController next){
        if(watched==next||watched!=null&&next!=null&&watched.getSessionToken().equals(next.getSessionToken()))return;
        if(watched!=null)watched.unregisterCallback(sessionEvents);
        watched=next;
        if(next!=null)next.registerCallback(sessionEvents);
    }
    void onPause(){paused=true;ambient.stop();watch(null);}
    void onResume(){paused=false;invalidate();}
    void destroy(){dead=true;animate().cancel();clearMini();watch(null);ambient.stop();worker.shutdownNow();lyrics.destroy();}
    void refresh(){
        if(dead)return;
        long sleep=settings.getLong("sleep",0);
        if((!preview||!IslandService.running)&&sleep>0&&System.currentTimeMillis()>=sleep){
            if(Media.playing(controller))controller.getTransportControls().pause();
            settings.edit().remove("sleep").apply();
            if(open&&page==HUB)layoutPanel();
        }
        if(paused||getVisibility()!=VISIBLE||reading)return;
        reading=true;
        worker.execute(()->{
            try{
                MediaController mc=media.active();
                MediaMetadata meta=mc==null?null:mc.getMetadata();
                String name=Media.value(meta,MediaMetadata.METADATA_KEY_TITLE);
                String by=Media.value(meta,MediaMetadata.METADATA_KEY_ARTIST),id=Media.key(mc,meta);
                PlaybackState state=mc==null?null:mc.getPlaybackState();
                long len=meta==null?0:Math.max(0,meta.getLong(MediaMetadata.METADATA_KEY_DURATION));
                long pos=state==null?-1:state.getPosition();
                long stamp=state==null?0:state.getLastPositionUpdateTime();
                boolean running=state!=null&&state.getState()==PlaybackState.STATE_PLAYING;
                Bitmap cover=meta==null?null:meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if(cover==null&&meta!=null)cover=meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
                final Bitmap bitmap=cover;
                String time=android.text.format.DateFormat.format("HH:mm",System.currentTimeMillis()).toString();
                String remaining=focus.label();
                post(()->{
                    if(dead||paused||getVisibility()!=VISIBLE)return;
                    watch(mc);
                    boolean changed=(position<0)!=(pos<0)||!id.equals(key)||running!=playing||duration!=len;
                    if(!id.equals(key)){offset=0;choosing=false;choicePage=0;}
                    title=name;artist=by;controller=mc;art=bitmap;key=id;playing=running;
                    duration=len;anchor=stamp;position=pos;rate=state==null?1:state.getPlaybackSpeed();
                    timer=remaining;clock=time;
                    int oldTheme=theme,oldSpeed=speed,oldFilter=filter,oldStrength=strength,oldGlow=glow;
                    boolean oldPill=pill,oldDance=dance,oldStars=stars,oldReduced=reduced;
                    prefs();
                    int oldShift=lyrics.shift;
                    lyrics.update(key,title,artist,duration);
                    if(shiftView!=null&&oldShift!=lyrics.shift)text(shiftView,shiftLabel());
                    if(changed||oldGlow!=glow||oldFilter!=filter||oldReduced!=reduced||oldStrength!=strength||theme!=oldTheme||oldPill!=pill||oldSpeed!=speed||oldDance!=dance||oldStars!=stars)rebuild();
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
    void lyricsChanged(){offset=0;rebuild();}
    private long current(){
        return Playhead.at(position,anchor,rate,playing,duration,SystemClock.elapsedRealtime());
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
            controller.getTransportControls().seekTo(Math.max(0,ms));offset=0;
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
        KaraokeText v=new KaraokeText(getContext(),open?WHITE:accent,Math.max(1,px(5)),center);
        label(v,"",x,y,w,h,size,WHITE,true);
        return clickable(v,desc,bg,task);
    }
    private TextView clickable(TextView v,String desc,int bg,Runnable task){
        v.setContentDescription(desc);v.setFocusable(true);
        android.graphics.drawable.GradientDrawable body=new android.graphics.drawable.GradientDrawable();
        body.setCornerRadius(px(10));body.setColor(bg);
        v.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x40ffffff),body,null));
        v.setOnClickListener(b->task.run());return v;
    }
    private void chip(String text,int x,int y,int w,boolean selected,Runnable task){
        button(text,text,x,y,w,36,14,selected?0x405f79c8:CARD,task).setTextColor(selected?accent:WHITE);
    }
    private void layoutPanel(){
        if(dead||getWidth()<1||getHeight()<1)return;
        scale=Math.min(getWidth()/panelWidth,getHeight()/panelHeight);
        if(atCamera())scale=Math.min(scale,dock.density);
        else if(preview)scale=Math.min(scale,getWidth()/520f);
        left=(getWidth()-px(panelWidth))/2;
        removeAllViews();dragging=false;
        Arrays.fill(rows,null);focusView=playButton=trackTime=captionView=shiftView=null;
        int w=(int)panelWidth,h=(int)panelHeight;
        if(atCamera()){
            cameraPanel(w);
        }else if(!open){
            petButton(6,0,62,46);
            clockView=label(clock,72,0,76,46,15,WHITE,true);
            button("","Mở đảo",68,0,w-68,46,15,0,()->change(MUSIC,true));
            if(hasCaption){
                captionView=lineButton("Xem lời bài hát",0,52,w,36,15,0xf0141724,true,()->change(LYRICS,true));
                captionView.setPadding(px(10),0,px(10),0);
            }
        }else{
            button(page==HUB?"‹  Nhạc":"⊞  Hub","Hub",8,3,76,42,15,page==HUB?CARD:0,()->change(page==HUB?MUSIC:HUB,true));
            clockView=button(clock,"Thu gọn",85,3,80,42,17,0,()->change(MUSIC,false));
            String[] names={"Lời bài hát","Tập trung","Không gian","Hoạt động AI","Giao diện","Thu gọn"};
            for(int i=0;i<6;i++){
                int index=i+1;
                button("",names[i],w-284+i*46,4,42,40,15,page==index?CARD:0,
                    ()->change(index==6||page==index?MUSIC:index,index!=6));
            }
            int pw=petSize();
            petButton(0,h-pw,pw,pw);
            switch(page){
                case MUSIC:musicPanel();break;
                case LYRICS:lyricsPanel();break;
                case FOCUS:focusPanel();break;
                case STYLE:stylePanel();break;
                case AI:aiPanel();break;
                case SPACE:spacePanel();break;
                case HUB:hubPanel();break;
            }
        }
        syncText();invalidate();
    }
    private void cameraPanel(int w){
        int cx=w/2,top=dock.upper;
        if(mini){
            button("","Thu về camera",cx-36,0,72,top,12,0,()->mini(false));
            petButton(cx-86,top,38,38);
            button("","Bài trước",cx-48,top,32,38,12,0,()->{
                if(Media.supports(controller,PlaybackState.ACTION_SKIP_TO_PREVIOUS))controller.getTransportControls().skipToPrevious();
            });
            button("",playing?"Tạm dừng":"Phát",cx-16,top,32,38,12,0,()->Media.toggle(controller));
            button("","Bài sau",cx+16,top,32,38,12,0,()->{
                if(Media.supports(controller,PlaybackState.ACTION_SKIP_TO_NEXT))controller.getTransportControls().skipToNext();
            });
            button("","Mở đảo",cx+48,top,38,38,12,0,()->change(MUSIC,true));
        }else button("","Mở mini",cx-28,0,56,top+18,12,0,()->mini(true));
        if(hasCaption){
            captionView=lineButton("Xem lời bài hát",0,dock.body(mini)+2,w,32,14,0xf5121521,true,()->change(LYRICS,true));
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
        if(motion())halo.touch(atCamera()?panelWidth/2-66:open?petSize()*.5f:37,
            atCamera()?dock.upper+25:open?panelHeight-petSize()*.5f:30,now);
        invalidate();
    }
    private int petSize(){return page==LYRICS?54:page==MUSIC?(title.isEmpty()?192:78):128;}
    private void musicPanel(){
        int x=title.isEmpty()?194:177,w=446-x;
        if(!title.isEmpty())button("","Mở lời bài hát",15,55,155,132,16,0,()->change(LYRICS,true));
        label(title.isEmpty()?"PAWISLAND":playing?"Đang phát":"Tạm dừng",x,54,w,20,12,accent,true);
        label(title.isEmpty()?"Chưa có bài hát":title,x,75,w,32,21,WHITE,true);
        label(artist.isEmpty()?"Âm thanh hệ thống":artist,x,107,w,22,14,MUTED,false);
        captionView=lineButton("Lời bài hát",x,131,w,30,14,0,false,()->change(LYRICS,true));
        captionView.setTextColor(accent);captionView.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        SeekBar seek=new SeekBar(getContext());seek.setMax(1000);seek.setPadding(0,0,0,0);
        seek.setThumb(null);seek.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        seek.setEnabled(duration>0&&Media.supports(controller,PlaybackState.ACTION_SEEK_TO));
        seek.setContentDescription("Tua nhạc");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int n,boolean user){}
            public void onStartTrackingTouch(SeekBar b){dragging=true;}
            public void onStopTrackingTouch(SeekBar b){dragging=false;seek(duration*b.getProgress()/1000);}
        });
        progress=seek;put(seek,x,162,w,26);
        trackTime=label("",x,187,w,17,11,MUTED,false);
        label(time(duration),x+w-60,187,60,17,11,MUTED,false).setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        int mid=x+w/2;
        button("","Bài trước",mid-96,207,54,46,15,0,()->{
            if(Media.supports(controller,PlaybackState.ACTION_SKIP_TO_PREVIOUS))controller.getTransportControls().skipToPrevious();
        });
        playButton=button("",playing?"Tạm dừng":"Phát",mid-26,207,52,46,21,0x36b7c8ff,()->Media.toggle(controller));
        button("","Bài sau",mid+42,207,54,46,15,0,()->{
            if(Media.supports(controller,PlaybackState.ACTION_SKIP_TO_NEXT))controller.getTransportControls().skipToNext();
        });
    }
    private SeekBar progress;
    private boolean dragging;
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
        label(title.isEmpty()?"Lời bài hát":title,22,51,282,25,16,WHITE,true);
        label(position<0&&!title.isEmpty()&&!lyrics.lines.isEmpty()?"Trình phát chưa gửi vị trí":lyrics.message,22,76,280,20,12,accent,false);
        boolean list=!lyrics.choices.isEmpty()&&(choosing||lyrics.lines.isEmpty());
        if(!title.isEmpty()&&!lyrics.localFile){
            if(!lyrics.choices.isEmpty()&&(!list||!lyrics.lines.isEmpty()||choicePage>0))chip(list?(lyrics.lines.isEmpty()?"Đầu trang":"Quay lại"):"Bản khác",303,54,87,false,()->{
                if(list&&!lyrics.lines.isEmpty()){choosing=false;layoutPanel();}
                else choose(0);
            });
            chip("Tìm lại",396,54,74,false,()->{choosing=false;lyrics.retry();});
        }
        if(list){
            if(choicePage>=lyrics.choices.size())choicePage=0;
            for(int i=0;i<4&&i+choicePage<lyrics.choices.size();i++){
                Match m=lyrics.choices.get(i+choicePage);
                String line=m.source()+" · "+m.artist+" · "+m.title;
                int y=102+42*i;
                TextView v=button(line,line,18,y,367,38,14,CARD,()->{choosing=false;lyrics.select(m);});
                v.setPadding(px(10),0,px(8),0);v.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
                label((m.words?"Từ ":m.synced?"♫ ":"")+time(m.seconds*1000L),390,y,82,38,13,
                    !m.confident?0xffffc38f:m.synced?accent:MUTED,true);
            }
            if(choicePage>0)chip("‹ Trước",72,280,98,false,()->choose(choicePage-4));
            label((choicePage/4+1)+" / "+((lyrics.choices.size()+3)/4),187,280,65,36,14,MUTED,true);
            if(choicePage+4<lyrics.choices.size())chip("Sau ›",249,280,92,false,()->choose(choicePage+4));
            chip("Nạp LRC",350,280,112,false,this::importFile);
            return;
        }
        if(lyrics.lines.isEmpty()){
            label(title.isEmpty()?"Chưa có bài hát":artist,25,144,434,45,17,WHITE,true).setGravity(Gravity.CENTER);
            chip("Nạp LRC",177,214,130,false,this::importFile);
            return;
        }
        for(int i=0;i<5;i++){
            final int row=i;
            Runnable jump=()->{
                int index=active+row-2;
                if(!lyrics.plain&&index>=0&&index<lyrics.lines.size())seek(lyrics.lines.get(index).time-lyrics.shift);
            };
            rows[i]=i==2?lineButton("Dòng lời",18,99+i*34,448,34,19,0,true,jump)
                :button("","Dòng lời",18,99+i*34,448,34,15,0,jump);
            if(!lyrics.plain)rows[i].setOnLongClickListener(v->align(active+row-2));
            rows[i].setTextColor(i==2?WHITE:MUTED);
            rows[i].setAlpha(i==0||i==4?.48f:i==2?1:.8f);
        }
        chip("↑",61,282,41,false,()->scroll(-1));
        chip("↓",107,282,41,false,()->scroll(1));
        chip("Theo nhạc",153,282,93,false,()->{offset=0;syncText();});
        if(!lyrics.plain){
            button("−","Lời muộn hơn 100 ms",253,282,38,36,18,CARD,()->adjust(-100));
            shiftView=button(shiftLabel(),"Đặt lại độ lệch",293,282,72,36,13,0,()->adjust(-lyrics.shift));
            button("+","Lời sớm hơn 100 ms",367,282,38,36,18,CARD,()->adjust(100));
        }
        chip("LRC",410,282,56,false,this::importFile);
    }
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
        lyrics.nudge(lyrics.shift+delta);text(shiftView,shiftLabel());offset=0;syncText();
    }
    private void highlight(){
        long pos=current();
        Lrc.Line line=sung>=0&&sung<lyrics.lines.size()&&pos>=0?lyrics.lines.get(sung):null;
        if(rows[2]!=null)((KaraokeText)rows[2]).highlight(offset==0?line:null,pos+lyrics.shift);
        if(captionView!=null)((KaraokeText)captionView).highlight(caption.isEmpty()?null:line,pos+lyrics.shift);
    }
    private void scroll(int step){
        if(lyrics.lines.isEmpty())return;
        offset+=Math.max(0,Math.min(lyrics.lines.size()-1,active+step))-active;
        syncText();
    }
    private void importFile(){
        if(preview)((MainActivity)getContext()).pickLyrics();
        else getContext().startActivity(new Intent(getContext(),MainActivity.class).putExtra("pickLrc",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
    private void focusPanel(){
        label("Tập trung",148,55,290,25,18,accent,true);
        focusView=label(timer,148,85,296,67,32,WHITE,true);
        int[] mins={15,25,45};
        for(int i=0;i<3;i++){
            int n=mins[i];chip(n+" phút",148+i*100,160,92,false,()->{focus.start(n);refresh();});
        }
        chip("Đặt lại",148,209,140,false,()->{focus.reset();refresh();});
        chip("Không gian",298,209,142,false,()->change(SPACE,true));
    }
    private void hubPanel(){
        label("Hub",144,56,295,25,19,WHITE,true);
        label("Hẹn dừng nhạc",144,89,284,22,14,accent,true);
        for(int i=0;i<3;i++){
            int n=15*(1<<i);
            chip(n+" phút",144+101*i,117,94,false,()->{
                settings.edit().putLong("sleep",System.currentTimeMillis()+60000L*n).apply();layoutPanel();
            });
        }
        long sleep=settings.getLong("sleep",0);
        chip(sleep>0?"Huỷ hẹn · "+android.text.format.DateFormat.format("HH:mm",sleep):"Tập trung",144,162,296,sleep>0,()->{
            if(sleep>0){settings.edit().remove("sleep").apply();layoutPanel();}else change(FOCUS,true);
        });
        chip("Theo nhạc",144,208,143,dance,()->toggle("dance",dance));
        chip(close==null?"Giao diện":"Tắt đảo",297,208,143,false,()->{if(close!=null)close.run();else change(STYLE,true);});
    }
    private void toggle(String name,boolean value){
        settings.edit().putBoolean(name,!value).apply();prefs();rebuild();
    }
    private void setOption(String name,int value){
        settings.edit().putInt(name,value).apply();prefs();layoutPanel();
    }
    private void stylePanel(){
        label("Giao diện",140,53,160,28,18,WHITE,true);
        chip("Giảm chuyển động",310,53,156,reduced,()->toggle("reduced",reduced));
        String[] names={"Sakura","Mint","Peach","Moon"};
        for(int i=0;i<4;i++){
            int id=i;
            button(names[i],names[i],140+i*83,94,77,34,13,i==theme?0x44ffffff:CARD,
                ()->setOption("theme",id)).setTextColor(NightSky.COLORS[i][0]);
        }
        chip("Sao",140,136,80,stars,()->toggle("stars",stars));
        chip("Lời nổi",226,136,102,pill,()->toggle("pill",pill));
        chip("Theo nhạc",334,136,132,dance,()->toggle("dance",dance));
        label("Bộ lọc ánh sáng",140,178,315,22,13,MUTED,true);
        for(int i=0;i<4;i++){
            int id=i;
            chip(SoundScene.FILTERS[i],140+i*83,203,77,filter==i,()->setOption("filter",id));
        }
        label("Cường độ nhạc",140,248,116,36,14,WHITE,false);
        label("Tốc độ pet",140,293,116,36,14,WHITE,false);
        for(int i=0;i<3;i++){
            int value=75+i*25,gain=50+i*50;
            chip(gain+"%",259+i*71,248,65,strength==gain,()->setOption("strength",gain));
            chip(value+"%",259+i*71,293,65,speed==value,()->setOption("speed",value));
        }
    }
    private void aiPanel(){
        label("Hoạt động AI",135,57,330,32,18,WHITE,true);
        for(int i=0;i<2;i++){
            int y=97+i*89;
            android.graphics.drawable.GradientDrawable card=new android.graphics.drawable.GradientDrawable();
            card.setCornerRadius(px(14));card.setColor(CARD);card.setStroke(1,0x30ffffff);
            label("",132,y,336,81,14,WHITE,false).setBackground(card);
            label(i==0?"Codex":"Google Antigravity",149,y+10,302,28,16,WHITE,true);
            label("Chưa kết nối",149,y+42,300,24,14,MUTED,false);
        }
        label("Chưa có nguồn hoạt động trên Android",136,281,330,26,13,MUTED,false);
    }
    private void spacePanel(){
        label("Không gian",140,59,300,34,19,WHITE,true);
        String[] names={"Mưa đêm","Lửa trại","Gió rừng","Tiếng ồn nâu"};
        for(int i=0;i<4;i++){
            int n=i+1;
            chip(names[i],140+i%2*165,108+i/2*48,155,ambient.mode==n,()->{ambient.play(n);layoutPanel();});
        }
        label("Âm lượng",140,206,120,28,14,MUTED,false);
        SeekBar volume=new SeekBar(getContext());volume.setMax(100);volume.setProgress((int)(ambient.volume*100));
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int n,boolean user){ambient.volume=n/100f;}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
        put(volume,238,203,220,36);
        chip("Tắt nền",140,256,155,false,()->{ambient.stop();layoutPanel();});
        chip("Tập trung",305,256,155,false,()->change(FOCUS,true));
    }
    private static void text(TextView v,String value){
        if(v!=null&&!android.text.TextUtils.equals(v.getText(),value))v.setText(value);
    }
    private void syncText(){
        text(clockView,clock);text(focusView,timer);
        long pos=current();
        if(trackTime!=null){
            text(trackTime,time(pos));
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
        if(!open&&(pill&&playing&&!caption.isEmpty())!=hasCaption){
            rebuild();return;
        }
        text(captionView,caption.isEmpty()&&open?"Lời bài hát  ›":caption);
        if(captionView!=null&&newLine&&!caption.isEmpty()&&motion()){
            captionView.animate().cancel();
            captionView.setAlpha(.52f);captionView.setTranslationY(px(5));
            captionView.animate().alpha(1).translationY(0).setDuration(165).start();
        }
        active=Math.max(0,Math.min(lyrics.lines.size()-1,Math.max(0,sung)+offset));
        if(rows[0]!=null)for(int i=0;i<5;i++){
            int index=active+i-2;
            String line=index>=0&&index<lyrics.lines.size()?lyrics.lines.get(index).text:"";
            if(!android.text.TextUtils.equals(rows[i].getText(),line)){
                text(rows[i],line);rows[i].setContentDescription(line);
                if(Math.abs(previous-active)==1&&previous>=0&&motion()){
                    rows[i].animate().cancel();
                    rows[i].setTranslationY(px(13)*(active-previous));
                    rows[i].animate().translationY(0).setDuration(210).start();
                }
            }
        }
        highlight();
    }
    private final Runnable textTick=new Runnable(){
        public void run(){
            if(dead||!isAttachedToWindow())return;
            if(!paused && playing && isShown())syncText();
            postDelayed(this,playing&&!lyrics.lines.isEmpty()&&(!open||page==LYRICS||page==MUSIC)?33:180);
        }
    };
    @Override protected void onDetachedFromWindow(){clearMini();removeCallbacks(textTick);super.onDetachedFromWindow();}
    private void icon(Canvas c,int index,float x){
        c.save();c.translate(x,24);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.65f);paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(index==page?accent:MUTED);
        switch(index){
            case 1:
                for(int i=-1;i<=1;i++)c.drawLine(-8,i*5,i==1?3:8,i*5,paint);break;
            case 2:
                c.drawCircle(0,1,8,paint);c.drawLine(-3,-10,3,-10,paint);c.drawLine(0,1,3,-3,paint);break;
            case 3:
                c.drawArc(-9,-7,9,5,160,220,false,paint);
                for(int i=-1;i<=1;i++)c.drawLine(i*5,3,i*5,i==0?10:7,paint);break;
            case 4:
                c.drawLine(-10,0,-6,0,paint);c.drawLine(-6,0,-3,-8,paint);c.drawLine(-3,-8,2,8,paint);
                c.drawLine(2,8,5,0,paint);c.drawLine(5,0,10,0,paint);break;
            case 5:
                for(int i=-1;i<=1;i+=2){
                    c.drawCircle(4*i,5*i,3,paint);c.drawLine(-9*i,5*i,i,5*i,paint);
                }break;
            case 6:
                c.drawLine(-5,2,0,-3,paint);c.drawLine(0,-3,5,2,paint);break;
        }
        paint.setStyle(Paint.Style.FILL);c.restore();
    }
    private final Path triangle=new Path();
    private void transport(Canvas c,float x,boolean backwards,boolean skip){
        c.save();c.translate(x,230);if(backwards)c.scale(-1,1);
        paint.setColor(skip?WHITE:accent);
        if(!skip&&playing){
            c.drawRoundRect(-7,-9,-2,9,1,1,paint);c.drawRoundRect(2,-9,7,9,1,1,paint);
        }else{
            triangle.rewind();triangle.moveTo(-7,-9);triangle.lineTo(7,0);triangle.lineTo(-7,9);triangle.close();
            c.drawPath(triangle,paint);
            if(skip)c.drawRect(8,-9,10,9,paint);
        }
        c.restore();
    }
    private void drawCamera(Canvas c,float dt,long now,boolean animate){
        float cx=panelWidth*.5f,amount=opening(now);
        c.save();c.translate(left,0);c.scale(scale,scale);
        halo.lens(c,dock,cx,amount,scene,mini);
        if(mini&&amount>.01f){
            float top=dock.upper+1;
            c.save();
            c.translate(cx,top);
            c.scale(.23f+.77f*amount,amount);
            paint.setColor(0xff0c0e18);
            c.drawRoundRect(-85,0,85,36,18,18,paint);
            halo.border(c,-85,0,170,36,18,true);
            paint.setColor((accent&0xffffff)|0x33000000);
            c.drawCircle(0,18,13.2f+scene.kick,paint);
            c.save();c.translate(0,18);c.scale(.66f,.66f);c.translate(0,-230);
            transport(c,-48,true,true);transport(c,0,false,false);transport(c,48,false,true);
            c.restore();halo.chevron(c,64,18,false);
            pet.draw(c,-79,34,35,animate?dt:0,now,scene,speed/100f);
            c.restore();
        }
        if(motion())halo.sparks(c,now);
        c.restore();
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(dead||paused||getWidth()==0)return;
        long now=SystemClock.uptimeMillis();
        float dt=Math.min(.04f,Math.max(0,(now-lastFrame)/1000f));lastFrame=now;
        long elapsed=SystemClock.elapsedRealtime();
        Rhythm.Frame data=OutputSpectrum.latest;
        boolean animate=motion();
        if(data!=null&&!data.fresh(elapsed))data=null;
        scene.update(data,elapsed,dt,dance?strength/100f:0,animate);
        halo.step(scene,dt,glow,animate);
        if(atCamera()){
            drawCamera(c,dt,now,animate);
            highlight();
            if(isShown()&&(animate||transition>=0)){
                if(!mini&&data==null&&!hasCaption)postInvalidateDelayed(33);
                else postInvalidateOnAnimation();
            }
            return;
        }
        float h=open?panelHeight:46,w=panelWidth,r=open?26:16;
        c.save();c.translate(left,0);c.scale(scale,scale);
        outline.rewind();outline.addRoundRect(0,0,w,h,r,r,Path.Direction.CW);c.clipPath(outline);
        c.drawColor(palette[1]);
        if(open&&page==LYRICS){
            if(wash==null||washColor!=accent){
                washColor=accent;
                wash=new RadialGradient(418,44,330,accent&0xffffff|0x40_000000,0,Shader.TileMode.CLAMP);
            }
            paint.setShader(wash);paint.setColor(WHITE);c.drawRect(0,0,w,h,paint);paint.setShader(null);
            paint.setColor(0x19ffffff);c.drawRect(20,95,w-20,96,paint);
        }
        if(open&&page!=LYRICS&&(page!=MUSIC||title.isEmpty()))sky.draw(c,palette,stars,h);
        scene.sky(c,w,h,stars,!open);
        if(open){
            if(page==MUSIC&&!title.isEmpty()){
                scene.vinyl(c);
                paint.setColor(0xff080b14);c.drawCircle(90,141,75,paint);
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(.65f);paint.setColor(0x38ffffff);
                for(int i=51;i<75;i+=4)c.drawCircle(90,141,i,paint);
                paint.setStyle(Paint.Style.FILL);
                if(playing&&animate)rotation=(rotation+dt*(22+scene.bass*9))%360;
                c.save();c.rotate(rotation,90,141);
                outline.rewind();outline.addCircle(90,141,48,Path.Direction.CW);c.clipPath(outline);
                if(art!=null&&!art.isRecycled()){
                    coverBounds.set(42,93,138,189);paint.setColor(WHITE);
                    paint.setColorFilter(scene.tone);
                    c.drawBitmap(art,null,coverBounds,paint);
                    paint.setColorFilter(null);
                }else{paint.setColor(accent);c.drawCircle(90,141,48,paint);}
                paint.setColor(palette[1]);c.drawCircle(90,141,5,paint);c.restore();
            }
            if(page==MUSIC){
                int center=title.isEmpty()?320:311;
                transport(c,center-69,true,true);transport(c,center,false,false);transport(c,center+69,false,true);
            }
            paint.setColor(0x20ffffff);c.drawRect(12,47,w-12,48,paint);
            for(int i=0;i<6;i++)icon(c,i+1,w-263+i*46);
        }else{
            paint.setColor(data==null?0x70b7c8ff:accent);
            for(int i=0;i<24;i++){
                float bar=1+scene.bars[i]*11,x=173+i*3.1f;
                c.drawRoundRect(x,23-bar,x+2,23+bar,1,1,paint);
            }
            paint.setColor(MUTED);paint.setStrokeWidth(1.6f);
            c.drawLine(261,21,266,26,paint);c.drawLine(266,26,271,21,paint);
        }
        pet.draw(c,open?(page==MUSIC&&!title.isEmpty()?14:0):12,h,open?petSize():52,animate?dt:0,now,scene,speed/100f);
        if(animate)halo.sparks(c,now);
        halo.border(c,0,0,w,h,r,!open);
        c.restore();
        highlight();
        if(animate&&isShown())postInvalidateOnAnimation();
    }
}
