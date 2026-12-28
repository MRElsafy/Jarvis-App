package com.mrelsafy.jarvis;
import android.app.*;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.*;
import android.speech.*;
import java.util.ArrayList;

public class WakeService extends Service {
    private SpeechRecognizer recognizer;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean active = false, listening = false;
    private long firstClap = 0, lastClapPeak = 0;

    public IBinder onBind(Intent i){ return null; }

    private boolean clapOn(){
        SharedPreferences p = getSharedPreferences("MainActivity", MODE_PRIVATE);
        return p.getBoolean("clap", false);
    }

    public int onStartCommand(Intent intent, int flags, int startId){
        startForeground(7, buildNotification());
        if(!active){ active = true; handler.postDelayed(this::listenForName, 600); }
        return START_STICKY;
    }

    private Notification buildNotification(){
        String ch = "jarvis_wake";
        if(Build.VERSION.SDK_INT >= 26){
            NotificationChannel c = new NotificationChannel(
                ch, "Jarvis", NotificationManager.IMPORTANCE_LOW);
            c.setSound(null, null);
            getSystemService(NotificationManager.class).createNotificationChannel(c);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, ch) : new Notification.Builder(this);
        return b.setContentTitle("J.A.R.V.I.S")
            .setContentText(clapOn()
                ? "في الخلفية، ناديني جارفيس أو جي، أو صفق مرتين"
                : "في الخلفية، ناديني: جارفيس أو جي")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true).build();
    }

    private boolean heardName(String s){
        if(s == null) return false;
        String t = s.toLowerCase().trim();
        if(t.contains("جارفيس") || t.contains("جارفس") || t.contains("jarvis"))
            return true;
        for(String w : t.split("\\s+"))
            if(w.equals("جي") || w.equals("g") || w.equals("gee"))
                return true;
        return false;
    }

    private void wakeUp(){
        active = false; listening = false;
        handler.removeCallbacksAndMessages(null);
        if(recognizer != null){ recognizer.cancel(); recognizer.destroy(); recognizer = null; }
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
            | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        i.putExtra("wake", "clap");
        startActivity(i);
        stopSelf();
    }

    private void restart(long delay){
        listening = false;
        if(!active) return;
        handler.postDelayed(this::listenForName, delay);
    }

    private void listenForName(){
        if(!active || listening) return;
        if(recognizer != null){ recognizer.destroy(); recognizer = null; }
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener(){
            public void onResults(Bundle r){
                ArrayList<String> a =
                    r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if(a != null) for(String s : a) if(heardName(s)){ wakeUp(); return; }
                restart(350);
            }
            public void onPartialResults(Bundle p){
                ArrayList<String> a =
                    p.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if(a != null) for(String s : a) if(heardName(s)){ wakeUp(); return; }
            }
            public void onError(int e){
                restart(e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ? 1500 : 500);
            }
            public void onReadyForSpeech(Bundle p){ listening = true; }
            public void onBeginningOfSpeech(){}
            public void onRmsChanged(float v){
                if(!clapOn() || v < 9.5f) return;
                long now = System.currentTimeMillis();
                if(now - lastClapPeak < 180) return;
                lastClapPeak = now;
                if(firstClap == 0 || now - firstClap > 1000){
                    firstClap = now;
                } else {
                    firstClap = 0;
                    wakeUp();
                }
            }
            public void onBufferReceived(byte[] b){}
            public void onEndOfSpeech(){}
            public void onEvent(int t, Bundle p){}
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG");
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        try{ listening = true; recognizer.startListening(i); }
        catch(Exception e){ restart(1500); }
    }

    public void onDestroy(){
        active = false; listening = false;
        handler.removeCallbacksAndMessages(null);
        if(recognizer != null){ recognizer.cancel(); recognizer.destroy(); recognizer = null; }
        super.onDestroy();
    }
}
