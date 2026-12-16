package com.cinnamley.pawisland;

// Manual integration check using public metadata only. Do not log the response body.
public class LrclibSmoke {
    public static void main(String[] args) throws Exception {
        String json=Lrclib.search("Imagine John Lennon").trim();
        if(!json.startsWith("[")||!json.contains("\"trackName\"")||!json.contains("\"syncedLyrics\""))
            throw new AssertionError("Unexpected response from LRCLIB");
        System.out.println("LRCLIB search returned track and lyric fields");
    }
}
