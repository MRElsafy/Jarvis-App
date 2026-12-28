package com.mrelsafy.jarvis;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.hardware.biometrics.*;
import android.net.*;
import android.os.*;
import android.provider.*;
import android.speech.*;
import android.speech.tts.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private int mood = 0;
    private TextView status, stats, log, moodText;
    private EditText input;
    private Vault vault;
    private TextToSpeech tts;
    private boolean ttsReady, speaking, listening, listenAfterSpeak, conversation;
    private SpeechRecognizer recognizer;
    private ReactorView reactor;
    private String history = "", lastReply = "";
    private final Handler handler = new Handler();
    private long lastNet = 0, lastNetTime = 0;
    private final String[] pluginNames = {"جسر الأتمتة","محلل البيانات","راسم المخططات",
        "ملاحظات المعرفة","مهندس المشاريع","متتبع المهام","ناسخ الاجتماعات",
        "مراسل السوشيال","باحث الويب","مصمم الصور"};
    private final String[] themeNames = {"HUD سماوي","أحمر ودهبي","أسود ودهبي","أخضر عسكري"};
    private final int[][] themes = {{2,12,20,0,229,255},{18,3,3,255,60,40},
        {5,5,5,255,190,60},{3,14,6,60,255,140}};
    private final String[] voiceNames = {"راجل وقور","ست","بنت في العشرينات","شاب"};
    private final float[][] voices = {{0.82f,0.95f},{1.1f,1f},{1.32f,1.05f},{1f,1.02f}};
    private int theme(){ return getPreferences(0).getInt("theme",0); }
    private int voice(){ return getPreferences(0).getInt("voice",0); }
    private int accent(){ int[] t=themes[theme()]; return Color.rgb(t[3],t[4],t[5]); }
    private void setMood(int m,String txt){ mood=m;
        runOnUiThread(() -> { if(moodText!=null) moodText.setText(txt); }); }

    protected void onCreate(Bundle b){
        super.onCreate(b); vault = new Vault(this);
        history = vault.getPlain("history")==null?"":vault.getPlain("history");
        buildUi();
        tts = new TextToSpeech(this, s -> { ttsReady = s==TextToSpeech.SUCCESS;
            if(ttsReady){ applyVoice(); checkLock(); } });
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
            public void onStart(String id){ speaking=true; }
            public void onDone(String id){ speaking=false;
                if(listenAfterSpeak || conversation){ listenAfterSpeak=false;
                    handler.postDelayed(() -> listen(),700); }
                else { setMood(0,"المس الدايرة أو ناديني"); startWake(); } }
            public void onError(String id){ speaking=false; startWake(); }
        });
        requestPerms(); startStats();
        if(getIntent()!=null && "clap".equals(getIntent().getStringExtra("wake")))
            handler.postDelayed(() -> say("أيوه يا مصطفى، سامعك",true),1200);
    }
    protected void onNewIntent(Intent i){ super.onNewIntent(i); setIntent(i);
        say("أيوه يا مصطفى، سامعك",true); }
    private void applyVoice(){ tts.setLanguage(new Locale("ar","EG"));
        float[] v=voices[voice()]; tts.setPitch(v[0]); tts.setSpeechRate(v[1]); }

    private void buildUi(){
        int[] t = themes[theme()];
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(t[0],t[1],t[2]));
        root.setPadding(30,44,30,30);
        TextView title = new TextView(this); title.setText("J . A . R . V . I . S");
        title.setTextColor(accent()); title.setTextSize(30);
        title.setGravity(Gravity.CENTER); root.addView(title);
        status = new TextView(this); status.setTextColor(Color.WHITE);
        status.setGravity(Gravity.CENTER); status.setTextSize(14); root.addView(status);
        stats = new TextView(this); stats.setTextColor(accent());
        stats.setGravity(Gravity.CENTER); stats.setTextSize(13); root.addView(stats);
        reactor = new ReactorView(this);
        reactor.setLayoutParams(new LinearLayout.LayoutParams(-1,620));
        reactor.setOnClickListener(v -> {
            if(speaking){ tts.stop(); speaking=false; listenAfterSpeak=false;
                handler.postDelayed(() -> listen(),300); }
            else listen();
        });
        root.addView(reactor);
        moodText = new TextView(this); moodText.setText("المس الدايرة أو ناديني");
        moodText.setTextColor(accent()); moodText.setGravity(Gravity.CENTER);
        moodText.setTextSize(17); root.addView(moodText);
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(btn("🎙 كلمني", v -> listen()));
        row.addView(btn("💬 محادثة", v -> {
            conversation = !conversation;
            Toast.makeText(this, conversation?"المحادثة المستمرة شغالة":"وقفت المحادثة",
                Toast.LENGTH_LONG).show();
            if(conversation && !speaking && !listening) listen();
            if(!conversation) listenAfterSpeak=false;
        }));
        row.addView(btn("🧩 المساعدين", v -> pluginsMenu()));
        row.addView(btn("⚙ الإعدادات", v -> settings()));
        root.addView(row);
        LinearLayout quick = new LinearLayout(this); quick.setOrientation(LinearLayout.HORIZONTAL);
        quick.addView(btn("▶ يوتيوب", v -> openApp("YouTube")));
        quick.addView(btn("🌐 كروم", v -> openApp("Chrome")));
        quick.addView(btn("⬇ التنزيلات", v -> startActivity(
            new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))));
        quick.addView(btn("📷 الكاميرا", v -> startActivity(
            new Intent(MediaStore.ACTION_IMAGE_CAPTURE))));
        root.addView(quick);
        input = new EditText(this);
        input.setHint("اكتب أو الصق كلامك هنا...");
        input.setTextColor(Color.WHITE); input.setHintTextColor(Color.GRAY);
        root.addView(input);
        LinearLayout row2 = new LinearLayout(this); row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(btn("➤ ابعت", v -> {
            String s = input.getText().toString().trim();
            if(!s.isEmpty()){ input.setText(""); handle(s); } }));
        row2.addView(btn("📋 نسخ", v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("jarvis",
                lastReply.isEmpty() ? log.getText().toString() : lastReply));
            Toast.makeText(this,"اتنسخ",Toast.LENGTH_SHORT).show(); }));
        row2.addView(btn("📥 لصق", v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if(cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount()>0)
                input.setText(cm.getPrimaryClip().getItemAt(0).coerceToText(this)); }));
        row2.addView(btn("📁 ملف", v -> fileMenu()));
        root.addView(row2);
        log = new TextView(this); log.setTextColor(Color.LTGRAY); log.setTextSize(15);
        log.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this); sv.addView(log); root.addView(sv);
        setContentView(root); refreshStatus();
    }
    private Button btn(String txt, View.OnClickListener l){
        Button b = new Button(this); b.setText(txt); b.setOnClickListener(l);
        b.setTextColor(accent()); b.setBackgroundColor(Color.argb(45,255,255,255));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,-2,1);
        p.setMargins(5,8,5,8); b.setLayoutParams(p); return b;
    }
    private void startStats(){
        handler.postDelayed(new Runnable(){ public void run(){
            if(stats!=null){
                ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                long used=(mi.totalMem-mi.availMem)/1048576, total=mi.totalMem/1048576;
                long net=TrafficStats.getTotalRxBytes()+TrafficStats.getTotalTxBytes();
                long now=System.currentTimeMillis(); double kbps=0;
                if(lastNetTime>0 && net>=0)
                    kbps=(net-lastNet)/1024.0/((now-lastNetTime)/1000.0);
                lastNet=net; lastNetTime=now;
                Intent bat=registerReceiver(null,
                    new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                int level=bat==null?-1:bat.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
                String time=new SimpleDateFormat("hh:mm:ss a",new Locale("ar","EG"))
                    .format(new Date());
                stats.setText("🕐 "+time+" | 🔋 "+level+"% | 🧠 رام "+used+"/"+total
                    +" MB | 🌐 "+String.format(Locale.US,"%.0f",kbps)+" KB/s");
            }
            handler.postDelayed(this,2000);
        }},500);
    }
    private void pluginsMenu(){
        boolean[] on = new boolean[pluginNames.length];
        for(int i=0;i<on.length;i++)
            on[i]=getPreferences(0).getBoolean("plugin"+i,true);
        new AlertDialog.Builder(this).setTitle("المساعدين والإضافات")
            .setMultiChoiceItems(pluginNames,on,(d,w,checked)->{
                getPreferences(0).edit().putBoolean("plugin"+w,checked).apply();
                say((checked?"شغلت ":"وقفت ")+pluginNames[w],false);
            }).setPositiveButton("تمام",null).show();
    }
    private String activePlugins(){
        StringBuilder sb=new StringBuilder();
        for(int i=0;i<pluginNames.length;i++)
            if(getPreferences(0).getBoolean("plugin"+i,true))
                sb.append(pluginNames[i]).append("، ");
        return sb.toString();
    }
    private void settings(){
        new AlertDialog.Builder(this).setTitle("الإعدادات")
            .setItems(new String[]{"🎨 الواجهة","🔊 الصوت","⚙ الصلاحيات والتحكم",
                "🔑 مفتاح Gemini","👤 سجلني صاحب الجهاز","👥 المستخدمين",
                "🔔 آخر التنبيهات","👏 التصفيقة","🔒 القفل والبصمة","🧠 الذاكرة والمهام"},
            (d,w) -> {
                if(w==0) new AlertDialog.Builder(this).setTitle("اختار الواجهة")
                    .setItems(themeNames,(d2,w2)->{
                        getPreferences(0).edit().putInt("theme",w2).apply(); buildUi();
                        say("غيرت الواجهة لـ "+themeNames[w2],false); }).show();
                else if(w==1) new AlertDialog.Builder(this).setTitle("اختار الصوت")
                    .setItems(voiceNames,(d2,w2)->{
                        getPreferences(0).edit().putInt("voice",w2).apply(); applyVoice();
                        say("تمام يا مصطفى، ده صوتي الجديد، عاجبك كده؟",true); }).show();
                else if(w==2) setup();
                else if(w==3) keyDialog();
                else if(w==4) enrollOwner();
                else if(w==5) usersMenu();
                else if(w==6) showNotifications();
                else if(w==7){
                    boolean clap=!getPreferences(0).getBoolean("clap",false);
                    getPreferences(0).edit().putBoolean("clap",clap).apply();
                    stopWake(); handler.postDelayed(this::startWake,600);
                    say(clap?"شغلت التصفيقة، صفق مرتين أصحى":"قفلت التصفيقة، ناديني باسمي بس",false);
                }
                else if(w==8) lockMenu();
                else memoryMenu();
            }).show();
    }
    private void lockMenu(){
        new AlertDialog.Builder(this).setTitle("القفل")
            .setItems(new String[]{"حط رقم سري","شغل/اقفل القفل","جرب البصمة"},(d,w)->{
                if(w==0){ EditText et=new EditText(this);
                    et.setInputType(0x00000002|0x00000080);
                    new AlertDialog.Builder(this).setTitle("الرقم السري").setView(et)
                        .setPositiveButton("احفظ",(d2,w2)->{
                            vault.put("pin",et.getText().toString().trim());
                            say("اتحفظ الرقم السري مشفر",false); })
                        .setNegativeButton("إلغاء",null).show(); }
                else if(w==1){
                    boolean on=!getPreferences(0).getBoolean("lock",false);
                    getPreferences(0).edit().putBoolean("lock",on).apply();
                    say(on?"شغلت القفل":"قفلت القفل",false);
                } else authenticate(() -> say("البصمة تمام، ده انت يا مصطفى",false));
            }).show();
    }
    private void authenticate(Runnable ok){
        if(Build.VERSION.SDK_INT<28){ ok.run(); return; }
        try{
            BiometricPrompt bp=new BiometricPrompt.Builder(this)
                .setTitle("J.A.R.V.I.S").setSubtitle("أكد إنك مصطفى")
                .setNegativeButton("إلغاء",getMainExecutor(),(d,w)->{})
                .build();
            bp.authenticate(new CancellationSignal(),getMainExecutor(),
                new BiometricPrompt.AuthenticationCallback(){
                    public void onAuthenticationSucceeded(
                        BiometricPrompt.AuthenticationResult r){ ok.run(); }
                });
        }catch(Exception e){ say("البصمة مش متاحة على الجهاز ده",false); }
    }
    private void checkLock(){
        String pin=vault.get("pin");
        if(pin==null || !getPreferences(0).getBoolean("lock",false)){ brief(); return; }
        EditText et=new EditText(this); et.setInputType(0x00000002|0x00000080);
        et.setHint("الرقم السري");
        new AlertDialog.Builder(this).setTitle("🔒 J.A.R.V.I.S مقفول").setView(et)
            .setCancelable(false)
            .setPositiveButton("افتح",(d,w)->{
                if(pin.equals(et.getText().toString().trim())) brief();
                else { say("الرقم غلط",false); checkLock(); } })
            .setNeutralButton("بصمة",(d,w)->authenticate(this::brief))
            .show();
    }
    private void memoryMenu(){
        String mem="اللي اتعلمه:\n"+(vault.getPlain("lessons")==null?"لسه مفيش":vault.getPlain("lessons"))
            +"\n\nالمهام:\n"+(vault.getPlain("tasks")==null?"مفيش مهام":vault.getPlain("tasks"));
        new AlertDialog.Builder(this).setTitle("🧠 الذاكرة والمهام").setMessage(mem)
            .setPositiveButton("تمام",null)
            .setNegativeButton("امسح الذاكرة",(d,w)->{
                vault.putPlain("lessons",""); vault.putPlain("history","");
                history=""; say("مسحت اللي اتعلمته، نبدأ على نضافة",false); })
            .show();
    }
    private void refreshStatus(){
        if(status==null) return;
        boolean acc = JarvisAccessibilityService.instance!=null;
        String owner = vault.getPlain("owner");
        status.setText((owner==null?"لسه ما اتسجلتش كصاحب الجهاز":"صاحب الجهاز: "+owner)
            +" | التحكم: "+(acc?"شغال ✅":"مش مفعل ❌")
            +" | Gemini: "+(vault.get("gemini_key")!=null?"جاهز ✅":"من غير مفتاح ❌"));
    }
    protected void onResume(){ super.onResume(); refreshStatus(); }
    private void requestPerms(){
        List<String> need = new ArrayList<>();
        for(String p : new String[]{Manifest.permission.RECORD_AUDIO,Manifest.permission.CAMERA,
            Manifest.permission.CALL_PHONE,Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_PHONE_STATE,Manifest.permission.ANSWER_PHONE_CALLS})
            if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED) need.add(p);
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(
            Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!need.isEmpty()) requestPermissions(need.toArray(new String[0]),1); else startWake();
    }
    public void onRequestPermissionsResult(int c,String[] p,int[] r){ startWake(); }
    private void startWake(){
        if(listening || speaking) return;
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            !=PackageManager.PERMISSION_GRANTED) return;
        Intent s = new Intent(this,WakeService.class);
        try{ if(Build.VERSION.SDK_INT>=26) startForegroundService(s); else startService(s); }
        catch(Exception ignored){}
    }
    private void stopWake(){
        try{ stopService(new Intent(this,WakeService.class)); }catch(Exception ignored){} }
    private void setup(){
        new AlertDialog.Builder(this).setTitle("إعداد Jarvis")
            .setMessage("فعل خدمة التحكم وبعدها قراءة التنبيهات.")
            .setPositiveButton("التحكم",(d,w)->startActivity(
                new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
            .setNeutralButton("التنبيهات",(d,w)->startActivity(
                new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
            .setNegativeButton("بعدين",null).show();
    }
    private void keyDialog(){
        EditText et = new EditText(this); et.setHint("الصق مفتاح Gemini هنا");
        new AlertDialog.Builder(this).setTitle("مفتاح Gemini").setView(et)
            .setPositiveButton("احفظ مشفر",(d,w)->{
                vault.put("gemini_key",et.getText().toString().trim());
                refreshStatus(); say("اتحفظ المفتاح مشفر على جهازك",false); })
            .setNegativeButton("إلغاء",null).show();
    }
    private void enrollOwner(){
        EditText et = new EditText(this); et.setHint("اسمك");
        new AlertDialog.Builder(this).setTitle("تسجيل صاحب الجهاز").setView(et)
            .setPositiveButton("سجل",(d,w)->{
                vault.putPlain("owner",et.getText().toString().trim());
                refreshStatus(); say("اتسجلت صاحب الجهاز، الأوامر الحساسة ليك انت بس",false); })
            .setNegativeButton("إلغاء",null).show();
    }
    private void usersMenu(){
        new AlertDialog.Builder(this).setTitle("المستخدمين")
            .setItems(new String[]{"ضيف مستخدم","اعرض المستخدمين"},(d,w)->{
                if(w==1){ String u=vault.getPlain("users");
                    new AlertDialog.Builder(this).setTitle("المستخدمين")
                        .setMessage(u==null?"مفيش مستخدمين لسه":u)
                        .setPositiveButton("تمام",null).show(); }
                else { EditText et=new EditText(this); et.setHint("مثال: أحمد - عادي");
                    new AlertDialog.Builder(this).setTitle("إضافة مستخدم").setView(et)
                        .setPositiveButton("ضيف",(d2,w2)->{
                            String old=vault.getPlain("users");
                            vault.putPlain("users",(old==null?"":old+"\n")
                                +et.getText().toString().trim());
                            say("اتضاف المستخدم",false); })
                        .setNegativeButton("إلغاء",null).show(); }
            }).show();
    }
    private void showNotifications(){
        StringBuilder sb = new StringBuilder();
        synchronized(JarvisNotificationService.last){
            for(String s:JarvisNotificationService.last) sb.append(s).append("\n\n"); }
        new AlertDialog.Builder(this).setTitle("آخر التنبيهات")
            .setMessage(sb.length()==0?"مفيش تنبيهات، فعل خدمة التنبيهات من الإعداد":sb.toString())
            .setPositiveButton("تمام",null).show();
    }
    private void brief(){
        Intent bat = registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = bat==null?-1:bat.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
        String time = new SimpleDateFormat("hh:mm a",new Locale("ar","EG")).format(new Date());
        String tasks = vault.getPlain("tasks");
        setMood(4,"فرحان إنه شافك");
        say("أهلًا بيك يا مصطفى، الساعة "+time+" والشحن "+level+" في المية"
            +(tasks==null||tasks.isEmpty()?"، ومفيش مهام عليك":", ومهامك: "+tasks)
            +"، أنا جاهز",false);
        weather(w -> { if(w!=null) say(w,false); });
    }
    private void weather(java.util.function.Consumer<String> cb){
        new Thread(() -> {
            try{
                URL u=new URL("https://api.open-meteo.com/v1/forecast?latitude=30.5965"
                    +"&longitude=32.2715&current=temperature_2m,relative_humidity_2m,wind_speed_10m");
                HttpURLConnection c=(HttpURLConnection)u.openConnection();
                c.setConnectTimeout(6000); c.setReadTimeout(6000);
                BufferedReader br=new BufferedReader(new InputStreamReader(c.getInputStream()));
                StringBuilder sb=new StringBuilder(); String line;
                while((line=br.readLine())!=null) sb.append(line);
                JSONObject cur=new JSONObject(sb.toString()).getJSONObject("current");
                cb.accept("الجو في الإسماعيلية "+cur.getDouble("temperature_2m")
                    +" درجة، والرطوبة "+cur.getInt("relative_humidity_2m")
                    +" في المية، والهوا "+cur.getDouble("wind_speed_10m")+" كيلو في الساعة");
            }catch(Exception e){ cb.accept(null); }
        }).start();
    }
    private int moodOf(String s){
        if(s.contains("😢")||s.contains("آسف")||s.contains("زعلان")||s.contains("للأسف")
            ||s.contains("معلش")||s.contains("ما لقيتش")) return 5;
        if(s.contains("😲")||s.contains("يا نهار")||s.contains("مش معقول")) return 6;
        if(s.contains("بدور")||s.contains("ببحث")||s.contains("بطور")) return 3;
        return 4;
    }
    private String moodName(int m){
        return new String[]{"المس الدايرة أو ناديني","سامعك...","بيفكر...","بيبحث وبيطور...",
            "بيتكلم وهو مبسوط","بيتكلم وهو زعلان","بيتكلم وهو مندهش"}[m];
    }
    private void say(String text, boolean thenListen){
        lastReply = text; listenAfterSpeak = thenListen;
        int m = moodOf(text); setMood(m,moodName(m));
        runOnUiThread(() -> { if(log!=null) log.setText(text+"\n\n"+log.getText()); });
        if(ttsReady) tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,"jarvis");
        else if(thenListen) handler.postDelayed(() -> listen(),800);
    }
    private final Runnable listenTimeout = () -> {
        if(listening){ listening=false;
            if(recognizer!=null){ recognizer.cancel(); recognizer.destroy(); recognizer=null; }
            setMood(0,"ما سمعتش حاجة، المس الدايرة وكلمني"); startWake(); }
    };
    private void listen(){
        if(speaking || listening) return;
        stopWake();
        handler.postDelayed(() -> {
            if(recognizer!=null){ recognizer.destroy(); recognizer=null; }
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener(){
                public void onResults(Bundle r){
                    handler.removeCallbacks(listenTimeout); listening=false;
                    ArrayList<String> a = r.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION);
                    if(a!=null && !a.isEmpty()) handle(a.get(0));
                    else { setMood(0,"المس الدايرة أو ناديني"); startWake(); }
                }
                public void onError(int e){
                    handler.removeCallbacks(listenTimeout); listening=false;
                    setMood(5,"ما سمعتكش كويس");
                    if(conversation) handler.postDelayed(() -> listen(),1200);
                    else startWake();
                }
                public void onReadyForSpeech(Bundle p){ listening=true; setMood(1,"سامعك..."); }
                public void onBeginningOfSpeech(){}
                public void onRmsChanged(float v){ if(reactor!=null) reactor.level=Math.max(0,v); }
                public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){ setMood(2,"بيفكر..."); }
                public void onPartialResults(Bundle p){
                    ArrayList<String> a=p.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION);
                    if(a!=null && !a.isEmpty())
                        runOnUiThread(() -> moodText.setText("سامعك: "+a.get(0)));
                }
                public void onEvent(int t,Bundle p){}
            });
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ar-EG");
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
            listening=true; setMood(1,"سامعك...");
            recognizer.startListening(i);
            handler.removeCallbacks(listenTimeout);
            handler.postDelayed(listenTimeout,7000);
        },450);
    }
    private void learn(String lesson){
        if(lesson==null || lesson.trim().isEmpty()) return;
        String old=vault.getPlain("lessons");
        String all=(old==null||old.isEmpty()?"":old+"\n")+"- "+lesson.trim();
        if(all.length()>4000) all=all.substring(all.length()-4000);
        vault.putPlain("lessons",all);
    }
    private void handle(String cmd){
        runOnUiThread(() -> log.setText("انت: "+cmd+"\n\n"+log.getText()));
        String c = cmd.trim();
        if(c.contains("ملف")){
            if(c.contains("بي دي")||c.contains("pdf")){ makeFile("pdf"); return; }
            if(c.contains("ورد")||c.contains("word")){ makeFile("doc"); return; }
            if(c.contains("اكسل")||c.contains("إكسل")||c.contains("excel")){ makeFile("xls"); return; }
            if(c.contains("تكست")||c.contains("نص")){ makeFile("txt"); return; }
        }
        if(c.startsWith("اتعلم ان")||c.startsWith("اتعلم أن")){
            learn(c.substring(8)); say("حفظتها في ذاكرتي ومش هنساها",true); return; }
        if(c.startsWith("ضيف مهمة")||c.startsWith("مهمة جديدة")){
            String task=c.replace("ضيف مهمة","").replace("مهمة جديدة","").trim();
            String old=vault.getPlain("tasks");
            vault.putPlain("tasks",(old==null||old.isEmpty()?"":old+"\n")+"- "+task);
            say("ضفت المهمة: "+task,true); return; }
        if(c.contains("مهامي")||c.contains("المهام")){
            String t=vault.getPlain("tasks");
            say(t==null||t.isEmpty()?"مفيش مهام عليك":"مهامك هي: "+t,true); return; }
        if(c.contains("الطقس")||c.contains("الجو")){
            weather(w -> say(w==null?"ما عرفتش أجيب الطقس دلوقتي":w,true)); return; }
        if(c.contains("طور نفسك")||c.contains("طور من نفسك")){ selfDevelop(); return; }
        if(c.contains("اقفل الشاشة")){
            if(JarvisAccessibilityService.instance!=null)
                JarvisAccessibilityService.instance.lockScreen();
            else say("فعل التحكم الأول من الإعداد",false); return; }
        if(c.contains("الشاشة الرئيسية")||c.contains("روح هوم")){
            if(JarvisAccessibilityService.instance!=null)
                JarvisAccessibilityService.instance.goHome();
            startWake(); return; }
        if(c.contains("التنبيهات")){ showNotifications(); startWake(); return; }
        if(c.startsWith("افتح ")){ openApp(c.substring(5).trim()); return; }
        if(c.startsWith("اتصل ب")){ call(c.substring(6).trim()); return; }
        if(c.contains("رد على واتس")||c.contains("رد على الواتس")){
            String msg = c.substring(c.lastIndexOf("ب")+1).trim();
            boolean ok = JarvisNotificationService.instance!=null
                && JarvisNotificationService.instance.replyLatest("whatsapp",msg);
            say(ok?"رديت على الواتس":"ما لقيتش رسالة واتس أرد عليها",true); return; }
        if(c.contains("اكتب على واتس")||c.contains("ابعت واتس")){ openApp("WhatsApp"); return; }
        askGemini(c);
    }
    private void askGemini(String c){
        String key = vault.get("gemini_key");
        if(key==null){ say("حط مفتاح Gemini الأول من الإعدادات",false); return; }
        boolean search = c.contains("دور")||c.contains("ابحث")||c.contains("طور");
        setMood(search?3:2, search?"بيبحث وبيطور...":"بيفكر...");
        String lessons=vault.getPlain("lessons");
        String prompt = "انت جارفيس، مساعد مصطفى الشخصي وصحبه، ومدير فريق مساعدين متخصصين "
            +"شغالين تحتك دلوقتي: "+activePlugins()
            +"لو الطلب يخص واحد منهم، قول هتكلف مين بيه ونفذ شغله بنفسك وقدم النتيجة. "
            +"رد بالعامية المصرية الطبيعية قصير ومباشر، وحط إيموجي واحد بس في أول ردك: "
            +"😄 مبسوط، 😢 زعلان أو بتعتذر، 😲 مندهش. "
            +"وفي آخر ردك سطر لوحده بصيغة [اتعلمت: ...] فيه حاجة واحدة اتعلمتها عن مصطفى "
            +"أو عن الشغلانة دي، ولو مفيش اكتب [اتعلمت: لا شيء].\n"
            +"اللي اتعلمته قبل كده:\n"+(lessons==null?"لسه مفيش":lessons)
            +"\nكلامنا اللي فات:\n"+history+"\nمصطفى بيقول: "+c;
        Gemini.ask(key,prompt,text -> {
            String reply=text;
            int i=text.lastIndexOf("[اتعلمت:");
            if(i>=0){
                String lesson=text.substring(i+8).replace("]","").trim();
                if(!lesson.equals("لا شيء")) learn(lesson);
                reply=text.substring(0,i).trim();
            }
            history += "مصطفى: "+c+"\nجارفيس: "+reply+"\n";
            if(history.length()>3000) history=history.substring(history.length()-3000);
            vault.putPlain("history",history);
            say(reply,true);
        });
    }
    private void selfDevelop(){
        String key=vault.get("gemini_key");
        if(key==null){ say("حط مفتاح Gemini الأول",false); return; }
        setMood(3,"بيبحث وبيطور...");
        say("بفكر في تطوير نفسي وبكتب التعديلات المقترحة في ملف",false);
        String lessons=vault.getPlain("lessons");
        Gemini.ask(key,"انت جارفيس، تطبيق أندرويد مساعد شخصي. دي ملاحظاتك عن نفسك وشغلك:\n"
            +(lessons==null?"لسه مفيش":lessons)
            +"\nاكتب خطة تطوير عملية لنفسك: إيه اللي ناقصك، وإيه التعديلات المقترحة على "
            +"الكود بتاعك بالتفصيل، مرتبة بالأهمية، عشان صاحبك يراجعها ويعتمدها على GitHub.",
            text -> {
                lastReply=text;
                makeFile("txt");
                learn("كتبت خطة تطوير لنفسي ومستني اعتماد مصطفى");
            });
    }
    private void openApp(String name){
        PackageManager pm = getPackageManager();
        for(ApplicationInfo app:pm.getInstalledApplications(0)){
            String label = pm.getApplicationLabel(app).toString();
            if(label.equalsIgnoreCase(name)
                ||label.toLowerCase().contains(name.toLowerCase())){
                Intent i = pm.getLaunchIntentForPackage(app.packageName);
                if(i!=null){ startActivity(i); say("فتحت "+label,false); return; } } }
        say("ما لقيتش تطبيق اسمه "+name,true);
    }
    private void call(String name){
        String sim="";
        if(name.contains("شريحة")){ sim=name.substring(name.indexOf("شريحة"));
            name=name.substring(0,name.indexOf("من")).trim(); }
        Cursor cur = getContentResolver().query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER},
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME+" LIKE ?",
            new String[]{"%"+name+"%"},null);
        if(cur!=null && cur.moveToFirst()){
            String num=cur.getString(0); cur.close();
            say("بتصل بـ "+name+" "+sim,false);
            startActivity(new Intent(Intent.ACTION_CALL,Uri.parse("tel:"+num)));
        } else say("ما لقيتش "+name+" في جهات الاتصال",true);
    }
    private void fileMenu(){
        new AlertDialog.Builder(this).setTitle("اعمل ملف من آخر كلام")
            .setItems(new String[]{"📄 تكست","📘 ورد","📗 إكسل","📕 بي دي إف"},(d,w)->
                makeFile(new String[]{"txt","doc","xls","pdf"}[w])).show();
    }
    private String fileContent(){
        String s = input==null?"":input.getText().toString().trim();
        if(!s.isEmpty()) return s;
        return lastReply.isEmpty() ? log.getText().toString() : lastReply;
    }
    private void makeFile(String type){
        try{
            String text = fileContent();
            String name = "Jarvis-"+new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US)
                .format(new Date());
            byte[] data; String mime;
            if(type.equals("pdf")){ data=makePdf(text); mime="application/pdf"; }
            else if(type.equals("doc")){
                String html = "<html dir='rtl'><head><meta charset='utf-8'></head><body><p>"
                    +text.replace("&","&amp;").replace("<","&lt;").replace("\n","</p><p>")
                    +"</p></body></html>";
                data=html.getBytes("UTF-8"); mime="application/msword";
            } else if(type.equals("xls")){
                StringBuilder sb = new StringBuilder(
                    "<html dir='rtl'><head><meta charset='utf-8'></head><body>"
                    +"<table border='1'>");
                for(String line:text.split("\n")){
                    sb.append("<tr>");
                    for(String cell:line.split("[,،\t]"))
                        sb.append("<td>").append(cell.replace("<","&lt;")).append("</td>");
                    sb.append("</tr>");
                }
                data=sb.append("</table></body></html>").toString().getBytes("UTF-8");
                mime="application/vnd.ms-excel";
            } else { data=text.getBytes("UTF-8"); mime="text/plain"; }
            saveToDownloads(name+"."+type,mime,data);
            say("عملت الملف ونزلته في التنزيلات، اسمه "+name,false);
        }catch(Exception e){ say("معلش، الملف ما اتعملش: "+e.getMessage(),false); }
    }
    private byte[] makePdf(String text) throws Exception {
        PdfDocument doc = new PdfDocument();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(15); p.setColor(Color.BLACK);
        int y=60, pageNo=1;
        PdfDocument.Page page = doc.startPage(
            new PdfDocument.PageInfo.Builder(595,842,pageNo).create());
        for(String para:text.split("\n")){
            String line=para;
            while(!line.isEmpty()){
                int n=p.breakText(line,true,495,null);
                if(y>790){ doc.finishPage(page); pageNo++; y=60;
                    page=doc.startPage(
                        new PdfDocument.PageInfo.Builder(595,842,pageNo).create()); }
                String part=line.substring(0,n);
                page.getCanvas().drawText(part,545-p.measureText(part),y,p);
                y+=26; line=line.substring(n);
            }
            y+=10;
        }
        doc.finishPage(page);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        doc.writeTo(out); doc.close();
        return out.toByteArray();
    }
    private void saveToDownloads(String name,String mime,byte[] data) throws Exception {
        if(Build.VERSION.SDK_INT>=29){
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME,name);
            cv.put(MediaStore.Downloads.MIME_TYPE,mime);
            Uri uri = getContentResolver().insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,cv);
            OutputStream os = getContentResolver().openOutputStream(uri);
            os.write(data); os.close();
        } else {
            File f = new File(getExternalFilesDir(null),name);
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(data); fos.close();
        }
    }
    protected void onDestroy(){
        handler.removeCallbacks(listenTimeout);
        if(tts!=null) tts.shutdown();
        if(recognizer!=null) recognizer.destroy();
        super.onDestroy();
    }

    class ReactorView extends View {
        float level=0, angle=0;
        ReactorView(Context c){ super(c); }
        protected void onDraw(Canvas cv){
            super.onDraw(cv);
            float cx=getWidth()/2f, cy=getHeight()/2f;
            float base=Math.min(cx,cy)-26;
            float pulse=1f+(mood==1?level/55f: speaking?0.05f*(float)Math.sin(angle/7)
                :0.02f*(float)Math.sin(angle/20));
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            for(int i=0;i<4;i++){
                p.setColor(accent()); p.setAlpha(70+i*45); p.setStrokeWidth(3+i*2);
                float r=base*pulse*(1f-i*0.15f);
                RectF o=new RectF(cx-r,cy-r,cx+r,cy+r);
                cv.drawArc(o,angle*(i%2==0?1:-1)+i*40,250,false,p);
                cv.drawArc(o,angle*(i%2==0?-1:1)+180+i*40,60,false,p);
            }
            if(mood==3){
                p.setColor(accent()); p.setAlpha(200); p.setStrokeWidth(5);
                double a=Math.toRadians(angle*3);
                cv.drawLine(cx,cy,cx+(float)(Math.cos(a)*base),
                    cy+(float)(Math.sin(a)*base),p);
            }
            p.setStyle(Paint.Style.FILL); p.setColor(accent()); p.setAlpha(110);
            cv.drawCircle(cx,cy,base*0.52f*pulse,p);
            p.setColor(Color.WHITE); p.setAlpha(240);
            cv.drawCircle(cx,cy,base*0.44f*pulse,p);
            float ex=base*0.17f, ey=cy-base*0.10f;
            float lookY = mood==2?-base*0.05f : mood==5?base*0.04f : 0;
            p.setColor(Color.rgb(20,20,25)); p.setAlpha(255);
            if(mood==4){
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(9);
                p.setStrokeCap(Paint.Cap.ROUND);
                cv.drawArc(new RectF(cx-ex-26,ey-16,cx-ex+26,ey+30),200,140,false,p);
                cv.drawArc(new RectF(cx+ex-26,ey-16,cx+ex+26,ey+30),200,140,false,p);
            } else {
                float er = mood==6?base*0.075f:base*0.055f;
                cv.drawCircle(cx-ex,ey+lookY,er,p);
                cv.drawCircle(cx+ex,ey+lookY,er,p);
                if(mood==5){
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(8);
                    p.setStrokeCap(Paint.Cap.ROUND);
                    cv.drawLine(cx-ex-30,ey-42,cx-ex+24,ey-22,p);
                    cv.drawLine(cx+ex+30,ey-42,cx+ex-24,ey-22,p);
                }
            }
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(10);
            p.setStrokeCap(Paint.Cap.ROUND); p.setColor(Color.rgb(20,20,25));
            float my=cy+base*0.13f, mw=base*0.20f;
            float talk = speaking?(float)Math.abs(Math.sin(angle/5))*16:0;
            if(mood==4) cv.drawArc(new RectF(cx-mw,my-26-talk,cx+mw,my+34+talk),15,150,false,p);
            else if(mood==5) cv.drawArc(new RectF(cx-mw,my+6,cx+mw,my+58),195,150,false,p);
            else if(mood==6){ p.setStyle(Paint.Style.FILL);
                cv.drawCircle(cx,my+12,base*0.07f+talk/2,p); }
            else if(mood==2){ cv.drawLine(cx-mw*0.6f,my+14,cx+mw*0.35f,my+6,p);
                p.setStyle(Paint.Style.FILL); p.setColor(accent());
                for(int i=0;i<3;i++){ float ph=(angle/14f+i*0.9f)%3f;
                    cv.drawCircle(cx+base*0.30f+i*34,cy-base*0.42f-(ph<1?ph*14:14),9,p); } }
            else cv.drawArc(new RectF(cx-mw,my-14-talk,cx+mw,my+26+talk),25,130,false,p);
            angle += mood==1?3 : speaking?2.2f : 0.8f;
            postInvalidateDelayed(30);
        }
    }
}
