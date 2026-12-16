package com.cinnamley.pawisland;

import java.util.*;
import java.text.Normalizer;
import java.util.regex.Pattern;
import org.json.*;

final class Match {
    private static final Pattern STAMP=Pattern.compile("\\[\\d{1,3}:[0-5]\\d(?:[.:,]\\d{1,3})?\\]");
    private static final Pattern WORD=Pattern.compile("<\\d{1,3}:[0-5]\\d(?:[.:,]\\d{1,3})?>");
    final String title,artist,raw;
    final int seconds;
    final boolean synced,words;
    final double rank;
    final boolean confident;
    final List<Lrc.Line> parsed;
    Match(String t,String a,int d,String l,boolean timed,double score,boolean ok){
        this(t,a,d,l,timed,score,ok,null,false);
    }
    private Match(String t,String a,int d,String l,boolean timed,double score,boolean ok,List<Lrc.Line> lines,boolean words){
        title=t;artist=a;seconds=d;raw=l;synced=timed;rank=score;confident=ok;parsed=lines;this.words=words;
    }
    String source(){return parsed==null?"LRCLIB":"Lastwave";}
    String pick(){return artist+"\n"+title+"\n"+seconds+(parsed==null?"":"\nLastwave");}
    static String clean(String title){
        return title.replaceAll("(?iu)\\s*[\\[(](?:official\\s+)?(?:music video|audio|video|lyrics?|lyric video|visualizer|mv|hd|4k)\\b[^\\])]*[\\])]","")
            .replaceFirst("(?iu)\\s*(?:[|•–—-]\\s*)?(?:official\\s+(?:music\\s+)?(?:video|audio|mv|visualizer)|lyrics? video|vietsub|visualizer)\\s*$","").trim();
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
            boolean reversed=!a.isEmpty()&&norm(a).equals(norm(parts[1]));
            result.add(new String[]{parts[reversed?0:1],parts[reversed?1:0]});
            result.add(new String[]{parts[reversed?1:0],parts[reversed?0:1]});
        }
        result.add(new String[]{title,a});
        return result;
    }
    static void collect(Map<String,Match> out,String json,String title,String by,long duration) throws JSONException {
        JSONArray all=new JSONArray(json);
        for(int i=0;i<all.length();i++){
            JSONObject row=all.optJSONObject(i);
            if(row==null)continue;
            String synced=row.isNull("syncedLyrics")?"":row.optString("syncedLyrics");
            boolean timed=STAMP.matcher(synced).find();
            String raw=timed?synced:row.isNull("plainLyrics")?"":row.optString("plainLyrics");
            if(raw.trim().isEmpty())raw=synced;
            if(raw.trim().isEmpty())continue;
            add(out,title,by,duration,row.optString("trackName",""),row.optString("artistName",""),
                row.optDouble("duration",0),raw,timed,null);
        }
    }
    static void add(Map<String,Match> out,String title,String by,long duration,String t,String a,
                    double length,String raw,boolean timed,List<Lrc.Line> lines){
        int secs=(int)Math.round(length);
        boolean known=duration>0&&length>0;
        double delta=known?Math.abs(duration/1000.-length):0;
        boolean words=timed&&(lines==null?WORD.matcher(raw).find():Lrc.hasWords(lines));
        String song=norm(clean(t)),performer=norm(a);
        for(String[] pair:pairs(title,by)){
            String name=norm(pair[0]),person=norm(pair[1]);
            if(name.isEmpty()||song.isEmpty())continue;
            boolean same=name.equals(song);
            if(!same&&!song.contains(name)&&!name.contains(song))continue;
            boolean exact=!person.isEmpty()&&!performer.isEmpty()&&
                (person.equals(performer)||(Math.min(person.length(),performer.length())>=3&&
                (person.contains(performer)||performer.contains(person))));
            // A video intro, remix or different cut must be confirmed before floating its lyrics.
            boolean fits=known&&delta<=5;
            boolean ok=same&&(exact||person.isEmpty()&&fits)&&(!timed||fits);
            double score=(same?50:23)+(exact?35:person.isEmpty()?0:-15)
                +(timed&&fits?14:0)+(words&&fits?9:0)
                +(known?Math.max(-35,24-delta*2):0);
            String k=norm(t)+"|"+performer+"|"+secs+"|"+(lines==null?"lrc":"lw");
            Match old=out.get(k);
            if(old==null||score>old.rank)out.put(k,new Match(t,a,secs,raw,timed,score,ok,lines,words));
        }
    }
    static List<Match> rank(Map<String,Match> options){
        List<Match> list=new ArrayList<>(options.values());
        list.sort(Comparator.comparing((Match m)->!m.confident).thenComparingDouble(m->-m.rank));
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
