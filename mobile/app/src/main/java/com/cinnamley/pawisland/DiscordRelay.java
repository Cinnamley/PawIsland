package com.cinnamley.pawisland;

import android.content.SharedPreferences;
import android.os.SystemClock;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;

final class DiscordRelay {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy=new AtomicBoolean();
    private long next;
    void close(){worker.shutdownNow();}

    void send(SharedPreferences prefs,String pkg,String title,String artist,String line,long pos,long duration){
        long now=SystemClock.elapsedRealtime();
        if(now<next||worker.isShutdown()||!prefs.getBoolean("discordOn",false))return;
        next=now+750;
        String host=prefs.getString("discordHost","").trim();
        String code=prefs.getString("discordCode","").trim();
        String app=prefs.getString("discordApp","").trim();
        if(!app.isEmpty()&&!app.equals(pkg))return;
        if(!host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")||!code.matches("[a-fA-F0-9]{32}"))return;
        if(!busy.compareAndSet(false,true))return;
        worker.execute(()->{
            try(DatagramSocket socket=new DatagramSocket()){
                InetAddress address=InetAddress.getByName(host);
                if(!address.isSiteLocalAddress())return;
                byte[] key=new byte[16];
                for(int i=0;i<16;i++)key[i]=(byte)Integer.parseInt(code.substring(i*2,i*2+2),16);
                JSONObject data=new JSONObject().put("title",title).put("artist",artist)
                    .put("line",prefs.getBoolean("discordWords",false)?line:"")
                    .put("position",pos/1000.0).put("duration",duration/1000.0)
                    .put("sent",System.currentTimeMillis());
                Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"));
                byte[] iv=cipher.getIV();
                if(iv.length!=12)return;
                byte[] body=cipher.doFinal(data.toString().getBytes(StandardCharsets.UTF_8));
                byte[] packet=ByteBuffer.allocate(12+body.length).put(iv).put(body).array();
                if(prefs.getBoolean("discordOn",false)&&!worker.isShutdown())
                    socket.send(new DatagramPacket(packet,packet.length,address,45871));
            }catch(Exception e){
                android.util.Log.w("PawIsland","Discord relay unavailable: "+e.getClass().getSimpleName());
            }finally{busy.set(false);}
        });
    }
}
