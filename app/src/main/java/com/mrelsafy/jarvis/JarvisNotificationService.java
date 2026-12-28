package com.mrelsafy.jarvis;
import android.app.Notification;
import android.app.RemoteInput;
import android.content.Intent;
import android.os.Bundle;
import android.service.notification.*;
import java.util.*;

public class JarvisNotificationService extends NotificationListenerService {
    public static JarvisNotificationService instance;
    public static final List<String> last =
        Collections.synchronizedList(new ArrayList<>());

    public void onListenerConnected(){ instance = this; }
    public void onListenerDisconnected(){ instance = null; }
    public void onNotificationRemoved(StatusBarNotification sbn){}

    public void onNotificationPosted(StatusBarNotification sbn){
        if(sbn == null || sbn.getNotification() == null) return;
        Bundle ex = sbn.getNotification().extras;
        String title = ex == null ? "" :
            String.valueOf(ex.getCharSequence(Notification.EXTRA_TITLE, ""));
        String text = ex == null ? "" :
            String.valueOf(ex.getCharSequence(Notification.EXTRA_TEXT, ""));
        if(title.equals("null")) title = "";
        if(text.equals("null")) text = "";
        if(title.isEmpty() && text.isEmpty()) return;
        String app = sbn.getPackageName();
        try{
            app = getPackageManager().getApplicationLabel(
                getPackageManager().getApplicationInfo(
                    sbn.getPackageName(), 0)).toString();
        }catch(Exception ignored){}
        synchronized(last){
            last.add(0, app + " | " + title + ": " + text);
            while(last.size() > 30) last.remove(last.size() - 1);
        }
    }

    public boolean replyLatest(String packagePart, String message){
        try{
            StatusBarNotification[] all = getActiveNotifications();
            if(all == null) return false;
            for(StatusBarNotification sbn : all){
                if(!sbn.getPackageName().toLowerCase()
                        .contains(packagePart.toLowerCase())) continue;
                Notification n = sbn.getNotification();
                if(n.actions == null) continue;
                for(Notification.Action action : n.actions){
                    RemoteInput[] inputs = action.getRemoteInputs();
                    if(inputs == null || inputs.length == 0) continue;
                    Intent intent = new Intent();
                    Bundle results = new Bundle();
                    for(RemoteInput input : inputs)
                        results.putCharSequence(input.getResultKey(), message);
                    RemoteInput.addResultsToIntent(inputs, intent, results);
                    action.actionIntent.send(this, 0, intent);
                    return true;
                }
            }
        }catch(Exception ignored){}
        return false;
    }

    public void dismissAll(){
        try{ cancelAllNotifications(); }catch(Exception ignored){}
    }
}
