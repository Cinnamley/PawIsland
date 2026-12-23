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
    private final DockScore score=new DockScore();
    private final VfxPainter rim=new VfxPainter();
    private final EdgeRenderer[] sides={new EdgeRenderer(),new EdgeRenderer()};
    private final ScreenGlitch tear=new ScreenGlitch();
    private final Bitmap texture=Bitmap.createBitmap(96,480,Bitmap.Config.ARGB_8888);

    private boolean expanded;
    private final Point screen=new Point();
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        getContext().getSystemService(android.view.WindowManager.class).getDefaultDisplay().getRealSize(screen);
    }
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
            lp.height=Ui.dp(getContext(),expanded?480:focus<0?268:224);
            setLayoutParams(lp);
        });
        motion.configure(config);
        update();
    }
    void update(){
        config.read(settings);
        water.bloom=bottom.bloom=config.bloom;
        water.chevrons=bottom.chevrons=config.chevrons;
        water.refraction=bottom.refraction=config.refraction;
        showWords=focus<0&&settings.getBoolean("bottomLyrics",true);
        showWater=focus==Vfx.BLOOM||focus<0&&settings.getBoolean("bottomWater",true);
        if(focus==Vfx.BLOOM){
            config.aura.on=true;
        }else if(focus>=0){
            config.bloom.on=false;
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
        int w=Math.min(screen.x,screen.y),h=Math.max(screen.x,screen.y);
        if(w==0){w=Math.min(dm.widthPixels,dm.heightPixels);h=Math.max(dm.widthPixels,dm.heightPixels);}
        float d=dm.density;
        if(w<=0||getHeight()<32*d)return;
        float scale=Math.min(getWidth()/(float)w,(getHeight()-28*d)/h);
        Rhythm.Frame mono=OutputSpectrum.latest;
        // Never switch to synthetic beats mid-song when a real frame arrives late.
        boolean liveStereo=android.os.Build.VERSION.SDK_INT>=29&&StereoService.selected&&StereoService.active;
        int mode=liveStereo?2:mono!=null&&(mono.fresh(now)||source==1&&preview.dockPlaying())?1:0;
        MusicInput input=MusicInput.read(now);
        if(mode!=source){motion.reset();water.field.clear();bottom.field.clear();source=mode;pan=0;}
        long t=Math.max(0,now-start);
        boolean stereo=mode!=1;
        float balance=0,sampleL=0,sampleR=0;
        if(mode!=0){
            balance=input.pan;
            motion.update(now,input.left,input.right,gain*sensitivity,stereo?gate:100);
        }else{
            balance=(float)Math.sin(t*.0023);
            long part=t%1920;
            int k=part>=1560?3:part>=960?2:part>=480?1:0;
            int hit=k==3?1560:k==2?960:k==1?480:0;
            float beat=(k==0?.96f:k==1?.48f:k==2?.81f:.61f)*(float)Math.exp(-(part-hit)/122.);
            sampleL=beat*Math.min(1,1-balance)*sensitivity;
            sampleR=beat*Math.min(1,1+balance)*sensitivity;
            motion.update(now,sampleL,sampleR,gain,gate);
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
        float direction=balance;
        float left=mode!=0?input.left*sensitivity:sampleL;
        float rightLow=mode!=0?input.right*sensitivity:sampleR;
        int strip=Ui.dp(getContext(),GlitchMotion.edgeWidth(stereo,edge));
        for(int i=0;i<2;i++){
            boolean right=i==1;
            float bass=motion.glow(i);
            c.save();c.translate(right?w-strip:0,0);c.clipRect(0,0,strip,h);
            boolean showTear=stereo&&motion.strength(i)>0&&(focus<0||focus==Vfx.SHATTER);
            c.saveLayerAlpha(0,0,strip,h,148);
            sides[i].colors(a,b);
            sides[i].draw(c,strip,h,config,now,right,bass,balance,stereo,
                mode==0&&charging&&gain>0?t/960f:-1,trails,right?rightLow:left);
            if(showTear)tear.preview(c,strip,h,motion,i,texture);
            c.restore();c.restore();
        }
        int nav=DockPlacement.navigation(getRootWindowInsets(),config.dockMode==DockPlacement.ABOVE);
        int base=DockPlacement.previewBottom(config.dockMode,h,nav);
        float baseline=(base-Math.min(Math.round(88*d),DockPlacement.textOffset(config.dockMode,nav,config.lift,d)))/d;
        if(showWords){
            c.save();c.scale(d,d);
            if(preview.dockPlaying())preview.drawScore(c,score,w/d,baseline,now,config);
            else{
                boolean first=t%7200<3600;
                String words=first?"Mưa trên mái hiên":"Ngoài kia đèn vừa lên";
                String next=first?"Ngoài kia đèn vừa lên":"Mưa trên mái hiên";
                score.draw(c,w/d,baseline,now,words,config.following?next:"",null,
                    (t%3600)/3600f*words.length(),config.progress?.42f:-1,a,config.font,config.lift,animate);
            }
            c.restore();
        }
        if(showWater){
            bottom.field.sensitivity=config.waterGain;
            bottom.field.advance(now,Math.max(left,rightLow),0,1,0,1);
            float depth=(config.chevrons?48:11)*d;
            c.save();c.translate(0,base-depth);
            float alpha=Math.min(1,gain*(float)Math.sqrt(bottom.field.energy));
            if(config.chevrons)bottom.drawUpward(c,w,depth,a,b,alpha);
            else bottom.draw(c,w,depth,a,b,alpha);
            c.restore();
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
