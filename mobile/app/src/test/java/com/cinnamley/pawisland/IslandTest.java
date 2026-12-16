package com.cinnamley.pawisland;

import android.app.Activity;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.os.Looper;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class IslandTest {
    private static void tap(IslandView island,String target){
        for(int i=0;i<island.getChildCount();i++){
            View v=island.getChildAt(i);
            if(target.equals(v.getContentDescription())){v.performClick();return;}
        }
        fail("Missing "+target);
    }
    private static void render(IslandView view,String name) throws Exception {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        int w=view.getWidth(),h=view.getHeight();
        assertTrue(w>0&&h>0);
        Bitmap frame=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(frame));
        assertTrue(Color.alpha(frame.getPixel(w/2,10))>0);
        for(int i=0;i<view.getChildCount();i++){
            View v=view.getChildAt(i);
            assertTrue(name+" child "+i,v.getLeft()>=0&&v.getRight()<=w+1&&v.getTop()>=0&&v.getBottom()<=h+1);
        }
        File dir=new File("build/island-previews");dir.mkdirs();
        try(FileOutputStream file=new FileOutputStream(new File(dir,name+".png"))){
            frame.compress(Bitmap.CompressFormat.PNG,100,file);
        }
    }
    @Test public void nativePanels() throws Exception {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        PetView.load(activity.getAssets());
        IslandView view=new IslandView(activity,true,null);
        FrameLayout host=new FrameLayout(activity);
        activity.setContentView(host);
        host.addView(view,new FrameLayout.LayoutParams(-1,600));
        try{
            render(view,"music");
            String[] tabs={"Hub","Tập trung","Không gian","Hoạt động AI","Giao diện","Lời bài hát","Thu gọn","Mở đảo"};
            for(int i=0;i<tabs.length;i++){tap(view,tabs[i]);render(view,"page"+i);}
        }finally{view.destroy();}
    }
    @Test public void matchByTrackArtistAndDuration() throws Exception {
        String json="[{'trackName':'Moon','artistName':'Fox','duration':300,'syncedLyrics':'wrong'},"
            +"{'trackName':'Moon','artistName':'Fox','duration':180,'syncedLyrics':'right'}]";
        assertEquals("right",TrackLyrics.best(json,"Moon","Fox",180000));
        assertEquals("",TrackLyrics.best(json,"Snow","Fox",180000));
    }
}
