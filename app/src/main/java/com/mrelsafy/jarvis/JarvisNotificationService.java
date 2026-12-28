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

    public void onListenerConnected(){
        instance = this;
    }

    public void onListenerDisconnected(){
        instance = null;
    }

    public void onNotificationPosted(StatusBarNotification sbn){
        if(sbn == null) return;
        Notification n = sbn.getNotification();
        if(n == null) return;
        Bundle ex = n.extras;
        String title = ex == null ? "" :
            String.valueOf(ex.getCharSequence(Notification.EXTRA_TITLE, ""));
        String text = ex == null ? "" :
            String.valueOf(ex.getCharSequence(Notification.EXTRA_TEXT, ""));
        if(title.equals("null")) title = "";
        if(text.equals("null")) text = "";
        if(title.isEmpty() && text.isEmpty()) return;
        String app = sbn.getPackageName();
        try{
            app = getPackageManager()
                .getApplicationLabel(getPackageManager()
                    .getApplicationInfo(sbn.getPackageName(), 0))
                .toString();
        }catch(Exception ignored){}
        synchronized(last){
            last.add(0, app + " | " + title + ": " + text);
            while(last.size() > 30) last.remove(last.size() - 1);
        }
    }

    public void onNotificationRemoved(StatusBarNotification sbn){}

    public boolean replyLatest(String packagePart
