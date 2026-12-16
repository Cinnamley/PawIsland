package com.cinnamley.pawisland;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import org.json.JSONObject;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;

final class Updates {
    private static final String ROOT="https://github.com/Cinnamley/PawIsland/releases/download/android-auto/";
    private static final String ID="com.cinnamley.pawisland.stable";
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static final java.util.concurrent.Executor worker=Executors.newSingleThreadExecutor();
    private static long next;
    private static boolean busy;
    static boolean available;
    private static String status="";
    private static int announced;
    static boolean enabled(Context c){return ID.equals(c.getPackageName());}
    static String label(){return status.isEmpty()?"Kiểm tra cập nhật":status;}
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("placement",0);}

    static void check(Context context,boolean manual){
        if(!enabled(context)||busy)return;
        Context c=context.getApplicationContext();
        if(!manual&&(!prefs(c).getBoolean("updateCheck",true)||SystemClock.elapsedRealtime()<next))return;
        next=SystemClock.elapsedRealtime()+1800000;
        busy=true;
        status="Đang kiểm tra…";
        worker.execute(()->{
            try{
                PackageManager pm=c.getPackageManager();
                PackageInfo current=pm.getPackageInfo(ID,PackageManager.GET_SIGNATURES);
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                fetch("latest.json",data,16384);
                JSONObject json=new JSONObject(data.toString("UTF-8"));
                int code=json.getInt("code");
                if(code<=current.versionCode){
                    main.post(()->{busy=false;available=false;status="Đã cập nhật · Kiểm tra lại";
                        if(manual)toast(c,"Đang dùng bản mới nhất");});
                    return;
                }
                String digest=json.getString("sha256");
                if(!digest.matches("[a-f0-9]{64}"))throw new IOException();
                File dir=new File(c.getCacheDir(),"updates");
                dir.mkdirs();
                File apk=new File(dir,"PawIsland.apk");
                boolean ready=verified(apk,digest);
                if(!ready&&(manual||(prefs(c).getBoolean("updateWifi",true)&&wifi(c)))){
                    main.post(()->status="Đang tải bản mới…");
                    File part=new File(dir,"incoming.tmp");
                    try(FileOutputStream out=new FileOutputStream(part)){
                        fetch("PawIsland-"+code+".apk",out,128*1024*1024);
                    }
                    if(!verified(part,digest)||!part.renameTo(apk))throw new IOException();
                    ready=true;
                }
                if(ready){
                    PackageInfo file=pm.getPackageArchiveInfo(apk.getPath(),PackageManager.GET_SIGNATURES);
                    if(file==null||!ID.equals(file.packageName)||file.versionCode!=code||
                       current.signatures==null||current.signatures.length==0||
                       !Arrays.equals(current.signatures,file.signatures))throw new IOException();
                }
                boolean cached=ready;
                main.post(()->{
                    busy=false;available=true;
                    status=(cached?"Cài":"Tải")+" PawIsland 0.8."+code;
                    if(manual&&context instanceof Activity a&&!a.isFinishing()&&!a.isDestroyed()){
                        confirm(a,apk);
                    }else if(announced!=code&&prefs(c).getBoolean("updateCheck",true)){
                        announced=code;
                        notifyUpdate(c,status);
                    }
                });
            }catch(Exception failure){
                main.post(()->{busy=false;status="Lỗi cập nhật · Thử lại";
                    if(manual)toast(c,"Không tải hoặc xác minh được bản cập nhật.");});
            }
        });
    }
    private static boolean wifi(Context c){
        ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);
        NetworkCapabilities n=cm.getNetworkCapabilities(cm.getActiveNetwork());
        return n!=null&&n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&!cm.isActiveNetworkMetered();
    }
    private static void fetch(String name,OutputStream out,int limit)throws IOException{
        HttpsURLConnection conn=(HttpsURLConnection)new URL(ROOT+name).openConnection();
        conn.setConnectTimeout(15000);conn.setReadTimeout(30000);conn.setUseCaches(false);
        try{
            if(conn.getResponseCode()!=200)throw new IOException();
            try(InputStream in=conn.getInputStream()){
                byte[] buf=new byte[32768];
                int count,total=0,last=-1,size=conn.getContentLength();
                while((count=in.read(buf))!=-1){
                    total+=count;
                    if(total>limit)throw new IOException();
                    out.write(buf,0,count);
                    if(size>0&&name.endsWith(".apk")){
                        int percent=(int)(100L*total/size);
                        if(last!=percent){last=percent;main.post(()->status="Đang tải · "+percent+"%");}
                    }
                }
            }
        }finally{conn.disconnect();}
    }
    private static boolean verified(File f,String expected)throws Exception{
        if(!f.isFile())return false;
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(f)){
            byte[] buf=new byte[32768];int n;
            while((n=in.read(buf))!=-1)hash.update(buf,0,n);
        }
        StringBuilder hex=new StringBuilder();
        for(byte b:hash.digest())hex.append(String.format("%02x",b&255));
        return expected.equals(hex.toString());
    }
    static Intent intent(Context c){
        return new Intent(c,MainActivity.class).putExtra("update",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }
    private static void notifyUpdate(Context c,String title){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled())return;
        nm.createNotificationChannel(new NotificationChannel("updates","Cập nhật",NotificationManager.IMPORTANCE_DEFAULT));
        nm.notify(22,new Notification.Builder(c,"updates").setSmallIcon(R.drawable.ic_paw)
            .setContentTitle(title).setContentText("Chạm để xem bản cập nhật")
            .setContentIntent(PendingIntent.getActivity(c,22,intent(c),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT))
            .setAutoCancel(true).build());
    }
    private static void confirm(Activity a,File apk){
        boolean allowed=a.getPackageManager().canRequestPackageInstalls();
        new AlertDialog.Builder(a).setTitle(status)
            .setMessage(allowed?"Android sẽ yêu cầu xác nhận cài đặt.":"Cho phép PawIsland cài ứng dụng từ nguồn này rồi quay lại và chọn Cài.")
            .setNegativeButton("Để sau",null)
            .setPositiveButton(allowed?"Cài ngay":"Mở cài đặt",(d,w)->{
                try{
                    if(!allowed)a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+ID)));
                    else a.startActivity(new Intent(Intent.ACTION_VIEW)
                        .setDataAndType(FileProvider.getUriForFile(a,ID+".updates",apk),"application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                }catch(RuntimeException e){toast(a,"Không mở được trình cài đặt.");}
            }).show();
    }
    private static void toast(Context c,String msg){Toast.makeText(c,msg,Toast.LENGTH_LONG).show();}
}
