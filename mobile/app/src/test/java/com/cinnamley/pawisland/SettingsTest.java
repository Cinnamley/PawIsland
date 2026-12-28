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
    private static View findScroll(View v){
        while(!(v instanceof ScrollView))v=(View)v.getParent();
        return v;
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
            VfxDemo phone=(VfxDemo)find(root,"Mô phỏng hiệu ứng trái và phải");
            assertNotNull(phone);
            int compact=phone.getLayoutParams().height;
            var renderers=VfxDemo.class.getDeclaredField("sides");renderers.setAccessible(true);
            Object before=renderers.get(phone);
            phone.performClick();idle();
            assertTrue(phone.getLayoutParams().height>compact);
            assertSame(before,renderers.get(phone));
            phone.performClick();idle();
            assertEquals(compact,phone.getLayoutParams().height);
            assertSame(before,renderers.get(phone));
            assertNull(find(root,"Thông báo ứng dụng"));
            assertNotNull(find(root,"Audio 3D"));
            assertNotNull(find(root,"Slash · Đảo màu nền"));
            assertNull(StereoService.slash);
            assertNull(find(root,"Glitch 2"));
            assertNull(find(root,"Pixel Shatter"));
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
    @Test public void bloomControlsShareOneFilter()throws Exception{
        var ctl=Robolectric.buildActivity(MainActivity.class).setup();
        try{
            var activity=ctl.get();
            var prefs=activity.getSharedPreferences("island",0);
            View root=activity.findViewById(android.R.id.content);
            tap(root,"Giao diện");tap(root,"Tùy chỉnh Bloom");
            var dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            View panel=dialog.getWindow().getDecorView();
            assertNull(panel.findViewWithTag("slider:"+Vfx.key(Vfx.BLOOM,1)));
            SeekBar width=panel.findViewWithTag("slider:"+Vfx.key(Vfx.BLOOM,2));
            width.setProgress(105);idle();
            capture(panel,"bloom");
            tap(panel,"Bật Bloom");dialog.dismiss();idle();
            Vfx style=new Vfx();style.read(prefs);
            assertFalse(style.bloom.on);
            assertEquals(1.30f,style.bloom.width,.001f);
            tap(root,"Hiệu ứng");
            var switches=new java.util.ArrayList<View>();
            root.findViewsWithText(switches,"Bloom",View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
            Switch toggle=(Switch)switches.stream().filter(v->v instanceof Switch).findFirst().orElseThrow();
            assertFalse(toggle.isChecked());
            toggle.performClick();idle();
            style.read(prefs);assertTrue(style.bloom.on);
            assertEquals(1.30f,style.bloom.width,.001f);
            assertFalse(StereoService.active);
        }finally{ctl.pause().stop().destroy();}
    }
    @Test public void effectsCanBeCombinedAndTuned()throws Exception{
        var ctl=Robolectric.buildActivity(MainActivity.class).setup();
        try{
            var activity=ctl.get();
            var settings=activity.getSharedPreferences("island",0);
            View root=activity.findViewById(android.R.id.content);
            tap(root,"Hiệu ứng");tap(root,"Overdrive");
            assertTrue(Vfx.enabled(settings,Vfx.DUST));assertTrue(Vfx.enabled(settings,Vfx.FLOW));
            capture(root,"vfx-overdrive");
            assertTrue(find(root,"Sát mép").isSelected());
            tap(root,"Giữ lời");assertEquals(1,settings.getInt("dockMode",-1));
            tap(root,"Trên phím");assertEquals(2,settings.getInt("dockMode",-1));
            tap(root,"Sát mép");assertEquals(0,settings.getInt("dockMode",-1));
            View dock=find(root,"Sát mép");
            dock.requestRectangleOnScreen(new Rect(0,-100,dock.getWidth(),dock.getHeight()+600),true);
            capture(root,"bottom-modes");
            View layer=find(root,"Chỉnh Dynamic Aura");
            layer.requestRectangleOnScreen(new Rect(0,0,layer.getWidth(),layer.getHeight()),true);
            ((ScrollView)findScroll(layer)).fullScroll(View.FOCUS_DOWN);idle();
            capture(root,"vfx-layers");
            tap(root,"Chỉnh Dynamic Aura");
            var dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            View panel=dialog.getWindow().getDecorView();
            SeekBar speed=panel.findViewWithTag("slider:"+Vfx.key(Vfx.AURA,1));
            speed.setProgress(90);idle();
            assertEquals(115,settings.getInt(Vfx.key(Vfx.AURA,1),-1));
            capture(panel,"vfx-controls");
            dialog.dismiss();idle();
            assertFalse(find(root,"Overdrive").isSelected());
            tap(root,"Chill");
            assertFalse(Vfx.enabled(settings,Vfx.DUST));assertTrue(Vfx.enabled(settings,Vfx.AURA));
            tap(root,"Album Sync");
            assertFalse(Vfx.enabled(settings,Vfx.ALBUM));
            assertFalse(StereoService.active);
        }finally{ctl.pause().stop().destroy();}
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
