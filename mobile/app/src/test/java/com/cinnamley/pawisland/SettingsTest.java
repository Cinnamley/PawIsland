package com.cinnamley.pawisland;

import android.content.SharedPreferences;
import android.graphics.*;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowBuild;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsTest {
    private static View find(View root,String s){
        if(root.getVisibility()!=View.VISIBLE||root instanceof IslandView)return null;
        if(s.equals(root.getContentDescription()))return root;
        if(root instanceof TextView t&&t.getText().toString().split("\n")[0].equals(s))return root;
        if(root instanceof ViewGroup group){
            for(int i=0;i<group.getChildCount();i++){
                View child=find(group.getChildAt(i),s);
                if(child!=null)return child;
            }
        }
        return null;
    }
    private static void idle(){Shadows.shadowOf(Looper.getMainLooper()).idleFor(80,TimeUnit.MILLISECONDS);}
    private static void tap(View root,String s){
        View v=find(root,s);assertNotNull(s,v);
        assertTrue(s,v.isClickable());v.performClick();idle();
    }
    private static void capture(View root,String name)throws Exception{
        idle();
        Bitmap frame=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(frame));
        File dir=new File("build/island-previews");dir.mkdirs();
        try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){
            frame.compress(Bitmap.CompressFormat.PNG,100,out);
        }
    }
    @Test public void positionAndLivePreferences()throws Exception{
        ShadowBuild.setModel("SM-A566B");
        var controller=Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a=controller.get();
        try{
            PetView.load(a.getAssets());
            View root=a.findViewById(android.R.id.content);
            SharedPreferences p=a.getSharedPreferences("placement",0),ui=a.getSharedPreferences("island",0);
            var preview=MainActivity.class.getDeclaredField("preview");preview.setAccessible(true);
            var battery=IslandView.class.getDeclaredField("device");battery.setAccessible(true);
            ((DeviceState)battery.get(preview.get(a))).update(82,100,true,true,false);
            capture(root,"position");
            tap(root,"Hiệu ứng");capture(root,"effects");
            assertNull(find(root,"Thông báo ứng dụng"));
            assertNotNull(find(root,"Ngưỡng glitch"));
            tap(root,"Thiết bị");tap(root,"Xem thử thông báo");capture(root,"device");
            assertNull(find(root,"Sóng nhạc"));
            assertNotNull(find(root,"Thông báo mẫu"));
            tap(root,"Tùy chỉnh AOD");
            var dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            View options=dialog.getWindow().getDecorView();
            capture(options,"aod-options");
            assertTrue(find(options,"30 phút").isSelected());
            tap(options,"5 phút");tap(options,"Rất mờ");
            assertEquals(0,ui.getInt("aodTimer",-1));
            assertEquals(0,ui.getInt("aodLight",-1));
            dialog.dismiss();idle();
            tap(root,"Vị trí");
            assertNull(find(root,"Vị trí ngang"));
            tap(root,"Giảm Độ cao vòng sáng");assertEquals(-1,p.getInt("lensTrim",0));
            tap(root,"Tăng Bán kính camera");assertEquals(1,p.getInt("lensSize",0));
            SeekBar delay=root.findViewWithTag("slider:foldSeconds");
            assertEquals(3,delay.getProgress());delay.setProgress(17);
            assertEquals(20,p.getInt("foldSeconds",0));
            tap(root,"Tự thu mini");assertNull(find(root,"Thời gian chờ"));
            tap(root,"Bám camera trước");assertNotNull(find(root,"Vị trí ngang"));
            tap(root,"Đặt lại vị trí và kích thước");assertTrue(OverlayWindow.enabled(p));
            assertTrue(p.getBoolean("autoFold",false));
            assertEquals(6,p.getInt("foldSeconds",0));
            assertEquals(0,p.getInt("lensTrim",2));assertEquals(0,p.getInt("lensSize",2));
            tap(root,"Giao diện");tap(root,"Peach");tap(root,"Nắng");
            capture(root,"appearance");
            tap(root,"Bông");assertEquals(1,ui.getInt("skin",-1));
            capture(root,"skin-layered");
            tap(root,"Cá mập");assertEquals(0,ui.getInt("skin",-1));
            tap(root,"Bông");
            tap(root,"Đối xứng");assertEquals(1,ui.getInt("waveStyle",-1));
            tap(root,"Nét mảnh");assertEquals(2,ui.getInt("waveStyle",-1));
            tap(root,"Dải lụa");assertEquals(0,ui.getInt("waveStyle",-1));
            SeekBar glass=root.findViewWithTag("slider:transparency");
            assertNotNull(glass);assertEquals(40,glass.getProgress());
            glass.setProgress(100);assertEquals(100,ui.getInt("transparency",-1));
            capture(root,"clear");
            glass.setProgress(0);assertEquals(255,Color.alpha(Ui.backing(glass.getProgress())));
            glass.setProgress(75);
            assertEquals(2,ui.getInt("theme",0));assertEquals(2,ui.getInt("filter",0));
            tap(root,"Nhạc & lời");capture(root,"providers");
            assertNotNull(find(root,"Sửa tên để tìm lời"));
            assertNotNull(find(root,"Thư viện LRC"));
            assertFalse(p.getBoolean("lastwave",false));assertFalse(p.getBoolean("lrclib",false));
            tap(root,"Lời nổi");assertFalse(ui.getBoolean("pill",true));
            controller.recreate();idle();
            root=controller.get().findViewById(android.R.id.content);
            assertEquals(1,ui.getInt("skin",-1));
            assertEquals(75,ui.getInt("transparency",-1));
            assertTrue(find(root,"Nhạc & lời").isSelected());assertNotNull(find(root,"Lastwave"));
        }finally{controller.pause().stop().destroy();}
    }
    @Config(qualifiers="w320dp-h680dp-xhdpi")
    @Test public void narrowPhone()throws Exception{
        var controller=Robolectric.buildActivity(MainActivity.class).setup();
        try{
            View root=controller.get().findViewById(android.R.id.content);
            capture(root,"narrow");
            for(String tab:new String[]{"Vị trí","Nhạc & lời","Hiệu ứng","Thiết bị","Giao diện"}){
                tap(root,tab);capture(root,"tab-"+tab);View item=find(root,tab);
                assertTrue(item.getWidth()>0&&item.getHeight()>=Ui.dp(root.getContext(),48));
                assertEquals(1,((TextView)item).getLineCount());
            }
            capture(root,"narrow-colors");
        }finally{controller.pause().stop().destroy();}
    }
}
