package com.mrelsafy.jarvis;
import android.app.*;
import android.content.Intent;
import android.os.IBinder;
public class WakeService extends Service {
    public void onCreate(){
        super.onCreate();
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("jarvis","Jarvis",NotificationManager.IMPORTANCE_LOW));
        Notification n=new Notification.Builder(this,"jarvis")
            .setContentTitle("Jarvis صاحي")
            .setContentText("بيسمعك... قول جي")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build();
        startForeground(1,n);
    }
    public int onStartCommand(Intent i,int f,int s){ return START_STICKY; }
    public IBinder onBind(Intent i){ return null; }
}
