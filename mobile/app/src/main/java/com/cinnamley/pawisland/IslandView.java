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
import java.util.concurrent.atomic.AtomicBoolean;

final class IslandView extends FrameLayout {
    private final boolean preview;
    private final Runnable close;
    private final SharedPreferences settings;
    private final Media media;
    private final Focus focus;
    private final PetView pet=new PetView();
    private final TrackLyrics lyrics;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean reading=new AtomicBoolean();
    private final NightSky sky=new NightSky();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path outline=new Path();
    private final float[] bars=new float[24];
    private final RectF coverBounds=new RectF();
    private static final int WHITE=0xfff7f7ff,MUTED=0xffbfc5d9,CARD=0x19ffffff;
    private static final int MUSIC=0,LYRICS=1,FOCUS=2,SPACE=3,AI=4,STYLE=5,HUB=6;
    private int page,accent,theme,offset,active=-1;
    private boolean open,paused,dead,playing,dance,stars,pill;
    private float panelWidth,panelHeight,scale=1,rate,rotation;
    private long lastFrame,position,duration,anchor;
    private String title="",artist="",key="",clock="",timer="",caption="";
    private MediaController controller;
    private Bitmap art;
    private TextView clockView,focusView,playButton,trackTime,captionView;
    private final TextView[] rows=new TextView[5];
    private final Ambient ambient=new Ambient();
    private int[] palette;
    private int speed,washColor;
    private Shader wash;
    IslandView(Context c,boolean preview,Runnable close){
        super(c);
        this.preview=preview;this.close=close;open=preview;
        settings=c.getSharedPreferences("island",0);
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
        speed=settings.getInt("speed",100);pill=settings.getBoolean("pill",true);
    }
    private void dimensions(){
        panelWidth=open?(page==LYRICS||page==AI||page==SPACE?484:460):294;
        panelHeight=open?(page==LYRICS?332:page==AI||page==SPACE?324:266):showPill()?88:46;
    }
    private boolean showPill(){return pill&&playing&&!lyrics.lines.isEmpty()&&!lyrics.plain;}
    private void change(int target,boolean expand){
        open=expand;page=target;offset=0;choosing=false;rebuild();
        animate().cancel();
        setScaleY(1);
        if(open&&android.animation.ValueAnimator.areAnimatorsEnabled()){
            setPivotY(0);setScaleY(.94f);animate().scaleY(1).setDuration(165).start();
        }
    }
    private void rebuild(){
        if(dead)return;
        dimensions();resize();layoutPanel();
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();post(textTick);post(this::rebuild);}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        super.onSizeChanged(w,h,ow,oh);
        if(preview)post(this::rebuild);
        else post(this::layoutPanel);
    }
    void onPause(){paused=true;ambient.stop();}
    void onResume(){paused=false;invalidate();}
    void destroy(){dead=true;ambient.stop();worker.shutdownNow();lyrics.destroy();}
    void refresh(){
        long sleep=settings.getLong("sleep",0);
        if((!preview||!IslandService.running)&&sleep>0&&System.currentTimeMillis()>=sleep){
            if(Media.playing(controller))controller.getTransportControls().pause();
            settings.edit().remove("sleep").apply();
            if(open&&page==HUB)layoutPanel();
        }
        if(dead||paused||getVisibility()!=VISIBLE||!reading.compareAndSet(false,true))return;
        worker.execute(()->{
            try{
                MediaController mc=media.active();
                String name=Media.title(mc),by=Media.artist(mc),id=Media.key(mc);
                MediaMetadata meta=mc==null?null:mc.getMetadata();
                PlaybackState state=mc==null?null:mc.getPlaybackState();
                long len=meta==null?0:meta.getLong(MediaMetadata.METADATA_KEY_DURATION);
                long pos=Media.position(mc),now=SystemClock.elapsedRealtime();
                boolean running=Media.playing(mc);
                Bitmap cover=meta==null?null:meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if(cover==null&&meta!=null)cover=meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
                final Bitmap bitmap=cover;
                String time=android.text.format.DateFormat.format("HH:mm",System.currentTimeMillis()).toString();
                String remaining=focus.label();
                post(()->{
                    if(dead)return;
                    boolean changed=!id.equals(key)||running!=playing||duration!=len;
                    if(!id.equals(key)){offset=0;choosing=false;choicePage=0;}
                    title=name;artist=by;controller=mc;art=bitmap;key=id;playing=running;
                    duration=len;anchor=now;position=pos;rate=state==null?1:state.getPlaybackSpeed();
                    timer=remaining;clock=time;
                    int oldTheme=theme,oldSpeed=speed;boolean oldPill=pill,oldDance=dance,oldStars=stars;
                    prefs();
                    lyrics.update(key,title,artist,duration);
                    if(changed||theme!=oldTheme||oldPill!=pill||oldSpeed!=speed||oldDance!=dance||oldStars!=stars)rebuild();
                    syncText();
                });
            }catch(RuntimeException e){android.util.Log.w("PawIsland","Media session changed",e);}
            finally{reading.set(false);}
        });
    }
    void lyricsChanged(){offset=0;rebuild();}
    private long current(){
        long pos=position+(playing?(long)((SystemClock.elapsedRealtime()-anchor)*rate):0);
        return Math.max(0,duration>0?Math.min(pos,duration):pos);
    }
    private void seek(long ms){
        if(Media.supports(controller,PlaybackState.ACTION_SEEK_TO)){
            controller.getTransportControls().seekTo(Math.max(0,ms));offset=0;
        }
    }
    static boolean isA56(){
        return android.os.Build.MODEL.toUpperCase(java.util.Locale.ROOT).startsWith("SM-A566");
    }
    void resize(){
        if(getLayoutParams()==null)return;
        float density=getResources().getDisplayMetrics().density;
        if(preview){
            if(getWidth()==0)return;
            ViewGroup.LayoutParams params=getLayoutParams();
            int height=(int)Math.ceil(panelHeight*Math.min(density,getWidth()/520f));
            if(params.height!=height){params.height=height;setLayoutParams(params);}
            return;
        }
        if(!isAttachedToWindow())return;
        WindowManager wm=getContext().getSystemService(WindowManager.class);
        Point space=new Point();
        SharedPreferences settings=getContext().getSharedPreferences("placement",Context.MODE_PRIVATE);
        boolean a56=settings.getBoolean("a56",isA56());
        int extra=Ui.dp(getContext(),settings.getInt("cameraGap",0));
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
            bars,cut,extra,a56?Ui.dp(getContext(),40):0);
        Placement box=new Placement(space.x-margin.left-margin.right,space.y-margin.top-margin.bottom,density,panelWidth,panelHeight,
            settings.getInt("size",100),settings.getInt("x",50),settings.getInt("y",0));
        WindowManager.LayoutParams lp=(WindowManager.LayoutParams)getLayoutParams();
        if(lp.width!=box.width||lp.height!=box.height||lp.x!=box.x+margin.left||lp.y!=box.y+margin.top){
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
        TextView v=new TextView(getContext());
        v.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
        v.setText(s);v.setTextColor(color);v.setSingleLine();v.setIncludeFontPadding(false);
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size*scale);
        v.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        put(v,x,y,w,h);return v;
    }
    private TextView button(String s,String desc,int x,int y,int w,int h,int size,int bg,Runnable task){
        TextView v=label(s,x,y,w,h,size,WHITE,true);v.setGravity(Gravity.CENTER);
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
        if(preview)scale=Math.min(scale,getWidth()/520f);
        left=(getWidth()-px(panelWidth))/2;
        removeAllViews();dragging=false;
        Arrays.fill(rows,null);focusView=playButton=trackTime=captionView=null;
        int w=(int)panelWidth,h=(int)panelHeight;
        if(!open){
            petButton(6,0,62,46);
            clockView=label(clock,72,0,76,46,15,WHITE,true);
            button("","Mở đảo",68,0,w-68,46,15,0,()->change(MUSIC,true));
            if(showPill()){
                captionView=button("","Xem lời bài hát",0,52,w,36,14,0xf0141724,()->change(LYRICS,true));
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
    private void petButton(int x,int y,int w,int h){
        TextView area=button("","Vuốt ve thú cưng",x,y,w,h,14,0,this::pat);
        area.setOnTouchListener((v,event)->{
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_DOWN)
                pet.look(event.getX()/Math.max(1,v.getWidth()),event.getY()/Math.max(1,v.getHeight()),SystemClock.uptimeMillis());
            return false;
        });
    }
    private void pat(){pet.pat(SystemClock.uptimeMillis());invalidate();}
    private int petSize(){return page==LYRICS?54:page==MUSIC?(title.isEmpty()?192:78):128;}
    private void musicPanel(){
        int x=title.isEmpty()?194:177,w=446-x;
        if(!title.isEmpty())button("","Mở lời bài hát",15,55,155,132,16,0,()->change(LYRICS,true));
        label(title.isEmpty()?"PAWISLAND":playing?"Đang phát":"Tạm dừng",x,54,w,20,12,accent,true);
        label(title.isEmpty()?"Chưa có bài hát":title,x,75,w,32,21,WHITE,true);
        label(artist.isEmpty()?"Âm thanh hệ thống":artist,x,107,w,22,14,MUTED,false);
        captionView=button("","Lời bài hát",x,131,w,30,14,0,()->change(LYRICS,true));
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
        long s=Math.max(0,ms)/1000;return s/60+":"+(s%60<10?"0":"")+s%60;
    }
    private boolean choosing;
    private int choicePage;
    private TextView shiftView;
    private final Matrix wipe=new Matrix();
    private LinearGradient tint;
    private void choose(int start){
        choicePage=Math.max(0,start);choosing=true;layoutPanel();
    }
    private void lyricsPanel(){
        label(title.isEmpty()?"Lời bài hát":title,22,51,282,25,16,WHITE,true);
        label(lyrics.message,22,76,280,20,12,accent,false);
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
                String line=m.artist+"  ·  "+m.title;
                int y=102+42*i;
                TextView v=button(line,line,18,y,367,38,14,CARD,()->{choosing=false;lyrics.select(m);});
                v.setPadding(px(10),0,px(8),0);v.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
                label((m.synced?"♫  ":"")+time(m.seconds*1000L),395,y,74,38,14,m.synced?accent:MUTED,true);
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
            rows[i]=button("","Dòng lời",18,99+i*34,448,34,i==2?19:15,0,()->{
                int index=active+row-2;
                if(!lyrics.plain&&index>=0&&index<lyrics.lines.size())seek(lyrics.lines.get(index).time-lyrics.shift);
            });
            rows[i].setTextColor(i==2?WHITE:MUTED);
            rows[i].setAlpha(i==0||i==4?.48f:i==2?1:.8f);
        }
        tint=new LinearGradient(-px(6),0,px(6),0,WHITE,0xff8e96b1,Shader.TileMode.CLAMP);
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
    private String shiftLabel(){return String.format(Locale.ROOT,"%+.1fs",lyrics.shift/1000f);}
    private void adjust(int delta){
        lyrics.nudge(lyrics.shift+delta);text(shiftView,shiftLabel());offset=0;syncText();
    }
    private void highlight(){
        TextView row=rows[2];
        if(row==null||row.getLayout()==null||active<0||active>=lyrics.lines.size()||lyrics.plain||offset!=0)return;
        Lrc.Line line=lyrics.lines.get(active);
        if(line.text.isEmpty()||row.getLayout().getText().length()!=line.text.length())return;
        float progress=line.progress(current()+lyrics.shift);
        int at=(int)progress;
        android.text.Layout layout=row.getLayout();
        float x=layout.getPrimaryHorizontal(at);
        if(at<line.text.length())x+=(layout.getPrimaryHorizontal(at+1)-x)*(progress-at);
        wipe.setTranslate(x,0);tint.setLocalMatrix(wipe);
        row.getPaint().setShader(tint);row.invalidate();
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
    private void stylePanel(){
        label("Giao diện",142,53,160,28,18,WHITE,true);
        String[] names={"Sakura","Mint","Peach","Moon"};
        for(int i=0;i<4;i++){
            int id=i;
            button(names[i],names[i],142+i*77,87,71,34,13,i==theme?0x44ffffff:CARD,()->{
                settings.edit().putInt("theme",id).apply();prefs();rebuild();
            }).setTextColor(NightSky.COLORS[i][0]);
        }
        chip("Sao",142,132,86,stars,()->toggle("stars",stars));
        chip("Lời nổi",236,132,96,pill,()->toggle("pill",pill));
        chip("Theo nhạc",340,132,106,dance,()->toggle("dance",dance));
        label("Tốc độ nhân vật",142,179,256,24,14,MUTED,false);
        for(int i=0;i<3;i++){
            int value=75+i*25;
            chip(value+"%",142+103*i,208,96,speed==value,()->{
                settings.edit().putInt("speed",value).apply();prefs();layoutPanel();
            });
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
            if(!dragging)progress.setProgress(duration>0?(int)Math.min(1000,pos*1000/duration):0);
        }
        pos+=lyrics.shift;
        int previous=active;
        int lo=0,hi=lyrics.lines.size();
        if(!lyrics.plain)while(lo<hi){
            int mid=(lo+hi)>>>1;
            if(lyrics.lines.get(mid).time<=pos)lo=mid+1;else hi=mid;
        }
        caption=lo==0?"":lyrics.lines.get(lo-1).text;
        text(captionView,caption.isEmpty()&&open?"Lời bài hát  ›":caption);
        if(captionView!=null&&!open)captionView.setVisibility(caption.isEmpty()?INVISIBLE:VISIBLE);
        active=Math.max(0,Math.min(lyrics.lines.size()-1,Math.max(0,lo-1)+offset));
        if(rows[0]!=null)for(int i=0;i<5;i++){
            int index=active+i-2;
            String line=index>=0&&index<lyrics.lines.size()?lyrics.lines.get(index).text:"";
            if(!android.text.TextUtils.equals(rows[i].getText(),line)){
                text(rows[i],line);rows[i].setContentDescription(line);
                if(Math.abs(previous-active)==1&&previous>=0&&android.animation.ValueAnimator.areAnimatorsEnabled()){
                    rows[i].animate().cancel();
                    rows[i].setTranslationY(px(13)*(active-previous));
                    rows[i].animate().translationY(0).setDuration(210).start();
                }
            }
            if(offset!=0)rows[i].getPaint().setShader(null);
        }
    }
    private final Runnable textTick=new Runnable(){
        public void run(){
            if(dead||!isAttachedToWindow())return;
            if(!paused && playing && isShown())syncText();
            postDelayed(this,open&&page==LYRICS?55:120);
        }
    };
    @Override protected void onDetachedFromWindow(){removeCallbacks(textTick);super.onDetachedFromWindow();}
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
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(dead||paused||getWidth()==0)return;
        long now=SystemClock.uptimeMillis();
        float dt=Math.min(.04f,Math.max(0,(now-lastFrame)/1000f));lastFrame=now;
        int[] data=SystemClock.elapsedRealtime()-OutputSpectrum.sampled<350?OutputSpectrum.latest:null;
        float low=0;
        for(int i=0;i<24;i++){
            float v=data==null?0:data[i]/100f;
            bars[i]+=(v-bars[i])*(1-(float)Math.exp(-dt*(v>bars[i]?30:9)));
            if(i<5)low=Math.max(low,bars[i]);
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
        if(open){
            if(page!=LYRICS&&(page!=MUSIC||title.isEmpty()))sky.draw(c,palette,stars,h);
            if(page==MUSIC&&!title.isEmpty()){
                paint.setColor(0xff080b14);c.drawCircle(90,141,75,paint);
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(.65f);paint.setColor(0x38ffffff);
                for(int i=51;i<75;i+=4)c.drawCircle(90,141,i,paint);
                paint.setStyle(Paint.Style.FILL);
                if(playing)rotation=(rotation+dt*22)%360;
                c.save();c.rotate(rotation,90,141);
                outline.rewind();outline.addCircle(90,141,48,Path.Direction.CW);c.clipPath(outline);
                if(art!=null&&!art.isRecycled()){
                    coverBounds.set(42,93,138,189);paint.setColor(WHITE);c.drawBitmap(art,null,coverBounds,paint);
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
                float bar=1+bars[i]*11,x=173+i*3.1f;
                c.drawRoundRect(x,23-bar,x+2,23+bar,1,1,paint);
            }
            paint.setColor(MUTED);paint.setStrokeWidth(1.6f);
            c.drawLine(261,21,266,26,paint);c.drawLine(266,26,271,21,paint);
        }
        pet.draw(c,open?(page==MUSIC&&!title.isEmpty()?14:0):12,h,open?petSize():52,dt*speed/100f,now,dance?low:0);
        c.restore();
        highlight();
        if(isShown())postInvalidateOnAnimation();
    }
}
