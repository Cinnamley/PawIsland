package com.cinnamley.pawisland;

import android.service.dreams.DreamService;

/** Android manages entry, brightness and exit when used as a charging screen saver. */
public final class AodDream extends DreamService {
    private boolean entered;
    @Override public void onAttachedToWindow(){
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);
        setContentView(new AodView(this));
    }
    @Override public void onDreamingStarted(){
        super.onDreamingStarted();
        if(!entered){IslandService.ambientVisible(this,true);entered=true;}
    }
    private void leave(){
        if(entered){IslandService.ambientVisible(this,false);entered=false;}
    }
    @Override public void onDreamingStopped(){leave();super.onDreamingStopped();}
    @Override public void onDetachedFromWindow(){leave();super.onDetachedFromWindow();}
}
