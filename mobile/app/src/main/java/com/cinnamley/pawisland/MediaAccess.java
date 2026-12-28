package com.cinnamley.pawisland;

import android.app.*;
import android.os.*;
import android.service.notification.*;

/** Never request notification extras, message text or pending intents. */
public final class MediaAccess extends NotificationListenerService {
    private final DeviceState.Burst burst=new DeviceState.Burst();
    @Override public void onNotificationPosted(StatusBarNotification sbn, RankingMap ranks){
        if(sbn==null||!IslandService.acceptingNotices()||
           !getSharedPreferences("island",0).getBoolean("notices",false))return;
        Notification n=sbn.getNotification();
        if(n==null||!android.os.Process.myUserHandle().equals(sbn.getUser()))return;
        Ranking rank=new Ranking();
        boolean quiet=getCurrentInterruptionFilter()!=INTERRUPTION_FILTER_ALL||
            ranks==null||!ranks.getRanking(sbn.getKey(),rank)||!rank.matchesInterruptionFilter()
            ||rank.getImportance()<NotificationManager.IMPORTANCE_DEFAULT;
        String pkg=sbn.getPackageName();
        if(!DeviceState.allowNotice(true,getSystemService(KeyguardManager.class).isKeyguardLocked(),
            quiet,getPackageName().equals(pkg),sbn.isOngoing()||!sbn.isClearable(),
            (n.flags&Notification.FLAG_GROUP_SUMMARY)!=0,n.visibility==Notification.VISIBILITY_SECRET,
            Notification.CATEGORY_TRANSPORT.equals(n.category)||Notification.CATEGORY_SERVICE.equals(n.category)))return;
        int count=burst.accept(pkg,SystemClock.elapsedRealtime());
        if(count>0)IslandService.reportNotice(pkg,count);
    }
    @Override public void onListenerDisconnected(){burst.clear();IslandService.hideNotice();
        try{requestRebind(new android.content.ComponentName(this,MediaAccess.class));}
        catch(RuntimeException ignored){}}
}
