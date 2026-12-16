package com.cinnamley.pawisland;

import android.content.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

final class TrackLyrics {
    private final SharedPreferences local,settings;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final android.util.LruCache<String,List<Match>> cache=new android.util.LruCache<>(8);
    private String lastKey="",lastFile="",lastPick="";
    private long lastDuration;
    private boolean lastEnabled;
    private volatile int generation;
    private final IslandView owner;
    List<Lrc.Line> lines=Collections.emptyList();
    List<Match> choices=Collections.emptyList();
    String message="Phát nhạc để đồng bộ lời";
    boolean plain,localFile;
    int shift;
    TrackLyrics(IslandView view){
        owner=view;
        local=view.getContext().getSharedPreferences("lyrics",0);
        settings=view.getContext().getSharedPreferences("placement",0);
    }
    void nudge(int ms){
        shift=Math.max(-10000,Math.min(10000,ms));
        local.edit().putInt("shift:"+lastKey,shift).apply();
    }
    void retry(){cache.remove(lastKey+"\n"+lastDuration);lastKey="";owner.refresh();}
    void destroy(){generation++;worker.shutdownNow();}
    void select(Match choice){
        lastPick=choice.artist+"\n"+choice.title+"\n"+choice.seconds;
        local.edit().putString("pick:"+lastKey,lastPick).apply();
        int id=++generation;
        worker.execute(()->apply(choice.raw,choice.artist,id));
    }
    void update(String key,String title,String artist,long duration){
        String file=key.equals(local.getString("track",""))?local.getString("raw",""):"";
        boolean online=settings.getBoolean("lrclib",false);
        String selected=local.getString("pick:"+key,"");
        if(lastPick.equals(selected)&&key.equals(lastKey)&&lastFile.equals(file)&&online==lastEnabled&&lastDuration==duration)return;
        localFile=!file.isEmpty();
        lastPick=selected;lastKey=key;lastDuration=duration;lastFile=file;lastEnabled=online;
        shift=local.getInt("shift:"+key,0);
        int id=++generation;
        choices=Collections.emptyList();lines=Collections.emptyList();plain=false;owner.post(owner::lyricsChanged);
        if(key.isEmpty()){message="Phát nhạc để đồng bộ lời";return;}
        if(!file.isEmpty()){
            message="Đang mở lời…";worker.execute(()->apply(file,"LRC trên máy",id));return;
        }
        if(!online){message="Bật LRCLIB trong Nhạc đang phát";return;}
        message="Đang tìm lời trên LRCLIB…";
        worker.execute(()->lookup(id,key,title,artist,duration));
    }
    private void lookup(int id,String key,String title,String by,long duration){
        if(id!=generation)return;
        String cacheKey=key+"\n"+duration;
        List<Match> found=cache.get(cacheKey);
        if(found==null){
            Map<String,Match> pool=new LinkedHashMap<>();
            List<String[]> variants=Match.pairs(title,by);
            String clean=Match.clean(title);
            if(!Match.artist(by).isEmpty())variants.add(new String[]{clean,""});
            boolean success=false;
            for(int i=0;i<=variants.size();i++){
                if(id!=generation)return;
                try{
                    String[] pair=i<variants.size()?variants.get(i):null;
                    String json=pair==null?Lrclib.search(clean):Lrclib.track(pair[0],pair[1]);
                    Match.collect(pool,json,title,by,duration);
                    success=true;
                    Match good=Match.automatic(Match.rank(pool));
                    if(good!=null&&good.synced&&!Match.artist(by).isEmpty())break;
                }catch(Exception ignored){}
            }
            if(!success){notice(id,"Không kết nối được LRCLIB");return;}
            found=Match.rank(pool);
            if(!found.isEmpty())cache.put(cacheKey,found);
        }
        final List<Match> result=found;
        owner.post(()->{if(id==generation)choices=result;});
        Match best=Match.automatic(found);
        String saved=local.getString("pick:"+key,"");
        for(Match row:found)if(saved.equals(row.artist+"\n"+row.title+"\n"+row.seconds))best=row;
        if(best==null){notice(id,found.isEmpty()?"Chưa tìm thấy lời":"Chọn đúng bản thu");return;}
        apply(best.raw,best.artist,id);
    }
    private void notice(int id,String text){
        owner.post(()->{if(id==generation){message=text;owner.lyricsChanged();}});
    }
    private void apply(String raw,String source,int id){
        if(id!=generation)return;
        List<Lrc.Line> parsed=Lrc.parse(raw);
        boolean untimed=parsed.isEmpty();
        if(untimed)for(String row:raw.split("\\R"))if(!row.trim().isEmpty())parsed.add(new Lrc.Line(0,row));
        owner.post(()->{
            if(id!=generation)return;
            lines=parsed;plain=untimed;
            message=source+(plain?" · Chữ":Lrc.hasWords(parsed)?" · Từng từ":" · Theo dòng");
            owner.lyricsChanged();
        });
    }
    static String best(String json,String title,String artist,long duration)throws JSONException{
        Map<String,Match> pool=new HashMap<>();
        Match.collect(pool,json,title,artist,duration);
        Match best=Match.automatic(Match.rank(pool));
        return best==null?"":best.raw;
    }
}
