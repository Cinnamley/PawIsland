package com.cinnamley.pawisland;

import java.util.*;
import java.text.Normalizer;
import org.json.*;

// Search variants and ranking follow wallpaper-cin's queryPairs and evalCand.
final class Match {
    final String title,artist,raw;
    final int seconds;
    final boolean synced;
    final double rank;
    final boolean confident;
    Match(String t,String a,int d,String l,boolean timed,double score,boolean ok){
        title=t;artist=a;seconds=d;raw=l;synced=timed;rank=score;confident=ok;
    }
    static String clean(String title){
        return title.replaceAll("(?iu)\\s*[\\[(](?:official\\s+)?(?:music video|audio|video|lyrics?|lyric video|visualizer|mv|hd|4k)[^\\])]*[\\])]","").trim();
    }
    static String artist(String by){
        String a=by.replaceFirst("(?iu)\\s*[-–—]\\s*topic\\s*$","").trim();
        return a.matches("(?iu)release|various artists|unknown artist|youtube music|topic|<unknown>")?"":a;
    }
    static String norm(String value){
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT),Normalizer.Form.NFD)
            .replace("đ","d").replaceAll("\\p{M}+","").replaceAll("[^\\p{L}\\d]","");
    }
    static List<String[]> pairs(String name,String by){
        String title=clean(name),a=artist(by);
        List<String[]> result=new ArrayList<>();
        String[] parts=title.split("\\s+[-–—]\\s+",2);
        if(parts.length==2&&!parts[1].matches("(?iu).*(remix|version|live|remaster|sped up|slowed).*")){
            result.add(new String[]{parts[1],parts[0]});
            result.add(new String[]{parts[0],parts[1]});
        }
        result.add(new String[]{title,a});
        return result;
    }
    static void collect(Map<String,Match> out,String json,String title,String by,long duration) throws JSONException {
        JSONArray all=new JSONArray(json);
        List<String[]> targets=pairs(title,by);
        for(int i=0;i<all.length();i++){
            JSONObject row=all.optJSONObject(i);
            if(row==null)continue;
            String t=row.optString("trackName",""),a=row.optString("artistName","");
            int secs=(int)Math.round(row.optDouble("duration",0));
            String synced=row.isNull("syncedLyrics")?"":row.optString("syncedLyrics");
            boolean timed=synced.contains("[")&&synced.contains(":");
            String raw=timed?synced:row.isNull("plainLyrics")?"":row.optString("plainLyrics");
            if(raw.trim().isEmpty())raw=synced;
            if(raw.trim().isEmpty()||t.isEmpty())continue;
            boolean known=duration>10000&&secs>10;
            double delta=known?Math.abs(duration/1000.-secs):0;
            String song=norm(clean(t)),performer=norm(a);
            for(String[] pair:targets){
                String name=norm(pair[0]),person=norm(pair[1]);
                if(name.isEmpty()||song.isEmpty())continue;
                boolean same=name.equals(song);
                boolean related=same||song.contains(name)||name.contains(song);
                boolean exact=!person.isEmpty()&&!performer.isEmpty()&&
                    (person.equals(performer)||(Math.min(person.length(),performer.length())>=3&&
                    (person.contains(performer)||performer.contains(person))));
                if(!related)continue;
                double score=(same?50:23)+(exact?35:person.isEmpty()?0:-15)
                    +(timed?13:0)+(raw.contains("<0")?3:0)
                    +(known?Math.max(-35,24-delta*3):0);
                boolean ok=(exact&&(same||delta<4)&&delta<=15)||
                    (same&&person.isEmpty()&&known&&delta<=6);
                String k=norm(t)+"|"+performer+"|"+secs;
                Match old=out.get(k);
                if(old==null||score>old.rank)out.put(k,new Match(t,a,secs,raw,timed,score,ok));
            }
        }
    }
    static List<Match> rank(Map<String,Match> options){
        List<Match> list=new ArrayList<>(options.values());
        list.sort((a,b)->Double.compare(b.rank,a.rank));
        return list;
    }
    static Match automatic(List<Match> items){
        if(items.isEmpty()||!items.get(0).confident)return null;
        Match first=items.get(0);
        for(int i=1;i<items.size();i++){
            Match other=items.get(i);
            if(other.confident&&first.rank-other.rank<5&&!norm(first.artist).equals(norm(other.artist)))return null;
        }
        return first;
    }
}
