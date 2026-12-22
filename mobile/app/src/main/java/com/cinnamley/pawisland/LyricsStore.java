package com.cinnamley.pawisland;

import android.content.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/** One private file per track. Only the short index is read on UI refreshes. */
final class LyricsStore {
    private static final String PREFIX="file:";
    private static final String LEGACY="legacy";
    private static final Object IO=new Object();
    private final SharedPreferences prefs;
    private final File directory;
    LyricsStore(Context c){
        prefs=c.getSharedPreferences("lyrics",Context.MODE_PRIVATE);
        directory=new File(c.getFilesDir(),"lyrics");
    }
    String version(String key){
        if(key.isEmpty())return "";
        String file=prefs.getString(PREFIX+key,"");
        if(!file.isEmpty())return file;
        // 0.6.1 kept one import inline. It remains usable until replaced or removed.
        return key.equals(prefs.getString("track",""))&&prefs.contains("raw")?LEGACY:"";
    }
    List<String> tracks(){
        List<String> keys=new ArrayList<>();
        for(String name:prefs.getAll().keySet())if(name.startsWith(PREFIX))keys.add(name.substring(PREFIX.length()));
        String old=prefs.getString("track","");
        if(LEGACY.equals(version(old)))keys.add(old);
        keys.sort(Comparator.comparing(LyricsStore::label,String.CASE_INSENSITIVE_ORDER));
        return keys;
    }
    static String label(String key){
        String[] part=key.split("\n",-1);
        if(part.length<2)return key;
        String by=part.length>2&&!part[2].isEmpty()?" · "+part[2]:"";
        String album=part.length>3&&!part[3].isEmpty()?" · "+part[3]:"";
        return part[1]+by+album+"\n"+part[0];
    }
    private File file(String version){
        return new File(directory,UUID.fromString(version)+".lrc");
    }
    String read(String key,String expected)throws IOException{
        synchronized(IO){
            if(expected.isEmpty()||!expected.equals(version(key)))throw new IOException("Lời đã thay đổi");
            if(LEGACY.equals(expected))return prefs.getString("raw","");
            return new String(Files.readAllBytes(file(expected).toPath()),StandardCharsets.UTF_8);
        }
    }
    void save(String key,String raw)throws IOException{
        if(key.isEmpty())throw new IOException("Chưa có bài hát");
        synchronized(IO){
            String next=UUID.randomUUID().toString();
            Files.createDirectories(directory.toPath());
            File target=file(next);
            try(FileOutputStream output=new FileOutputStream(target)){
                output.write(raw.getBytes(StandardCharsets.UTF_8));
                output.getFD().sync();
            }catch(IOException error){target.delete();throw error;}
            replace(key,version(key),next);
        }
    }
    boolean remove(String key,String expected)throws IOException{
        synchronized(IO){
            if(expected.isEmpty()||!expected.equals(version(key)))return false;
            replace(key,expected,null);
            return true;
        }
    }
    private void replace(String key,String old,String next)throws IOException{
        SharedPreferences.Editor edit=prefs.edit();
        if(LEGACY.equals(old))edit.remove("track").remove("raw");
        // Commit the new index before retiring the previous file.
        if(!edit.putString(PREFIX+key,next).commit())throw new IOException("Không lưu được mục lời");
        if(!old.isEmpty()&&!LEGACY.equals(old))file(old).delete();
    }
}
