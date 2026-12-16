package com.cinnamley.pawisland;

import android.content.*;
import android.graphics.*;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.view.*;
import android.webkit.*;
import org.json.JSONObject;
import java.io.*;

final class IslandWeb extends WebView {
    private final Media media;
    private final Runnable close;
    private final boolean preview;
    private String lastKey="", lastRaw="", art="";
    private Bitmap lastBitmap;
    private boolean ready;
    private float panelWidth=520, panelHeight=56;
    private final SharedPreferences lyrics;

    IslandWeb(Context c, boolean preview, Runnable close) {
        super(c);
        this.preview=preview;
        this.close=close;
        media=new Media(c);
        lyrics=c.getSharedPreferences("lyrics",Context.MODE_PRIVATE);
        setBackgroundColor(Color.TRANSPARENT);
        setVerticalScrollBarEnabled(false);
        setHorizontalScrollBarEnabled(false);
        getSettings().setJavaScriptEnabled(true);
        getSettings().setTextZoom(100);
        setOverScrollMode(OVER_SCROLL_NEVER);
        getSettings().setDomStorageEnabled(true);
        getSettings().setAllowFileAccess(false);
        getSettings().setAllowContentAccess(false);
        getSettings().setBlockNetworkLoads(true);
        setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req){return true;}
            @Override public void onPageFinished(WebView v,String url){ready=true; refresh();}
        });
        addJavascriptInterface(new Bridge(),"PawAndroid");
        try(InputStream in=c.getAssets().open("index.html"); ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[16384]; int n;
            while((n=in.read(b))!=-1) out.write(b,0,n);
            loadDataWithBaseURL("https://pawisland.invalid/",out.toString("UTF-8"),"text/html","UTF-8",null);
        } catch(IOException error){throw new IllegalStateException("Missing bundled PawIsland UI",error);}
    }

    void refresh(){
        if(!ready)return;
        MediaController c=media.active();
        String key=Media.key(c);
        MediaMetadata m=c==null?null:c.getMetadata();
        PlaybackState state=c==null?null:c.getPlaybackState();
        Bitmap cover=m==null?null:m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if(cover==null && m!=null)cover=m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if(!key.equals(lastKey)||(cover==null)!=(lastBitmap==null)){
            lastBitmap=cover; art="";
            if(cover!=null && !cover.isRecycled()){
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                Bitmap.createScaledBitmap(cover,192,192,true).compress(Bitmap.CompressFormat.JPEG,85,bytes);
                art="data:image/jpeg;base64,"+android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP);
            }
        }
        String raw=!key.isEmpty() && key.equals(lyrics.getString("track",""))?lyrics.getString("raw",""):"";
        try{
            JSONObject song=new JSONObject().put("title",Media.title(c)).put("artist",Media.artist(c))
                .put("duration",m==null?0:m.getLong(MediaMetadata.METADATA_KEY_DURATION)/1000.0)
                .put("position",Media.position(c)/1000.0).put("playing",Media.playing(c))
                .put("rate",state==null?1:state.getPlaybackSpeed()).put("artwork",art)
                .put("seekable",Media.supports(c,PlaybackState.ACTION_SEEK_TO)).put("cpu",0).put("ram",0);
            String update="window.pawSong="+song+";";
            if(!key.equals(lastKey)||!raw.equals(lastRaw)){
                lastRaw=raw; lastKey=key;
                update+="window.pawLrc="+JSONObject.quote(raw)+";window.dispatchEvent(new Event('pawlyrics'));";
            }
            evaluateJavascript(update,null);
        }catch(org.json.JSONException ignored){}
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
        float next=box.scale/density;
        if(next!=webScale){
            webScale=next;
            evaluateJavascript("window.fitIsland?.()",null);
        }
        WindowManager.LayoutParams lp=(WindowManager.LayoutParams)getLayoutParams();
        if(lp.width!=box.width||lp.height!=box.height||lp.x!=box.x+margin.left||lp.y!=box.y+margin.top){
            lp.width=box.width;lp.height=box.height;lp.x=box.x+margin.left;lp.y=box.y+margin.top;
            wm.updateViewLayout(this,lp);
        }
        setAlpha(1f);
    }
    private volatile float webScale=1f;
    final class Bridge {
        @JavascriptInterface public String spectrum(){
            return android.os.SystemClock.elapsedRealtime()-OutputSpectrum.sampled<300?OutputSpectrum.latest:null;
        }
        @JavascriptInterface public boolean preview(){return preview;}
        @JavascriptInterface public float scale(){
            return webScale;
        }
        @JavascriptInterface public void layout(float width,float height,float pill){
            post(()->{panelWidth=Math.max(width+8,pill+16);panelHeight=Math.max(height+8,pill>0?100:0);resize();});
        }
        @JavascriptInterface public void command(String action,double seconds){
            post(()->{
                if("quit".equals(action)){if(close!=null)close.run();return;}
                if("lyrics".equals(action)){
                    if(preview)((MainActivity)getContext()).pickLyrics();
                    else getContext().startActivity(new Intent(getContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                }
                MediaController c=media.active(); if(c==null)return;
                MediaController.TransportControls t=c.getTransportControls();
                switch(action){
                    case "play": Media.toggle(c);break;
                    case "pause_current": if(Media.playing(c))t.pause();break;
                    case "next": t.skipToNext();break;
                    case "prev": t.skipToPrevious();break;
                    case "seek": if(Media.supports(c,PlaybackState.ACTION_SEEK_TO))t.seekTo((long)(seconds*1000));break;
                }
            });
        }
    }
}
