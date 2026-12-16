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
        if(!key.equals(lastKey)||cover!=lastBitmap){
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
    private void resize(){
        if(getLayoutParams()==null)return;
        int max=Math.min(Ui.dp(getContext(),520),getResources().getDisplayMetrics().widthPixels);
        float scale=Math.min(getResources().getDisplayMetrics().density,(preview?getWidth():max)/520f);
        if(scale<=0)return;
        int h=(int)Math.ceil(panelHeight*scale);
        ViewGroup.LayoutParams params=getLayoutParams();
        int w=preview?-1:Math.min(max,(int)Math.ceil(panelWidth*scale));
        if(params.height==h && params.width==w)return;
        params.height=h; params.width=w;
        if(preview)setLayoutParams(params);
        else if(isAttachedToWindow())getContext().getSystemService(WindowManager.class).updateViewLayout(this,params);
    }
    final class Bridge {
        @JavascriptInterface public boolean preview(){return preview;}
        @JavascriptInterface public float scale(){
            return Math.min(1f,getResources().getDisplayMetrics().widthPixels/(520f*getResources().getDisplayMetrics().density));
        }
        @JavascriptInterface public void layout(float width,float height,float pill){
            post(()->{panelWidth=Math.max(width+36,pill+24);panelHeight=Math.max(height+8,pill>0?100:0);resize();});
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
