package com.mrelsafy.jarvis;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.IBinder;
public class WakeService extends Service {
    private volatile boolean running;
    private Thread thread;
    private long lastClap;
    public IBinder onBind(Intent i){ return null; }
    public int onStartCommand(Intent intent,int flags,int startId){
        createChannel();
        Intent open=new Intent(this,MainActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,"jarvis")
            .setContentTitle("Jarvis صاحي")
            .setContentText("صقف أو افتحني وكلمني")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pi).setOngoing(true).build();
        if(Build.VERSION.SDK_INT>=29)
            startForeground(1,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        else startForeground(1,n);
        if(!running){ running=true; thread=new Thread(this::listen); thread.start(); }
        return START_STICKY;
    }
    private void createChannel(){
        if(Build.VERSION.SDK_INT>=26){
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("jarvis","Jarvis",NotificationManager.IMPORTANCE_LOW));
        }
    }
    private void listen(){
        int rate=16000;
        int size=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
        AudioRecord rec;
        try{
            rec=new AudioRecord(MediaRecorder.AudioSource.MIC,rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,size);
            rec.startRecording();
        }catch(Exception e){ return; }
        short[] buf=new short[size/2];
        int spikes=0; long firstSpike=0;
        while(running){
            int read=rec.read(buf,0,buf.length);
            if(read<=0) continue;
            int peak=0;
            for(int i=0;i<read;i++) peak=Math.max(peak,Math.abs(buf[i]));
            long now=System.currentTimeMillis();
            if(peak>22000 && now-lastClap>250){
                lastClap=now;
                if(now-firstSpike>1200){ spikes=1; firstSpike=now; }
                else spikes++;
                if(spikes>=2){ spikes=0; wake(); }
            }
        }
        try{ rec.stop(); rec.release(); }catch(Exception e){}
    }
    private void wake(){
        Intent i=new Intent(this,MainActivity.class);
        i.putExtra("wake","clap");
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
    }
    public void onDestroy(){ running=false; super.onDestroy(); }
}
