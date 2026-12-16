package com.cinnamley.pawisland;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;

final class Lrclib {
    static String search(String query) throws IOException {
        if(query==null || query.trim().isEmpty() || query.length()>512)throw new IOException("Invalid query");
        return fetch("q="+URLEncoder.encode(query,"UTF-8"));
    }
    static String track(String title,String artist) throws IOException {
        return fetch("track_name="+URLEncoder.encode(title,"UTF-8")+
            (artist.isEmpty()?"":"&artist_name="+URLEncoder.encode(artist,"UTF-8")));
    }
    private static String fetch(String params) throws IOException {
        return request("https://lrclib.net/api/search?",params);
    }
    static String request(String endpoint,String params) throws IOException {
        if(params.length()>3500)throw new IOException("Query too long");
        URL url=new URL(endpoint+params);
        HttpsURLConnection connection=(HttpsURLConnection)url.openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(4500);
            connection.setReadTimeout(9000);
            connection.setRequestProperty("Accept","application/json");
            connection.setRequestProperty("User-Agent","PawIsland Android (https://github.com/Cinnamley/PawIsland)");
            if(connection.getResponseCode()!=200)throw new IOException("Lyrics unavailable");
            try(InputStream in=connection.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];
                int n;
                while((n=in.read(buffer))!=-1){
                    if(out.size()+n>2097152)throw new IOException("Response too large");
                    out.write(buffer,0,n);
                }
                return out.toString(StandardCharsets.UTF_8.name());
            }
        }finally{connection.disconnect();}
    }
}
