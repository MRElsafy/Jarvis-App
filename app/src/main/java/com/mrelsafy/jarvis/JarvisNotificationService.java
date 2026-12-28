package com.mrelsafy.jarvis;
import android.app.Notification;
import android.app.RemoteInput;
import android.content.Intent;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.ArrayList;
import java.util.List;
public class JarvisNotificationService extends NotificationListenerService {
    public static JarvisNotificationService instance;
    public static final List<String> last=new ArrayList<>();
    public void onListenerConnected(){ instance=this; }
    public void onListenerDisconnected(){ if(instance==this) instance=null; }
    public void onNotificationPosted(StatusBarNotification sbn){
        Bundle ex=sbn.getNotification().extras;
        String title=String.valueOf(ex.getCharSequence(Notification.EXTRA_TITLE));
        String text=String.valueOf(ex.getCharSequence(Notification.EXTRA_TEXT));
        synchronized(last){ last.add(0,sbn.getPackageName()+"|"+title+"|"+text); if(last.size()>20) last.remove(20); }
    }
    public boolean replyLatest(String pkgPart,String message){
        try{
            for(StatusBarNotification sbn:getActiveNotifications()){
                if(!sbn.getPackageName().contains(pkgPart)) continue;
                Notification.Action[] actions=sbn.getNotification().actions;
                if(actions==null) continue;
                for(Notification.Action a:actions){
                    if(a.getRemoteInputs()==null) continue;
                    Intent intent=new Intent();
                    Bundle bundle=new Bundle();
                    for(RemoteInput ri:a.getRemoteInputs()) bundle.putCharSequence(ri.getResultKey(),message);
                    RemoteInput.addResultsToIntent(a.getRemoteInputs(),intent,bundle);
                    a.actionIntent.send(this,0,intent);
                    return true;
                }
            }
        }catch(Exception e){}
        return false;
    }
}
