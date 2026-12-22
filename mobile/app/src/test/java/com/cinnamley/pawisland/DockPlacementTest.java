package com.cinnamley.pawisland;

import android.graphics.Insets;
import android.view.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class DockPlacementTest {
    @Test public void bottomEdgeIgnoresSystemBarsButRemainsTouchThrough(){
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams();
        int fixed=WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        lp.flags=fixed;lp.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;
        for(int mode:new int[]{0,1,2,0}){
            DockPlacement.fit(lp,mode);
            assertEquals(fixed,lp.flags&fixed);
            assertEquals(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,lp.gravity);
            assertEquals(mode==2,(lp.getFitInsetsTypes()&WindowInsets.Type.navigationBars())!=0);
            assertEquals(mode!=2,(lp.flags&WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)!=0);
            assertFalse(DockPlacement.fit(lp,mode));
        }
    }
    @Test public void gestureBarAndThreeButtonsAreCountedAtMostOnce(){
        for(float d:new float[]{1f,2f,2.75f,3f})for(int dp:new int[]{0,16,24,48,54}){
            int bar=Math.round(dp*d),screen=Math.round(844*d);
            assertEquals(screen,DockPlacement.previewBottom(0,screen,bar));
            assertEquals(screen,DockPlacement.previewBottom(1,screen,bar));
            assertEquals(screen-bar,DockPlacement.previewBottom(2,screen,bar));
            assertEquals(0,DockPlacement.textOffset(0,bar,0,d));
            assertEquals(0,DockPlacement.textOffset(2,bar,0,d));
            assertEquals(Math.max(0,bar-Math.round(24*d)),DockPlacement.textOffset(1,bar,0,d));
            assertEquals(0,DockPlacement.textOffset(1,bar,40,d));
        }
    }
    @Test public void ignoresKeyboardAndSideNavigation(){
        int nav=WindowInsets.Type.navigationBars();
        WindowInsets insets=new WindowInsets.Builder()
            .setInsets(nav,Insets.of(0,0,0,112))
            .setInsetsIgnoringVisibility(nav,Insets.of(0,0,0,112))
            .setInsets(WindowInsets.Type.ime(),Insets.of(0,0,0,920)).build();
        assertEquals(112,DockPlacement.navigation(insets,false));
        assertEquals(112,DockPlacement.navigation(insets,true));
        assertEquals(0,DockPlacement.navigation(new WindowInsets.Builder()
            .setInsets(nav,Insets.of(0,0,132,0)).build(),false));
        assertEquals(0,DockPlacement.navigation(null,false));
    }
}
