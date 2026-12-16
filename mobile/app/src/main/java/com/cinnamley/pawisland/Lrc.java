package com.cinnamley.pawisland;

import java.util.*;
import java.util.regex.*;

final class Lrc {
    private static final Pattern TAG = Pattern.compile("\\[(\\d{1,3}):([0-5]\\d)(?:[.:](\\d{1,3}))?\\]");
    private static final Pattern OFFSET = Pattern.compile("(?im)^\\s*\\[offset:([+-]?\\d+)\\]\\s*$");
    static final class Line {
        final long time; final String text;
        Line(long time, String text) { this.time = time; this.text = text; }
    }

    static List<Line> parse(String source) {
        long offset = 0;
        Matcher om = OFFSET.matcher(source);
        if (om.find()) {
            try { offset = Math.max(-60000, Math.min(60000, Long.parseLong(om.group(1)))); }
            catch (NumberFormatException ignored) {}
        }
        List<Line> lines = new ArrayList<>();
        for (String row : source.split("\\R")) {
            Matcher m = TAG.matcher(row);
            String lyric = m.replaceAll("").replaceAll("<\\d{1,3}:[0-5]\\d(?:[.:]\\d{1,3})?>", "").trim();
            m.reset();
            while (m.find()) {
                String fraction = m.group(3);
                long ms = fraction == null ? 0 : Integer.parseInt((fraction + "000").substring(0, 3));
                long time = Integer.parseInt(m.group(1)) * 60000L + Integer.parseInt(m.group(2)) * 1000L + ms;
                lines.add(new Line(Math.max(0, time + offset), lyric));
            }
        }
        lines.sort(Comparator.comparingLong(line -> line.time));
        return lines;
    }

    static String active(List<Line> lines, long position) {
        int lo = 0, hi = lines.size() - 1, best = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (lines.get(mid).time <= position) { best = mid; lo = mid + 1; }
            else hi = mid - 1;
        }
        return best < 0 ? "" : lines.get(best).text;
    }
}
