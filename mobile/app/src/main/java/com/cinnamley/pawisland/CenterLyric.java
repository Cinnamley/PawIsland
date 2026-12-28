package com.cinnamley.pawisland;

import android.app.KeyguardManager;
import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;

/** One touch-through surface for the whole Slash scene. The dock shares this window to avoid stacking opacity. */
final class CenterLyric extends View {
    private final BottomDock dock;
    private final WindowManager windows;
    private final SharedPreferences prefs;
    private final IslandView player;
    private final EdgeRenderer[] sides={new EdgeRenderer(),new EdgeRenderer()};
    private final Vfx vfx=new Vfx();
    private final SlashPainter slash=new SlashPainter();
    private final Embers embers=new Embers();
    private final Bitmap fallback=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
    private WallScene scene;
    private Lrc.Line line;
    private SlashCapture source;
    private Bitmap snapshot;
    private long requested;
    private int bpm,edge;
    private boolean showLyrics,fire,trails,autoTempo;
    private float strength,brightness;
    CenterLyric(Context context,IslandView player,BottomDock dock){
        super(context);
        windows=context.getSystemService(WindowManager.class);
        prefs=context.getSharedPreferences("island",0);
        this.player=player;this.dock=dock;
        fallback.eraseColor(Color.BLACK);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void sync(SlashCapture next){
        if(next!=null&&(prefs.getBoolean("reduced",false)||!android.animation.ValueAnimator.areAnimatorsEnabled()
            ||getContext().getSystemService(KeyguardManager.class).isKeyguardLocked()))next=null;
        if(next!=null){
            showLyrics=prefs.getBoolean("centerInvert",true);
            fire=prefs.getBoolean("embers",true);
            autoTempo=prefs.getBoolean("autoTempo",true);
            bpm=prefs.getInt("slashBpm",140);
            edge=Ui.dp(getContext(),Vfx.edgeWidth(true,prefs.getInt("edgeWidth",Vfx.DEFAULT_EDGE_DP)));
            trails=prefs.getBoolean("trails",true);
            strength=prefs.getInt("strength",100)*.01f;
            brightness=prefs.getInt("glow",100)*.01f;
            vfx.read(prefs);
            for(EdgeRenderer side:sides)side.colors(player.primary(),player.secondary());
        }
        if(source==next)return;
        if(source!=null){
            source.hide();
            dock.embed(false);
            try{windows.removeViewImmediate(this);}catch(IllegalArgumentException ignored){}
        }
        source=null;line=null;snapshot=null;scene=null;
        if(next==null)return;
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(-1,-1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,PixelFormat.TRANSLUCENT);
        OverlayWindow.fit(lp,true);lp.gravity=Gravity.CENTER;
        lp.alpha=InvertColor.OPACITY;
        dock.embed(true);
        try{windows.addView(this,lp);source=next;dock.sync(true);invalidate();}
        catch(RuntimeException ignored){dock.embed(false);next.hide();}
    }
    private void cue(Lrc.Line next){
        if(line==next)return;
        line=next;scene=null;snapshot=null;requested=SystemClock.elapsedRealtime();
        source.caption(null);
        if(next!=null)source.caption(bitmap->{
            if(next==line&&source!=null){snapshot=bitmap;scene=null;invalidate();}
        });
    }
    @Override protected void onDraw(Canvas c){
        if(source==null||source!=StereoService.slash)return;
        int w=getWidth(),h=getHeight();
        if(w<32||h<32)return;
        long now=SystemClock.elapsedRealtime();
        MusicInput music=MusicInput.read(now);
        cue(showLyrics?player.spotlight():null);
        for(int i=0;i<2;i++){
            int save=c.save();
            if(i==1)c.translate(w-edge,0);
            c.clipRect(0,0,edge,h);
            float light=Math.min(1,(i==1?music.lightR:music.lightL)*strength*brightness);
            sides[i].draw(c,edge,h,vfx,now,i==1,light,music.pan,music.stereo,2,trails,
                (i==1?music.right:music.left)*strength);
            c.restoreToCount(save);
        }
        if(fire)embers.draw(c,w,h,now,music.pan);
        slash.draw(c,source.tick(now,bpm,autoTempo),w,h,now);
        if(line!=null&&(snapshot!=null||now-requested>=160)){
            int stageH=h/3;
            if(scene==null)scene=new WallScene(line,snapshot==null?fallback:snapshot,w,w,stageH);
            int save=c.save();
            c.translate(0,(h-stageH)*.5f);
            scene.draw(c,player.lyricClock()-line.time,music.peak());
            c.restoreToCount(save);
        }
        dock.drawEmbedded(c,w,h,getRootWindowInsets());
        postInvalidateOnAnimation();
    }
}
