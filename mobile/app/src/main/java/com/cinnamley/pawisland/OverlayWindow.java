package com.cinnamley.pawisland;

import android.content.*;
import android.graphics.*;
import android.os.Build;
import android.view.*;

/** Switch the coordinate system together with the cutout policy, before measuring. */
final class OverlayWindow {
    static boolean model(){
        return Build.MODEL.toUpperCase(java.util.Locale.ROOT).startsWith("SM-A566");
    }
    static boolean enabled(SharedPreferences prefs){
        return prefs.getBoolean("cameraDock",model()||prefs.getBoolean("a56",false));
    }
    static boolean fit(WindowManager.LayoutParams lp,boolean camera){
        int oldFlags=lp.flags;
        if(camera)lp.flags|=WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        else lp.flags&=~WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        boolean changed=oldFlags!=lp.flags;
        if(Build.VERSION.SDK_INT>=28){
            int mode=!camera?WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER:
                Build.VERSION.SDK_INT>=30?WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS:
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            changed|=lp.layoutInDisplayCutoutMode!=mode;
            lp.layoutInDisplayCutoutMode=mode;
        }
        if(Build.VERSION.SDK_INT>=30){
            int fit=camera?0:WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout();
            changed|=lp.getFitInsetsTypes()!=fit;
            lp.setFitInsetsTypes(fit);
            lp.setFitInsetsIgnoringVisibility(true);
        }
        return changed;
    }
    static CameraDock camera(Context c,SharedPreferences prefs){
        if(!enabled(prefs)||Build.VERSION.SDK_INT<28)return null;
        WindowManager wm=c.getSystemService(WindowManager.class);
        if(wm.getDefaultDisplay().getRotation()!=Surface.ROTATION_0)return null;
        float density=c.getResources().getDisplayMetrics().density;
        int width=c.getResources().getDisplayMetrics().widthPixels;
        int height=c.getResources().getDisplayMetrics().heightPixels;
        DisplayCutout cutout=null;
        int top=0;
        if(Build.VERSION.SDK_INT>=30){
            WindowMetrics metrics=wm.getCurrentWindowMetrics();
            width=metrics.getBounds().width();height=metrics.getBounds().height();
            WindowInsets wi=metrics.getWindowInsets();
            top=wi.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top;
            cutout=wi.getDisplayCutout();
        }
        if(width>=height||width/density<200)return null;
        int x=0,y=0,d=0;
        if(cutout!=null){
            top=Math.max(top,cutout.getSafeInsetTop());
            for(Rect r:cutout.getBoundingRects()){
                if(r.isEmpty()||r.centerY()>height*.08f||Math.abs(r.centerX()-width/2)>width*.1f)continue;
                x=r.centerX();y=r.centerY();d=Math.min(r.width(),r.height());
                break;
            }
        }
        return new CameraDock(width,density,top,x,y,d,prefs.getInt("lensTrim",0),prefs.getInt("lensSize",0));
    }
}
