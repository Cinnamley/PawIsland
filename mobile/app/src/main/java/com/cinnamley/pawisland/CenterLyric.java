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
    private final PerimeterGlow perimeter=new PerimeterGlow();
    private final EdgeRenderer[] sides={new EdgeRenderer(),new EdgeRenderer()};
    private final Vfx vfx=new Vfx();
    private final SlashPainter slash=new SlashPainter();
    private final Embers embers=new Embers();
    private final DropPulse drops=new DropPulse();
    private final StageStats stats=new StageStats();
    private boolean v2,detect,depth,exit,hud;
    private final Bitmap fallback=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
    private WallScene scene;
    private Lrc.Line line;
    private SlashCapture source;
    private Bitmap snapshot;
    private long requested;
    private Bitmap coverage;
    private Canvas coverageCanvas;
    private java.nio.ByteBuffer scratch;
    private void sample(int w,int h,long now,boolean letters,float elapsed,boolean stroke){
        if(!source.needsSample(now))return;
        int mw=160,mh=Math.max(8,Math.round(mw*h/(float)w));
        if(coverage==null||coverage.getHeight()!=mh){
            coverage=Bitmap.createBitmap(mw,mh,Bitmap.Config.ALPHA_8);
            coverageCanvas=new Canvas(coverage);
            scratch=java.nio.ByteBuffer.allocate(coverage.getByteCount());
        }
        coverage.eraseColor(Color.TRANSPARENT);
        int save=coverageCanvas.save();
        coverageCanvas.scale(mw/(float)w,mh/(float)h);
        if(stroke)slash.coverage(coverageCanvas);
        if(letters){
            coverageCanvas.translate(0,(h-h/3)*.5f);
            scene.coverage(coverageCanvas,elapsed);
        }
        coverageCanvas.restoreToCount(save);
        scratch.clear();coverage.copyPixelsToBuffer(scratch);
        source.sample(mw,mh,scratch.array().clone(),now);
    }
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
            v2=prefs.getBoolean("slashV2",true);detect=prefs.getBoolean("stageDrop",true);
            depth=prefs.getBoolean("stage3D",true);exit=prefs.getBoolean("stageExit",true);
            hud=prefs.getBoolean("stageHud",false);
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
        source.caption(next,next==null?null:bitmap->{
            if(next==line&&source!=null){
                snapshot=bitmap;
                if(scene!=null)scene.setBackground(bitmap);
                invalidate();
            }
        });
    }
    @Override protected void onDraw(Canvas c){
        if(source==null||source!=StereoService.slash)return;
        int w=getWidth(),h=getHeight();
        if(w<32||h<32)return;
        long now=SystemClock.elapsedRealtime();
        MusicInput music=MusicInput.read(now);
        StereoBass.Levels levels=StereoService.latest;
        float low=levels==null?0:Math.max(levels.value(now,false),levels.value(now,true));
        float mid=levels==null?0:Math.max(levels.band(now,false,1),levels.band(now,true,1));
        float high=levels==null?0:Math.max(levels.band(now,false,2),levels.band(now,true,2));
        float drop=detect?drops.update(now,low,mid,high):0;
        cue(showLyrics?player.spotlight():null);
        float gain=strength*brightness*(1+.65f*drop+.16f*high);
        perimeter.draw(c,w,h,edge,now,player.primary(),player.secondary(),music.lightL*gain,
            music.lightR*gain,music.pan,music.elevation,music.spread);
        for(int i=0;i<2;i++){
            int save=c.save();
            if(i==1)c.translate(w-edge,0);
            c.clipRect(0,0,edge,h);
            float light=Math.min(1,(i==1?music.lightR:music.lightL)*strength*brightness*(1+.65f*drop+.16f*high));
            sides[i].draw(c,edge,h,vfx,now,i==1,light,music.pan,music.stereo,2,trails,
                (i==1?music.right:music.left)*strength);
            c.restoreToCount(save);
        }
        SlashCapture.Frame stroke=source.tick(now,bpm,autoTempo,music.pan,v2);
        if(fire)embers.palette(player.emberPalette(),player.primary(),player.secondary(),now);
        if(fire)embers.draw(c,w,h,now,music.pan,source.current(),drop);
        slash.draw(c,stroke,w,h,now);
        boolean letters=line!=null&&(snapshot!=null||now-requested>=160);
        float elapsed=letters?player.lyricClock()-line.time:0;
        if(letters){
            int stageH=h/3;
            if(scene==null)scene=new WallScene(line,snapshot==null?fallback:snapshot,w,stageH);
            int save=c.save();
            c.translate(0,(h-stageH)*.5f);
            scene.draw(c,elapsed,Math.min(1,music.peak()+drop),depth,exit,drop,source.current(),now);
            c.restoreToCount(save);
        }
        sample(w,h,now,letters,elapsed,stroke!=null);
        dock.drawEmbedded(c,w,h,getRootWindowInsets());
        if(hud){
            TempoTracker.Pulse tempo=StereoService.tempo;
            int rate=autoTempo&&tempo!=null&&tempo.fresh(now)?tempo.bpm():bpm;
            stats.draw(c,w,h,now,rate,source.captureDelay,music.lightL,music.lightR,drop);
        }
        postInvalidateOnAnimation();
    }
}
