package com.cinnamley.pawisland;

import org.json.*;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.*;

/** An optional word-timed source, independent from LRCLIB. */
final class Lastwave {
    static String fetch(String song,String artist,long duration) throws IOException {
        String params="title="+URLEncoder.encode(song,"UTF-8")+"&artist="+URLEncoder.encode(artist,"UTF-8");
        if(duration>0)params+="&duration="+Math.round(duration/1000.);
        return Lrclib.request("https://clashgram.org/v1/lyrics?",params);
    }

    static void collect(Map<String,Match> out,String json,String title,String artist,long duration) throws JSONException {
        JSONObject response=new JSONObject(json);
        JSONArray rows=response.optJSONArray("lines");
        if(rows==null)return;
        List<Lrc.Line> lines=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);
            if(row==null||row.optBoolean("isBg")||row.isNull("text"))continue;
            long start=row.optLong("start",-1),end=row.optLong("end",-1);
            if(start<0||start>86400000L)continue;
            Lrc.Line line=new Lrc.Line(start,row.optString("text").trim());
            if(end>start)line.cutoff=end;
            readWords(line,row.optJSONArray("words"));
            lines.add(line);
        }
        if(lines.isEmpty())return;
        Lrc.prepare(lines);
        Match.add(out,title,artist,duration,response.optString("title",""),response.optString("artist",""),
            response.optLong("durationMs")/1000.,"",true,lines);
    }

    // Preserve spacing and punctuation in the source line. A malformed word set
    // falls back to the line clock as a unit, never a partially aligned highlight.
    private static void readWords(Lrc.Line line,JSONArray words){
        if(words==null||words.length()==0)return;
        int cursor=0;
        long last=-1;
        for(int i=0;i<words.length();i++){
            JSONObject word=words.optJSONObject(i);
            if(word==null||word.isNull("text"))return;
            String text=word.optString("text").trim();
            if(text.isEmpty())continue;
            long start=word.optLong("start",-1),end=word.optLong("end",-1);
            int at=line.text.indexOf(text,cursor);
            if(at<0||start<line.time||start<last||end<=start||end>86400000L
                ||(line.cutoff>0&&start>=line.cutoff))return;
            if(containsLetters(line.text,cursor,at))return;
            line.chars.add(at);line.starts.add(start);line.stops.add(end);
            cursor=at+text.length();last=start;
        }
        if(line.chars.isEmpty()||containsLetters(line.text,cursor,line.text.length()))return;
        line.explicit=true;
        if(line.cutoff<0)line.cutoff=line.stops.get(line.stops.size()-1);
    }
    private static boolean containsLetters(String s,int from,int to){
        for(int i=from;i<to;i++)if(Character.isLetterOrDigit(s.charAt(i)))return true;
        return false;
    }
}
