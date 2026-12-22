package com.cinnamley.pawisland;
import java.util.*;
public class LrcTest {
    static void eq(Object expected,Object actual) {
        if (!Objects.equals(expected,actual)) throw new AssertionError(expected+" != "+actual);
    }
    public static void main(String[] args) {
        List<Lrc.Line> lines=Lrc.parse("[ar:Demo]\n[offset:100]\n[00:04.50][00:10.5]Xin chào\n[00:02.010]Một\n[00:06.0]\n[00:77]invalid");
        eq(4,lines.size());
        eq("",Lrc.active(lines,2000));
        eq("Một",Lrc.active(lines,2110));
        eq("Xin chào",Lrc.active(lines,4600));
        eq("",Lrc.active(lines,6100));
        eq("Xin chào",Lrc.active(lines,10600));
        eq("", Lrc.active(Collections.emptyList(), 5000));
        eq(0L,Lrc.parse("[offset:-999999]\n[00:01]A").get(0).time);
        eq("Hello",Lrc.active(Lrc.parse("[00:01]<00:01.2>Hello"),1000));
        Lrc.Line words=Lrc.parse("[00:02]<00:02.1>Xin <00:03.5>chào").get(0);
        eq(true,words.explicit);
        eq("Xin chào",words.text);
        eq(4f,words.progress(3500));
        eq(0f,words.progress(2099));
        Lrc.Line estimate=Lrc.parse("[00:01]Cơn mưa, đêm nay\n[00:04]Sáng").get(0);
        eq(false,estimate.explicit);
        eq(true,estimate.progress(1600)>0&&estimate.progress(1600)<estimate.progress(2200));
        eq((float)estimate.text.length(),estimate.progress(4000));
        System.out.println("LrcTest: line and word timings passed");
    }
}
