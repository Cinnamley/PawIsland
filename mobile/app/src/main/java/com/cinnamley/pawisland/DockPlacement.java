package com.cinnamley.pawisland;

import android.os.Build;
import android.view.WindowInsets;
import android.view.WindowManager;

/** Choose one inset owner. Android fits the whole dock only in ABOVE mode. */
final class DockPlacement {
    static final int EDGE=0,READABLE=1,ABOVE=2;

    static boolean fit(WindowManager.LayoutParams p,int mode){
        return OverlayWindow.fit(p,mode!=ABOVE);
    }
    static int navigation(WindowInsets insets,boolean stable){
        if(insets==null)return 0;
        if(Build.VERSION.SDK_INT>=30){
            int type=WindowInsets.Type.navigationBars();
            return (stable?insets.getInsetsIgnoringVisibility(type):insets.getInsets(type)).bottom;
        }
        int bar=insets.getStableInsetBottom();
        return stable?bar:Math.min(bar,insets.getSystemWindowInsetBottom());
    }
    // The progress line already sits 28 dp above the score baseline. Leave 4 dp of clearance.
    static int textOffset(int mode,int navPx,int liftDp,float density){
        if(mode!=READABLE)return 0;
        return Math.max(0,navPx-Math.round((24+liftDp)*density));
    }
    static int previewBottom(int mode,int height,int navPx){
        return mode==ABOVE?Math.max(0,height-navPx):height;
    }
}
