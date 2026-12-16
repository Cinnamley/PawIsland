package com.cinnamley.pawisland;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;

final class Lrclib {
    static String search(String query) throws IOException {
        if(query==null || query.trim().isEmpty() || query.length()>512)throw new IOException("Invalid query");
        URL url=new URL("https://lrclib.net/api/search?q="+URLEncoder.encode(query,"UTF-8"));
        HttpsURLConnection connection=(HttpsURLConnection)url.openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(4500);
            connection.setReadTimeout(6000);
            connection.setRequestProperty("Accept","application/json");
            connection.setRequestProperty("User-Agent","PawIsland Android (https://github.com/Cinnamley/PawIsland)");
            if(connection.getResponseCode()!=200)throw new IOException("LRCLIB unavailable");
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
