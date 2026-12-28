package com.mrelsafy.jarvis;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
public class MainActivity extends Activity {
    private TextView status, log;
    private Vault vault;
    private TextToSpeech tts;
    private boolean ttsReady;
    protected void onCreate(Bundle b){
        super.onCreate(b);
        vault=new Vault(this);
        buildUi();
        tts=new TextToSpeech(this,s->{ ttsReady=s==TextToSpeech.SUCCESS;
            if(ttsReady) tts.setLanguage(new Locale("ar","EG")); });
        checkSecurity();
        requestPerms();
        brief();
        if(getIntent()!=null && "clap".equals(getIntent().getStringExtra("wake")))
            say("أيوه يا مصطفى، سامعك");
    }
    protected void onNewIntent(Intent i){ super.onNewIntent(i); setIntent(i); say("أيوه يا مصطفى، سامعك"); listen(); }
    private void buildUi(){
