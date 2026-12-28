package com.cinnamley.pawisland;

import java.util.*;
import java.util.regex.*;

final class Lrc {
    private static final Pattern TAG = Pattern.compile("\\[(\\d{1,3}):([0-5]\\d)(?:[.:,](\\d{1,3}))?\\]");
    private static final Pattern OFFSET = Pattern.compile("(?im)^\\s*\\[offset:([+-]?\\d+)\\]\\s*$");
    private static final Pattern WORD=Pattern.compile("<(\\d{1,3}):([0-5]\\d)(?:[.:,](\\d{1,3}))?>");
    private static final Pattern TOKEN=Pattern.compile("\\S+");
    private static long stamp(Matcher m){
        String f=m.group(3);
        return Integer.parseInt(m.group(1))*60000L+Integer.parseInt(m.group(2))*1000L+
            (f==null?0:Integer.parseInt((f+"000").substring(0,3)));
    }
    static final class Line {
        final long time; final String text;
        final ArrayList<Integer> chars=new ArrayList<>();
        final ArrayList<Long> starts=new ArrayList<>();
        final ArrayList<Long> stops=new ArrayList<>();
        boolean explicit,marked,special;
        long cutoff=-1;
        long end,hideAt;
        Line(long time,String text){this.time=time;this.text=text;}
        // Wallpaper Cin weights longer words, CJK and punctuation when only line times exist.
        void prepare(long next){
            if(text.isEmpty())return;
            if(explicit){
                long last=starts.get(starts.size()-1);
                end=Math.min(next,cutoff>last?cutoff:last+750);
                return;
            }
            chars.clear();starts.clear();stops.clear();
            Matcher words=TOKEN.matcher(text);
            double weight=0;
            while(words.find()){
                String word=words.group();chars.add(words.start());starts.add((long)(weight*100));
                double n=1.15;
                for(int i=0;i<word.length();i++){
                    char ch=word.charAt(i);
                    if(Character.isLetterOrDigit(ch))n+=ch>=0x3040&&ch<=0xd7af?2.1:.92;
                }
                char last=word.charAt(word.length()-1);
                weight+=Math.max(1.8,n)+(".!?…。！？".indexOf(last)>=0?1.6:",;:，".indexOf(last)>=0?.9:0);
            }
            long span=Math.min(Math.round((next-time)*.84),chars.size()*440L+350);
            for(int i=0;i<starts.size();i++)starts.set(i,time+Math.round(starts.get(i)*span/(100*weight)));
            end=time+span;
        }
        float progress(long pos){
            if(starts.isEmpty()||pos<starts.get(0))return 0;
            if(pos>=end)return text.length();
            int i=0;
            while(i+1<starts.size()&&starts.get(i+1)<=pos)i++;
            int from=chars.get(i),to=i+1<chars.size()?chars.get(i+1):text.length();
            long until=i+1<starts.size()?starts.get(i+1):end;
            if(i<stops.size())until=Math.min(until,stops.get(i));
            return from+(to-from)*Math.min(1f,(pos-starts.get(i))/(float)Math.max(1,until-starts.get(i)));
        }
    }
    static boolean hasWords(List<Line> lines){
        for(Line l:lines)if(l.explicit)return true;
        return false;
    }
    static List<Line> parse(String source) {
        long offset=0;
        Matcher om=OFFSET.matcher(source);
        if(om.find())try{offset=Math.max(-60000,Math.min(60000,Long.parseLong(om.group(1))));}
            catch(NumberFormatException ignored){}
        List<Line> lines=new ArrayList<>();
        for(String row:source.split("\\R")){
            Matcher m=TAG.matcher(row);
            String body=m.replaceAll("").trim();
            boolean marked=body.startsWith("★");
            if(marked)body=body.substring(1).trim();
            String lyric=WORD.matcher(body).replaceAll("").trim();
            m.reset();long first=-1;
            while(m.find()){
                long raw=stamp(m);
                if(first<0)first=raw;
                Line line=new Line(Math.max(0,raw+offset),lyric);
                line.marked=marked;
                Matcher words=WORD.matcher(body);
                int removed=0;
                while(words.find()){
                    int at=words.start()-removed;
                    removed+=words.end()-words.start();
                    long start=stamp(words)+offset+raw-first;
                    if(at>=lyric.length()){
                        if(!line.starts.isEmpty()&&start>line.starts.get(line.starts.size()-1))line.cutoff=start;
                        break;
                    }
                    if(!line.starts.isEmpty()&&start<line.starts.get(line.starts.size()-1))break;
                    line.chars.add(at);line.starts.add(start);
                }
                line.explicit=!line.starts.isEmpty()&&line.chars.get(0)==0;
                lines.add(line);
            }
        }
        prepare(lines);
        return lines;
    }

    static void prepare(List<Line> lines){
        lines.sort(Comparator.comparingLong(line->line.time));
        boolean manual=false;
        for(Line line:lines)manual|=line.marked;
        Map<String,Long> last=new HashMap<>();
        long shown=-8000;
        for(Line line:lines){
            String key=line.text.trim().toLowerCase(Locale.ROOT);
            Long previous=last.putIfAbsent(key,line.time);
            line.special=manual?line.marked:previous!=null&&key.length()>=3&&
                line.time-previous>=8000&&line.time-shown>=8000;
            if(line.special)shown=line.time;
        }
        for(int i=0;i<lines.size();i++){
            Line l=lines.get(i);
            long next=i+1<lines.size()?lines.get(i+1).time:Long.MAX_VALUE/4;
            l.prepare(next);
            // Keep the window stable across breaths. Release its touch area in long breaks.
            long hold=l.cutoff>l.time?l.cutoff:Math.max(l.time+5000,l.end+1800);
            l.hideAt=next-hold<3000?next:hold;
        }
    }

    // Announce a line just before the onset, but never advance a word or a silent cue.
    static int displayIndex(List<Line> lines,long position){
        int index=indexAt(lines,position);
        if(index+1<lines.size()){
            Line next=lines.get(index+1);
            if(!next.text.isEmpty()&&next.time-position<=300 &&
                (index<0||lines.get(index).text.isEmpty()||lines.get(index).end<=position))return index+1;
        }
        return index;
    }

    static boolean visible(Line line,long position){
        return !line.text.isEmpty()&&position<line.hideAt;
    }

    static int indexAt(List<Line> lines,long position){
        int lo = 0, hi = lines.size() - 1, best = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (lines.get(mid).time <= position) { best = mid; lo = mid + 1; }
            else hi = mid - 1;
        }
        return best;
    }

    static String active(List<Line> lines,long position){
        int best=indexAt(lines,position);
        return best<0?"":lines.get(best).text;
    }
}
