package com.cinnamley.pawisland;

import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** Use already available analyser levels or an explicitly labelled demo. Never requests projection or audio permissions. */
final class VfxDemo extends View {
    private final SharedPreferences settings;
    private final IslandView preview;
    private final Vfx config=new Vfx();
    private final WaterSurface water=new WaterSurface(),bottom=new WaterSurface();
    private boolean showWords,showWater;
    private final VfxPainter rim=new VfxPainter();
    private final EdgeRenderer[] sides={new EdgeRenderer(),new EdgeRenderer()};
    private final ScreenGlitch tear=new ScreenGlitch();
    private final Bitmap texture=Bitmap.createBitmap(96,480,Bitmap.Config.ARGB_8888);
    private final Rect target=new Rect();
    private boolean expanded;
    private int source=-1;
    private float pan;
    private long last=-1;
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final GlitchMotion motion=new GlitchMotion();
    private final Path mask=new Path();
    private final long start=SystemClock.elapsedRealtime();
    private int focus=-1,gate;
    private boolean animate,charging,trails;
    private float gain,sensitivity;
    private int edge;
    VfxDemo(Context context,IslandView island,int focus){
        super(context);
        // Static local texture makes horizontal offsets visible without screen capture.
        Canvas pattern=new Canvas(texture);
        pattern.drawColor(0xff101727);
        pen.setStrokeWidth(4);
        pen.setColor(0xff34445f);
        for(int y=-100;y<490;y+=28)pattern.drawLine(0,y,96,y+86,pen);
        this.focus=focus;
        preview=island;
        settings=context.getSharedPreferences("island",0);
        setContentDescription("Mô phỏng hiệu ứng trái và phải");
        setOnClickListener(v->{
            expanded=!expanded;
            android.view.ViewGroup.LayoutParams lp=getLayoutParams();
            lp.height=Ui.dp(getContext(),expanded?480:224);
            setLayoutParams(lp);
        });
        motion.configure(config);
        update();
    }
    void update(){
        config.read(settings);
        water.refraction=bottom.refraction=config.refraction;
        showWords=focus<0&&settings.getBoolean("bottomLyrics",true);
        showWater=focus<0&&settings.getBoolean("bottomWater",true);
        if(focus>=0){
            config.flow.on=focus==Vfx.FLOW;config.shatter.on=focus==Vfx.SHATTER;
            config.aura.on=focus==Vfx.AURA;config.shock.on=focus==Vfx.SHOCK;
            config.bands.on=focus==Vfx.BANDS;config.dust.on=focus==Vfx.DUST;
        }
        gate=settings.getInt("glitchThreshold",65);
        gain=settings.getInt("glow",100)*.01f;
        sensitivity=settings.getInt("strength",100)*.01f;
        edge=settings.getInt("edgeWidth",36);
        animate=!settings.getBoolean("reduced",false)&&android.animation.ValueAnimator.areAnimatorsEnabled();
        charging=focus<0&&Vfx.enabled(settings,Vfx.CHARGE);
        trails=focus<0&&settings.getBoolean("trails",true);
        invalidate();
    }
    @Override protected void onDraw(Canvas c){
        drawAt(c,animate?SystemClock.elapsedRealtime():start);
        if(animate&&isShown()&&getWindowVisibility()==VISIBLE)postInvalidateOnAnimation();
    }
    void drawAt(Canvas c,long now){
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        int w=Math.min(dm.widthPixels,dm.heightPixels),h=Math.max(dm.widthPixels,dm.heightPixels);
        float d=dm.density;
        if(w<=0||getHeight()<32*d)return;
        float scale=Math.min(getWidth()/(float)w,(getHeight()-28*d)/h);
        StereoBass.Levels pair=android.os.Build.VERSION.SDK_INT>=29&&StereoService.selected
            &&StereoService.active&&StereoService.contentVisible?StereoService.latest:null;
        Rhythm.Frame mono=OutputSpectrum.latest;
        int mode=pair!=null&&pair.fade(now)>0?2:mono!=null&&mono.fresh(now)?1:0;
        if(mode!=source){motion.reset();source=mode;pan=0;}
        long t=Math.max(0,now-start);
        boolean stereo=mode!=1;
        float balance=0;
        if(mode==2){
            balance=pair.pan()*pair.fade(now);
            motion.update(now,pair.value(now,false),pair.value(now,true),gain*sensitivity,gate);
        }else if(mode==1){
            float light=mono.light(now,sensitivity);
            motion.update(now,light,light,gain,100);
        }else{
            balance=(float)Math.sin(t*.0023);
            float beat=.16f+.84f*(float)Math.exp(-(t%660)/260.);
            motion.update(now,beat*Math.min(1,1-balance),beat*Math.min(1,1+balance),gain*sensitivity,gate);
        }
        pan+=(balance-pan)*(1-(float)Math.exp(-Math.max(0,Math.min(40,now-last))*.016*config.flow.speed));
        last=now;
        int a=preview.primary(),b=preview.secondary();
        pen.setTextSize(12*d);pen.setTextAlign(Paint.Align.CENTER);pen.setColor(0xffcddbea);
        c.drawText(mode==2?"Stereo trực tiếp":mode==1?"Nhạc trực tiếp · Mono":"Nhịp mẫu",
            getWidth()/2f,getHeight()-6*d,pen);
        c.save();c.translate((getWidth()-w*scale)/2,0);c.scale(scale,scale);
        mask.rewind();mask.addRoundRect(0,0,w,h,23*d,23*d,Path.Direction.CW);c.clipPath(mask);
        c.drawColor(0xff101727);
        float direction=mode==2?pair.waterPan():balance;
        float left=mode==2?pair.water(now,false)*sensitivity:mode==1?mono.bass*sensitivity:motion.glow(0);
        float rightLow=mode==2?pair.water(now,true)*sensitivity:mode==1?mono.bass*sensitivity:motion.glow(1);
        int strip=Ui.dp(getContext(),GlitchMotion.edgeWidth(stereo,edge));
        for(int i=0;i<2;i++){
            boolean right=i==1;
            float bass=motion.glow(i);
            float mid=mode==2?pair.band(now,right,1)*gain*sensitivity:mode==1?mono.middle*gain*sensitivity:bass*.85f;
            float air=mode==2?pair.band(now,right,2)*gain*sensitivity:mode==1?mono.high*gain*sensitivity:bass*.68f;
            c.save();c.translate(right?w-strip:0,0);c.clipRect(0,0,strip,h);
            boolean showTear=stereo&&(focus<0||focus==Vfx.SHATTER);
            if(showTear){
                target.set(right?-strip:0,0,right?strip:2*strip,h);
                c.drawBitmap(texture,null,target,null);
            }
            c.saveLayerAlpha(0,0,strip,h,148);
            sides[i].colors(a,b);
            sides[i].draw(c,strip,h,config,now,right,bass,mid,air,balance,stereo,
                mode==0&&charging&&gain>0?(t+1980)%4600/960f:-1,trails,right?rightLow:left,direction);
            if(showTear&&motion.strength(i)>0)tear.preview(c,strip,h,motion,i,texture);
            c.restore();c.restore();
        }
        if(showWater){
            bottom.field.sensitivity=config.waterGain;
            bottom.field.advance(now,Math.max(left,rightLow),0,1,0,1);
            c.save();c.translate(0,h-13*d);
            bottom.draw(c,w,13*d,a,b,(float)Math.sqrt(bottom.field.energy));c.restore();
        }
        if(showWords){
            pen.setColor(0xcc060a10);
            c.drawRoundRect(w/2f-84*d,h-67*d,w/2f+84*d,h-29*d,19*d,19*d,pen);
            pen.setColor(0xffe5fff8);pen.setTextSize(16*d);
            c.drawText("Lời bài hát",w/2f,h-43*d,pen);
        }
        c.translate(w/2f,6*d);c.scale(d,d);
        pen.setColor(0xff010307);
        c.drawRoundRect(-72,0,72,46,16,16,pen);
        rim.aura(c,-72,0,144,46,16,a,b,config,motion.glow(0),motion.glow(1),pan,stereo,now);
        water.field.sensitivity=config.waterGain;
        water.field.advance(now,Math.max(left,rightLow),direction,1,0,1);
        water.island(c,-55,23,110,16,a,b);
        c.restore();
    }
}
