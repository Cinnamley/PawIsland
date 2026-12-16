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
    private static volatile Map<String,Part> art;
    static synchronized void load(AssetManager assets) throws IOException,JSONException {
        if(art!=null)return;
        try(InputStream in=assets.open("shark.json"); ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int count;
            while((count=in.read(buf))!=-1)out.write(buf,0,count);
            JSONObject root=new JSONObject(out.toString("UTF-8"));
            Map<String,Part> layers=new HashMap<>();
            Iterator<String> keys=root.keys();
            while(keys.hasNext()){
                String k=keys.next();
                layers.put(k,new Part(root.getJSONObject(k)));
            }
            art=layers;
        }
    }
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final PorterDuffXfermode mask=new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP);
    private float t,bass,floor,joy;
    private long happyUntil;
    void pat(long now){happyUntil=now+1450;}
    private void part(Canvas c,String name){
        Part p=art.get(name);
        c.drawBitmap(p.bitmap,null,p.dest,brush);
    }
    private void swivel(Canvas c,String name,float x,float y,float angle){
        c.save();c.rotate(angle,x,y);part(c,name);c.restore();
    }
    private static float sin(float a){return (float)Math.sin(a);}
    void draw(Canvas c,float x,float bottom,float width,float dt,long now,float beat){
        if(art==null)return;
        t+=dt;
        joy+=((now<happyUntil?1:0)-joy)*(1-(float)Math.exp(-dt*12));
        floor+=(beat-floor)*(1-(float)Math.exp(-dt*3));
        bass+=(Math.min(1,Math.max(0,beat-floor)*2.8f)-bass)*(1-(float)Math.exp(-dt*16));
        float breath=sin(t*2.05f), tilt=sin(t*1.23f)*1.5f+joy*5+sin(t*3.5f)*bass*3;
        float lift=breath*6+19*bass-joy*11;
        float flick=sin(t*18)*Math.max(0,sin(t*1.4f)-.86f)*32+joy*6;
        c.save();c.translate(x,bottom-width*966/1056);c.scale(width/1056,width/1056);
        swivel(c,"back_hair",530,380,tilt*.62f);
        c.save();c.scale(1,1-breath*.009f,530,966);
        part(c,"body");swivel(c,"paw_left",324,834,-joy*8);
        swivel(c,"paw_right",729,834,joy*8);c.restore();
        c.translate(sin(t*.91f)*9,lift);c.rotate(tilt,530,695);
        swivel(c,"ear_left",355,460,-flick);swivel(c,"ear_right",665,460,flick*.76f);
        part(c,"face_base");part(c,"mouth");
        float blink=Math.min(1,Math.abs((t+1.2f)%4.1f-2.05f)*10);
        if(joy>.55f || blink<.18f)part(c,"squint_eyes");
        else{
            c.save();c.scale(1,blink,532,539);
            c.saveLayer(338,440,735,610,null);
            part(c,"sclera");brush.setXfermode(mask);
            c.translate(6*sin(t*.85f),3*sin(t*1.23f));part(c,"iris");
            brush.setXfermode(null);c.restore();part(c,"eyelashes");c.restore();
        }
        part(c,"eyebrows");
        swivel(c,"front_hair",530,380,sin(t*1.8f)*.6f);
        swivel(c,"hat",530,400,breath*.45f-tilt*.15f);
        c.restore();
    }
}
