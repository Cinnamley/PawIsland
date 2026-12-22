package com.cinnamley.pawisland;

import android.graphics.*;
import android.os.Looper;
import android.view.*;
import java.io.*;
import java.util.Calendar;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AodTest {
    private static AodView face(AodActivity a){
        return (AodView)((ViewGroup)a.findViewById(android.R.id.content)).getChildAt(0);
    }
    private static Bitmap render(AodView v,String name)throws IOException{
        Bitmap b=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        assertEquals(Color.BLACK,b.getPixel(0,0));
        File dir=new File("build/island-previews");dir.mkdirs();
        try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){
            b.compress(Bitmap.CompressFormat.PNG,100,out);
        }
        return b;
    }
    @Test public void manualClockAndTapToExit()throws Exception{
        var ctl=Robolectric.buildActivity(AodActivity.class).setup();
        AodActivity a=ctl.get();
        try{
            PetView.load(a.getAssets());
            AodView v=face(a);
            assertTrue(IslandService.ambientActive());
            var params=a.getWindow().getAttributes();
            assertTrue((params.flags&WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)!=0);
            assertEquals(.07f,params.screenBrightness,.001f);
            var field=AodView.class.getDeclaredField("battery");field.setAccessible(true);
            ((DeviceState)field.get(v)).update(82,100,true,true,false);
            Calendar cal=Calendar.getInstance();cal.set(2026,11,22,22,48,0);
            v.tick(cal.getTimeInMillis());
            assertTrue(v.getContentDescription().toString().startsWith("22:48"));
            assertTrue(v.getContentDescription().toString().endsWith("82%"));
            Bitmap before=render(v,"aod");
            v.tick(cal.getTimeInMillis()+60000);
            assertTrue(v.getContentDescription().toString().startsWith("22:49"));
            Bitmap after=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);
            v.draw(new Canvas(after));
            // The hour stays constant but the face moves each minute.
            int w=v.getWidth()/2,h=v.getHeight();
            assertFalse(Bitmap.createBitmap(before,0,0,w,h).sameAs(Bitmap.createBitmap(after,0,0,w,h)));
            v.performClick();assertTrue(a.isFinishing());
        }finally{ctl.pause().stop().destroy();}
        assertFalse(IslandService.ambientActive());
    }
    @Test @Config(qualifiers="w740dp-h360dp-land-xhdpi")
    public void landscapeTimerAndBrightness()throws Exception{
        RuntimeEnvironment.getApplication().getSharedPreferences("island",0).edit()
            .putBoolean("aodPet",false).putInt("aodTimer",0).putInt("aodLight",0).apply();
        var ctl=Robolectric.buildActivity(AodActivity.class).setup();
        try{
            AodActivity a=ctl.get();
            assertEquals(.025f,a.getWindow().getAttributes().screenBrightness,.001f);
            render(face(a),"aod-land");
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(299,TimeUnit.SECONDS);
            assertFalse(a.isFinishing());
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(2,TimeUnit.SECONDS);
            assertTrue(a.isFinishing());
        }finally{ctl.pause().stop().destroy();}
        assertFalse(IslandService.ambientActive());
    }
    @Test public void dreamStopsCleanly(){
        var dream=Robolectric.buildService(AodDream.class).create();
        try{
            dream.get().onDreamingStarted();
            assertTrue(IslandService.ambientActive());
            dream.get().onDreamingStopped();
            assertFalse(IslandService.ambientActive());
        }finally{dream.destroy();}
    }
}
