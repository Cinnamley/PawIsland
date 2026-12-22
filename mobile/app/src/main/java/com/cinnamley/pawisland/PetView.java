package com.cinnamley.pawisland;

import android.content.res.AssetManager;
import android.graphics.*;
import android.util.Base64;
import java.io.*;
import java.util.*;
import org.json.*;

// All coordinates and pivots are in the desktop rig's 1056 x 966 space.
final class PetView {
    private static final class Part {
        final Bitmap bitmap;
        final RectF dest;
        Part(JSONObject o) throws JSONException {
            String uri=o.getString("src");
            byte[] bytes=Base64.decode(uri.substring(uri.indexOf(',')+1),Base64.DEFAULT);
            BitmapFactory.Options options=new BitmapFactory.Options();
            options.inSampleSize=2;
            bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
            if(bitmap==null)throw new IllegalArgumentException("Invalid pet layer");
            int x=o.getInt("x"),y=o.getInt("y");
            dest=new RectF(x,y,x+o.getInt("w"),y+o.getInt("h"));
        }
    }
    private static volatile Map<String,Part> original,layered;
    private Map<String,Part> art;
    boolean useLayered;
    static synchronized void load(AssetManager assets) throws IOException,JSONException {
        if(original==null)original=read(assets,"shark.json");
        if(layered==null)layered=read(assets,"layered.json");
    }
    private static Map<String,Part> read(AssetManager assets,String file) throws IOException,JSONException {
        try(InputStream in=assets.open(file); ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int count;
            while((count=in.read(buf))!=-1)out.write(buf,0,count);
            JSONObject root=new JSONObject(out.toString("UTF-8"));
            Map<String,Part> layers=new HashMap<>();
            Iterator<String> keys=root.keys();
            while(keys.hasNext()){
                String k=keys.next();
                layers.put(k,new Part(root.getJSONObject(k)));
            }
            return layers;
        }
    }
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final PorterDuffXfermode mask=new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP);
    private float t,joy;
    // The eyes lead the head. Hair and hood follow separate damped springs.
    private static final class Spring {
        float x,v;
        float step(float target,float k,float drag,float dt){
            for(int i=0;i<4;i++){
                v+=((target-x)*k-v*drag)*dt*.25f;
                x+=v*dt*.25f;
            }
            return x;
        }
    }
    private final Spring gazeX=new Spring(),gazeY=new Spring(),head=new Spring(),
        nod=new Spring(),hair=new Spring(),hood=new Spring(),leftEar=new Spring(),rightEar=new Spring(),bounce=new Spring(),sway=new Spring();
    private long happyUntil,followUntil;
    private float aimX,aimY,lastAim,stroke,blinkAt=2.1f,glanceAt=1.4f,restX,restY;
    private final Random random=new Random();
    void look(float x,float y,long now){
        aimX=Math.max(-1,Math.min(1,x*2-1));
        aimY=Math.max(-1,Math.min(1,y*2-1));
        if(now<followUntil)stroke=Math.min(1,stroke+Math.abs(aimX-lastAim)*.55f);
        if(stroke>.45f)happyUntil=now+700;
        lastAim=aimX;followUntil=now+720;
    }
    void pat(long now){happyUntil=now+1450;}
    private void part(Canvas c,String name){
        Part p=art.get(name);
        c.drawBitmap(p.bitmap,null,p.dest,brush);
    }
    private void swivel(Canvas c,String name,float x,float y,float angle){
        c.save();c.rotate(angle,x,y);part(c,name);c.restore();
    }
    private static float sin(float a){return (float)Math.sin(a);}
    void draw(Canvas c,float x,float bottom,float width,float dt,long now,SoundScene sound,float speed){
        art=useLayered&&layered!=null?layered:original;
        if(art==null)return;
        brush.setColorFilter(sound.tone);
        t+=dt*speed;
        joy+=((now<happyUntil?1:0)-joy)*(1-(float)Math.exp(-dt*12));
        float beat=bounce.step(sound.dance?sound.kick*42+sound.bass*11:0,310,21,dt);
        float rock=sway.step(sound.dance?sound.side*sound.kick*6.5f:0,175,14,dt);
        if(t>=glanceAt){
            restX=random.nextFloat()-.5f;restY=(random.nextFloat()-.5f)*.6f;
            glanceAt=t+1.8f+random.nextFloat()*2.2f;
        }
        float gx=gazeX.step(now<followUntil?aimX:restX,185,16,dt);
        float gy=gazeY.step(now<followUntil?aimY:restY,185,16,dt);
        float breath=sin(t*2.05f);
        float tilt=head.step(sin(t*1.23f)*1.5f+joy*5+gx*6+rock,80,9.6f,dt);
        float trailing=hair.step(-tilt*.48f-head.v*.06f,52,6.6f,dt);
        float lag=hood.step(-head.v*.045f+breath*.45f,112,9.4f,dt);
        stroke*=(float)Math.exp(-dt*3.5f);
        float lift=nod.step(breath*6+beat-joy*22+gy*15,95,11,dt);
        float flick=sin(t*18)*Math.max(0,sin(t*1.4f)-.86f)*32+joy*6+(sound.dance?sound.air*5+sound.kick*12:0);
        c.save();c.translate(x,bottom-width*966/1056);c.scale(width/1056,width/1056);
        swivel(c,"back_hair",530,380,tilt*.62f+trailing);
        c.save();c.scale(1,1-breath*.009f+beat*.0005f,530,966);
        part(c,"body");swivel(c,"paw_left",324,834,-joy*8-Math.max(0,rock)*2);
        swivel(c,"paw_right",729,834,joy*8+Math.max(0,-rock)*2);c.restore();
        c.translate(sin(t*.91f)*9+gx*17,lift);c.rotate(tilt,530,695);
        swivel(c,"ear_left",355,460,leftEar.step(-flick-18*stroke,162,10.2f,dt));swivel(c,"ear_right",665,460,rightEar.step(flick*.76f+12*stroke,146,9.6f,dt));
        part(c,"face_base");
        c.save();c.scale(1,1+(sound.dance?sound.voice*.12f:0),530,630);part(c,"mouth");c.restore();
        if(t>blinkAt+.14f)blinkAt=t+2.5f+random.nextFloat()*3.4f;
        float blink=Math.min(1,Math.abs(t-blinkAt)*9);
        if(joy>.55f || blink<.18f)part(c,"squint_eyes");
        else{
            c.save();c.scale(1,blink,532,539);
            c.saveLayer(338,440,735,610,null);
            part(c,"sclera");brush.setXfermode(mask);
            c.translate(gx*18+2*sin(t*.85f),gy*11+2*sin(t*1.23f));part(c,"iris");
            brush.setXfermode(null);c.restore();part(c,"eyelashes");c.restore();
        }
        part(c,"eyebrows");
        swivel(c,"front_hair",530,380,sin(t*1.8f)*.6f+trailing*.65f);
        swivel(c,"hat",530,400,lag);
        c.restore();
    }
}
