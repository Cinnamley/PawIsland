package com.cinnamley.pawisland;

import android.content.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

final class TrackLyrics {
    private final SharedPreferences local,settings;
    private final LyricsStore library;
    private final ExecutorService worker=Executors.newFixedThreadPool(2);
    private static final android.util.LruCache<String,List<Match>> cache=new android.util.LruCache<>(8);
    private String lastKey="",lastFile="",lastPick="",cacheKey="";
    private volatile int generation;
    private long retryAt;
    private int failures;
    private final IslandView owner;
    List<Lrc.Line> lines=Collections.emptyList();
    List<Match> choices=Collections.emptyList();
    String message="Phát nhạc để đồng bộ lời";
    boolean plain,localFile;
    int shift;
    TrackLyrics(IslandView view){
        owner=view;
        library=new LyricsStore(view.getContext());
        local=view.getContext().getSharedPreferences("lyrics",0);
        settings=view.getContext().getSharedPreferences("placement",0);
    }
    void nudge(int ms){
        shift=Math.max(-120000,Math.min(120000,ms));
        local.edit().putInt("shift:"+lastKey,shift).apply();
    }
    static void correct(Context context,String key,String title,String artist){
        if(key.isEmpty())return;
        context.getSharedPreferences("lyrics",0).edit()
            .putString("title:"+key,title).putString("artist:"+key,artist)
            .remove("pick:"+key).apply();
    }
    void retry(){generation++;cache.remove(cacheKey);cacheKey="";owner.refresh();}
    void destroy(){generation++;worker.shutdownNow();}
    void select(Match choice){
        lastPick=choice.pick();
        local.edit().putString("pick:"+lastKey,lastPick).apply();
        int id=++generation;
        worker.execute(()->apply(choice.raw,choice.source(),choice.parsed,id));
    }
    void update(String key,String title,String artist,long duration){
        String file=library.version(key);
        String queryTitle=local.getString("title:"+key,title);
        String queryArtist=local.getString("artist:"+key,artist);
        boolean lrc=settings.getBoolean("lrclib",false),word=settings.getBoolean("lastwave",false);
        String selected=local.getString("pick:"+key,"");
        String lookupKey=key+"\n"+(file.isEmpty()?duration+"|"+lrc+"|"+word+"\n"+queryTitle+"\n"+queryArtist:"local");
        // Adjustment can be made by either the preview or the overlay.
        shift=local.getInt("shift:"+key,0);
        if(lastPick.equals(selected)&&cacheKey.equals(lookupKey)&&lastFile.equals(file)){
            if(retryAt==0||android.os.SystemClock.elapsedRealtime()<retryAt)return;
        }else failures=0;
        retryAt=0;
        localFile=!file.isEmpty();
        lastPick=selected;lastKey=key;lastFile=file;cacheKey=lookupKey;
        int id=++generation;
        choices=Collections.emptyList();lines=Collections.emptyList();plain=false;owner.post(owner::lyricsChanged);
        if(key.isEmpty()){message="Phát nhạc để đồng bộ lời";return;}
        if(!file.isEmpty()){
            message="Đang mở lời…";
            worker.execute(()->{
                try{apply(library.read(key,file),"LRC trên máy",null,id);}
                catch(java.io.IOException e){notice(id,"Lỗi tệp · Nạp lại hoặc gỡ trong Nhạc & lời");}
            });
            return;
        }
        if(!lrc&&!word){message="Bật nguồn lời trong Nhạc & lời";return;}
        message="Đang tìm lời đồng bộ…";
        List<Match> existing=cache.get(lookupKey);
        Lookup search=new Lookup(id,lookupKey,selected,lrc&&word?2:1);
        if(existing!=null){
            worker.execute(()->search.publish(existing,true));
            return;
        }
        if(word)worker.execute(()->search.words(queryTitle,queryArtist,duration));
        if(lrc)worker.execute(()->search.lrclib(queryTitle,queryArtist,duration));
    }
    // Independent requests let the first usable result appear without waiting on
    // another provider. A manual choice or track change invalidates both jobs.
    private final class Lookup {
        final int id;
        final String key,saved;
        final Map<String,Match> all=new LinkedHashMap<>();
        int pending;
        boolean success;
        Lookup(int id,String key,String saved,int pending){
            this.id=id;this.key=key;this.saved=saved;this.pending=pending;
        }
        void words(String title,String by,long duration){
            if(id!=generation||!settings.getBoolean("lastwave",false))return;
            Map<String,Match> pool=new LinkedHashMap<>();
            String[] pair=Match.pairs(title,by).get(0);
            boolean ok=false;
            try{
                Lastwave.collect(pool,Lastwave.fetch(pair[0],pair[1],duration),title,by,duration);
                ok=true;
            }catch(Exception ignored){}
            finish(pool,ok);
        }
        void lrclib(String title,String by,long duration){
            if(id!=generation)return;
            Map<String,Match> pool=new LinkedHashMap<>();
            List<String[]> variants=Match.pairs(title,by);
            String clean=Match.clean(title);
            if(!Match.artist(by).isEmpty())variants.add(new String[]{clean,""});
            boolean ok=false;
            for(int i=0;i<=variants.size();i++){
                if(id!=generation||!settings.getBoolean("lrclib",false))return;
                try{
                    String[] pair=i<variants.size()?variants.get(i):null;
                    String json=pair==null?Lrclib.search(clean):Lrclib.track(pair[0],pair[1]);
                    Match.collect(pool,json,title,by,duration);
                    ok=true;
                    Match good=Match.automatic(Match.rank(pool));
                    if(good!=null&&good.synced&&!Match.artist(by).isEmpty()
                        &&(saved.isEmpty()||saved.endsWith("\nLastwave")||pool.values().stream().anyMatch(m->m.pick().equals(saved))))break;
                }catch(Exception ignored){}
            }
            finish(pool,ok);
        }
        synchronized void finish(Map<String,Match> found,boolean ok){
            if(id!=generation)return;
            all.putAll(found);success|=ok;
            boolean done=--pending==0;
            if(done&&!success){
                // Retry only failed requests. A successful empty result waits for user input.
                owner.post(()->{
                    if(id!=generation)return;
                    if(failures<2){
                        long seconds=failures++==0?15:45;
                        retryAt=android.os.SystemClock.elapsedRealtime()+seconds*1000;
                        message="Mất kết nối · Thử lại sau "+seconds+" giây";
                    }else message="Không kết nối được nguồn lời";
                    owner.lyricsChanged();
                });
                return;
            }
            List<Match> result=Match.rank(all);
            if(done&&!result.isEmpty())cache.put(key,result);
            publish(result,done);
        }
        void publish(List<Match> result,boolean done){
            if(id!=generation)return;
            Match best=Match.automatic(result);
            for(Match row:result)if(saved.equals(row.pick()))best=row;
            if(!done&&(best==null||!best.synced||!saved.isEmpty()&&!best.pick().equals(saved)))return;
            owner.post(()->{if(id==generation)choices=result;});
            if(best==null){
                notice(id,result.isEmpty()?"Chưa tìm thấy lời":"Chọn đúng bản thu");
                return;
            }
            apply(best.raw,best.source(),best.parsed,id);
        }
    }
    private void notice(int id,String text){
        owner.post(()->{if(id==generation){lines=Collections.emptyList();message=text;owner.lyricsChanged();}});
    }
    private void apply(String raw,String source,List<Lrc.Line> ready,int id){
        if(id!=generation)return;
        List<Lrc.Line> parsed=ready==null?Lrc.parse(raw):ready;
        boolean untimed=parsed.isEmpty();
        if(untimed)for(String row:raw.split("\\R"))if(!row.trim().isEmpty())parsed.add(new Lrc.Line(0,row));
        String status=source+(untimed?" · Chữ":Lrc.hasWords(parsed)?" · Từng từ":" · Theo dòng");
        owner.post(()->{
            if(id!=generation)return;
            lines=parsed;plain=untimed;message=status;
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
