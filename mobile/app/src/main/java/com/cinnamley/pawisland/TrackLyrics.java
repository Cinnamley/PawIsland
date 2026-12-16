package com.cinnamley.pawisland;

import android.content.*;
import java.util.*;
import java.text.Normalizer;
import java.util.concurrent.*;
import org.json.*;

final class TrackLyrics {
    private final SharedPreferences local,settings;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final android.util.LruCache<String,String> cache=new android.util.LruCache<>(12);
    private String lastKey="",lastFile="";
    private long lastDuration;
    private boolean lastEnabled;
    private volatile int generation;
    private final IslandView owner;
    List<Lrc.Line> lines=Collections.emptyList();
    String message="Phát nhạc để đồng bộ lời";
    boolean plain;
    TrackLyrics(IslandView view){
        owner=view;
        local=view.getContext().getSharedPreferences("lyrics",0);
        settings=view.getContext().getSharedPreferences("placement",0);
    }
    void retry(){lastKey="";owner.refresh();}
    void destroy(){generation++;worker.shutdownNow();}
    void update(String key,String title,String artist,long duration){
        String file=key.equals(local.getString("track",""))?local.getString("raw",""):"";
        boolean online=settings.getBoolean("lrclib",false);
        if(key.equals(lastKey)&&lastFile.equals(file)&&online==lastEnabled&&lastDuration==duration)return;
        lastKey=key;lastDuration=duration;lastFile=file;lastEnabled=online;
        final int id=++generation;
        lines=Collections.emptyList();plain=false;owner.post(owner::lyricsChanged);
        if(key.isEmpty()){message="Phát nhạc để đồng bộ lời";return;}
        if(file.isEmpty()&&!online){message="Bật LRCLIB trong Nhạc đang phát";return;}
        message=file.isEmpty()?"Đang tìm lời trên LRCLIB…":"Đang mở lời…";
        worker.execute(()->{
            if(id!=generation)return;
            try{
                String raw=file;
                if(raw.isEmpty()){
                    String match=key+"\n"+duration/1000;
                    raw=cache.get(match);
                    if(raw==null){
                        raw=best(Lrclib.search((title+" "+artist).trim()),title,artist,duration);
                        if(raw.isEmpty()&&!artist.isEmpty()&&id==generation)
                            raw=best(Lrclib.search(title),title,artist,duration);
                        if(!raw.isEmpty())cache.put(match,raw);
                    }
                }
                List<Lrc.Line> parsed=Lrc.parse(raw);
                boolean untimed=parsed.isEmpty()&&!raw.isEmpty();
                if(untimed)for(String row:raw.split("\\R"))if(!row.trim().isEmpty())parsed.add(new Lrc.Line(0,row));
                owner.post(()->{
                    if(id!=generation)return;
                    lines=parsed;plain=untimed;
                    message=parsed.isEmpty()?"Chưa tìm thấy lời":file.isEmpty()?"LRCLIB":"LRC trên máy";
                    owner.lyricsChanged();
                });
            }catch(Exception error){
                owner.post(()->{if(id==generation){message="Không kết nối được LRCLIB";owner.lyricsChanged();}});
            }
        });
    }
    private static String normalize(String value){
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT),Normalizer.Form.NFD)
            .replaceAll("\\p{M}+","").replaceAll("[^\\p{L}\\d]","");
    }
    static String best(String json,String title,String artist,long duration) throws JSONException {
        JSONArray songs=new JSONArray(json);
        String name=normalize(title),by=normalize(artist),best="";
        double score=-1;
        for(int i=0;i<songs.length();i++){
            JSONObject item=songs.getJSONObject(i);
            String song=normalize(item.optString("trackName")),person=normalize(item.optString("artistName"));
            if(song.isEmpty()||name.isEmpty()||(!song.contains(name)&&!name.contains(song)))continue;
            boolean exact=!by.isEmpty()&&!person.isEmpty()&&(by.contains(person)||person.contains(by));
            double delta=duration>0?Math.abs(duration/1000.0-item.optDouble("duration",duration/1000.0)):0;
            if(delta>15||(!exact&&!by.isEmpty()&&(!name.equals(song)||delta>3)))continue;
            String synced=item.isNull("syncedLyrics")?"":item.optString("syncedLyrics");
            String raw=synced.isEmpty()&&!item.isNull("plainLyrics")?item.optString("plainLyrics"):synced;
            if(raw.trim().isEmpty())continue;
            double rank=(exact?50:0)+(name.equals(song)?25:10)+(synced.isEmpty()?0:20)-delta;
            if(rank>score){score=rank;best=raw;}
        }
        return best;
    }
}
