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
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private int mood = 0;
    private TextView status, stats, log, moodText;
    private EditText input;
    private Vault vault;
    private TextToSpeech tts;
    private boolean ttsReady, speaking, listening, listenAfterSpeak, conversation;
    private int listenRetries = 0;
    private SpeechRecognizer recognizer;
    private ReactorView reactor;
    private String history = "", lastReply = "";
    private String uploadedName = "", uploadedContent = "";
    private long lastNetBytes = 0, lastNetTime = 0;
    private final Handler handler = new Handler();
    private final String[] themeNames = {"كلاسيك أزرق","أحمر ودهبي","أسود ودهبي","أخضر عسكري","HUD سماوي"};
    private final int[][] themes = {{3,10,18,0,229,255},{18,3,3,255,60,40},
        {5,5,5,255,190,60},{3,14,6,60,255,140},{2,12,16,0,229,255}};
    private final String[] voiceNames = {"راجل وقور","ست","بنت في العشرينات","شاب"};
    private final float[][] voices = {{0.82f,0.95f},{1.1f,1f},{1.32f,1.05f},{1f,1.02f}};
    private final String[] plugins = {"جسر الأتمتة","محلل البيانات","راسم المخططات",
        "ملاحظات المعرفة","مهندس المشاريع","متتبع المهام","ناسخ الاجتماعات",
        "مراسل السوشيال","باحث الويب","مصمم الصور"};
    private int theme(){ return getPreferences(0).getInt("theme",4); }
    private int voice(){ return getPreferences(0).getInt("voice",0); }
    private int accent(){ int[] t=themes[theme()]; return Color.rgb(t[3],t[4],t[5]); }
    private SharedPreferences prefs(){ return getPreferences(0); }
    private void setMood(int m,String txt){ mood=m;
        runOnUiThread(() -> { if(moodText!=null) moodText.setText(txt); }); }

    protected void onCreate(Bundle b){
        super.onCreate(b); vault = new Vault(this);
        getWindow().setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        buildUi();
        tts = new TextToSpeech(this, s -> { ttsReady = s==TextToSpeech.SUCCESS;
            if(ttsReady){ applyVoice(); unlockIfNeeded(); } });
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
            public void onStart(String id){ speaking=true; }
            public void onDone(String id){ speaking=false;
                if(listenAfterSpeak || conversation){ listenAfterSpeak=false;
                    handler.postDelayed(() -> listen(),700); }
                else { setMood(0,"المس الدايرة وكلمني"); startWake(); } }
            public void onError(String id){ speaking=false; startWake(); }
        });
        checkSecurity(); requestPerms(); startStats();
        if(getIntent()!=null && "clap".equals(getIntent().getStringExtra("wake")))
            handler.postDelayed(() -> say("أيوه يا مصطفى، سامعك",true),1200);
    }
    protected void onNewIntent(Intent i){ super.onNewIntent(i); setIntent(i);
        say("أيوه يا مصطفى، سامعك",true); }
    private void applyVoice(){
        int r = tts.setLanguage(new Locale("ar","EG"));
        if(r==TextToSpeech.LANG_MISSING_DATA || r==TextToSpeech.LANG_NOT_SUPPORTED)
            tts.setLanguage(new Locale("ar"));
        float[] v=voices[voice()]; tts.setPitch(v[0]); tts.setSpeechRate(v[1]);
    }

    private void unlockIfNeeded(){
        String pin = prefs().getString("pin",null);
        if(pin==null){ brief(); return; }
        if(Build.VERSION.SDK_INT>=28){
            BiometricPrompt bp = new BiometricPrompt.Builder(this)
                .setTitle("J.A.R.V.I.S").setSubtitle("حط بصمتك عشان أكمل")
                .setNegativeButton("رقم سري", getMainExecutor(),
                    (d,w) -> pinDialog(pin))
                .build();
            bp.authenticate(new CancellationSignal(), getMainExecutor(),
                new BiometricPrompt.AuthenticationCallback(){
                    public void onAuthenticationSucceeded(
                        BiometricPrompt.AuthenticationResult r){ brief(); }
                    public void onAuthenticationError(int e,CharSequence m){ pinDialog(pin); }
                });
        } else pinDialog(pin);
    }
    private void pinDialog(String pin){
        EditText et = new EditText(this);
        et.setInputType(0x00000012); et.setHint("الرقم السري");
        new AlertDialog.Builder(this).setTitle("افتح Jarvis").setView(et)
            .setCancelable(false)
            .setPositiveButton("افتح",(d,w)->{
                if(pin.equals(et.getText().toString())) brief();
                else { Toast.makeText(this,"غلط",Toast.LENGTH_SHORT).show(); pinDialog(pin); } })
            .show();
    }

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
        reactor.setLayoutParams(new LinearLayout.LayoutParams(-1,430));
        reactor.setOnClickListener(v -> {
            if(speaking){ tts.stop(); speaking=false; listenAfterSpeak=false;
                handler.postDelayed(() -> listen(),300); }
            else if(listening){ forceStopListen(); setMood(0,"المس الدايرة وكلمني"); }
            else listen();
        });
        root.addView(reactor);
        moodText = new TextView(this); moodText.setText("المس الدايرة وكلمني");
        moodText.setTextColor(accent()); moodText.setGravity(Gravity.CENTER);
        moodText.setTextSize(17); root.addView(moodText);
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(btn("🎙 كلمني", v -> { listenRetries=0; listen(); }));
        row.addView(btn("💬 محادثة", v -> {
            conversation = !conversation;
            Toast.makeText(this, conversation ?
                "المحادثة المستمرة شغالة، قاطعني بلمس الدايرة" : "وقفت المحادثة",
                Toast.LENGTH_LONG).show();
            if(conversation && !speaking && !listening) listen();
            if(!conversation) listenAfterSpeak=false;
        }));
        row.addView(btn("🤖 مساعدين", v -> agentsMenu()));
        row.addView(btn("⚙ الإعدادات", v -> settings()));
        root.addView(row);
        input = new EditText(this);
        input.setHint("اكتب أو الصق كلامك هنا...");
        input.setTextColor(Color.WHITE); input.setHintTextColor(Color.GRAY);
        input.setFocusable(true); input.setFocusableInTouchMode(true);
        input.setOnClickListener(v -> showKeyboard());
        input.setOnFocusChangeListener((v,has) -> { if(has) showKeyboard(); });
        root.addView(input);
        LinearLayout row2 = new LinearLayout(this); row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(btn("➤ ابعت", v -> {
            String s = input.getText().toString().trim();
            if(!s.isEmpty()){ input.setText(""); handle(s); } }));
        row2.addView(btn("📎 ارفع", v -> openFilePicker()));
        row2.addView(btn("📋 نسخ", v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("jarvis",
                lastReply.isEmpty() ? log.getText().toString() : lastReply));
            Toast.makeText(this,"اتنسخ، الصقه في أي حتة",Toast.LENGTH_SHORT).show(); }));
        row2.addView(btn("📥 لصق", v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if(cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount()>0){
                input.setText(cm.getPrimaryClip().getItemAt(0).coerceToText(this));
                showKeyboard(); } }));
        row2.addView(btn("📁 ملف", v -> fileMenu()));
        root.addView(row2);
        log = new TextView(this); log.setTextColor(Color.LTGRAY); log.setTextSize(15);
        log.setTextIsSelectable(true);
        ScrollView logScroll = new ScrollView(this);
        logScroll.setLayoutParams(new LinearLayout.LayoutParams(-1,0,1));
        logScroll.addView(log); root.addView(logScroll);
        ScrollView page = new ScrollView(this);
        page.setBackgroundColor(Color.rgb(t[0],t[1],t[2]));
        page.addView(root);
        setContentView(page); refreshStatus();
    }
    private void showKeyboard(){
        input.requestFocus();
        InputMethodManager imm =
            (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if(imm != null) imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
    }
    private Button btn(String txt, View.OnClickListener l){
        Button b = new Button(this); b.setText(txt); b.setOnClickListener(l);
        b.setTextColor(accent()); b.setBackgroundColor(Color.argb(45,255,255,255));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,-2,1);
        p.setMargins(5,8,5,8); b.setLayoutParams(p); return b;
    }
    private void openFilePicker(){
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try{ startActivityForResult(i, 77); }
        catch(Exception e){ say("ما عرفتش أفتح منتقي الملفات",false); }
    }
    protected void onActivityResult(int req, int res, Intent data){
        super.onActivityResult(req,res,data);
        if(req==77 && res==RESULT_OK && data!=null && data.getData()!=null){
            setMood(3,"بيقرا الملف...");
            say("بقرا الملف، ثواني",false);
            FileBrain.read(this, data.getData(), (name,content) -> {
                uploadedName = name; uploadedContent = content;
                runOnUiThread(() -> log.setText("📎 "+name+"\n"
                    +content.substring(0,Math.min(600,content.length()))
                    +"...\n\n"+log.getText()));
                say("قريت ملف "+name+"، عايزني ألخصه ولا أحلله ولا أعمل زيه؟",true);
            });
        }
    }
    private void startStats(){
        handler.post(new Runnable(){ public void run(){
            try{
                ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                long used = (mi.totalMem-mi.availMem)/1048576;
                long total = mi.totalMem/1048576;
                long bytes = TrafficStats.getTotalRxBytes()+TrafficStats.getTotalTxBytes();
                long now = System.currentTimeMillis();
                double kbps = lastNetTime==0?0:
                    (bytes-lastNetBytes)/1024.0/((now-lastNetTime)/1000.0);
                lastNetBytes=bytes; lastNetTime=now;
                if(stats!=null) stats.setText("الرام "+used+"/"+total+" ميجا"
                    +"  |  النت "+String.format(Locale.US,"%.0f",kbps)+" كيلو/ث"
                    +"  |  التصفيقة "+(prefs().getBoolean("clap",false)?"شغالة":"مقفولة"));
            }catch(Exception ignored){}
            handler.postDelayed(this,2000);
        }});
    }
    private void settings(){
        new AlertDialog.Builder(this).setTitle("الإعدادات")
            .setItems(new String[]{"🎨 الواجهة","🔊 الصوت","🧩 الإضافات والمساعدين",
                "👏 التصفيقة","🔐 رقم سري وبصمة","⚙ الصلاحيات والتحكم",
                "🔑 مفتاح Gemini","👤 سجلني صاحب الجهاز","👥 المستخدمين",
                "🧠 الذاكرة والمهام","🔔 آخر التنبيهات"},
            (d,w) -> {
                if(w==0) new AlertDialog.Builder(this).setTitle("اختار الواجهة")
                    .setItems(themeNames,(d2,w2)->{
                        prefs().edit().putInt("theme",w2).apply(); buildUi();
                        say("غيرت الواجهة لـ "+themeNames[w2],false); }).show();
                else if(w==1) new AlertDialog.Builder(this).setTitle("اختار الصوت")
                    .setItems(voiceNames,(d2,w2)->{
                        prefs().edit().putInt("voice",w2).apply(); applyVoice();
                        say("تمام يا مصطفى، ده صوتي الجديد، عاجبك كده؟",true); }).show();
                else if(w==2) pluginsMenu();
                else if(w==3){
                    boolean on = !prefs().getBoolean("clap",false);
                    prefs().edit().putBoolean("clap",on).apply();
                    stopWake(); handler.postDelayed(this::startWake,600);
                    say(on?"شغلت التصفيقة، صفق مرتين أصحى":"قفلت التصفيقة، ناديني باسمي بس",false);
                }
                else if(w==4){
                    EditText et=new EditText(this); et.setHint("رقم سري جديد، أو سيبه فاضي للإلغاء");
                    et.setInputType(0x00000012);
                    new AlertDialog.Builder(this).setTitle("القفل").setView(et)
                        .setPositiveButton("احفظ",(d2,w2)->{
                            String p=et.getText().toString().trim();
                            if(p.isEmpty()) prefs().edit().remove("pin").apply();
                            else prefs().edit().putString("pin",p).apply();
                            say(p.isEmpty()?"لغيت القفل":"اتحفظ، هطلب بصمتك أو الرقم كل ما أفتح",false); })
                        .setNegativeButton("إلغاء",null).show();
                }
                else if(w==5) setup();
                else if(w==6) keyDialog();
                else if(w==7) enrollOwner();
                else if(w==8) usersMenu();
                else if(w==9) memoryMenu();
                else showNotifications();
            }).show();
    }
    private void pluginsMenu(){
        boolean[] on = new boolean[plugins.length];
        for(int i=0;i<plugins.length;i++) on[i]=prefs().getBoolean("plugin_"+i,true);
        new AlertDialog.Builder(this).setTitle("الإضافات والمساعدين")
            .setMultiChoiceItems(plugins,on,(d,w,checked)->
                prefs().edit().putBoolean("plugin_"+w,checked).apply())
            .setPositiveButton("تمام",null).show();
    }
    private String enabledPlugins(){
        StringBuilder sb=new StringBuilder();
        for(int i=0;i<plugins.length;i++)
            if(prefs().getBoolean("plugin_"+i,true)) sb.append(plugins[i]).append("، ");
        return sb.toString();
    }
    private void agentsMenu(){
        new AlertDialog.Builder(this).setTitle("المساعدين اللي تحتي")
            .setItems(new String[]{"اعرض المساعدين","ضيف مساعد جديد"},(d,w)->{
                if(w==0){
                    String a=prefs().getString("agents",null);
                    new AlertDialog.Builder(this).setTitle("المساعدين")
                        .setMessage(a==null?"لسه ما عملتش مساعدين، قولي اعمل مساعد اسمه كذا مهمته كذا":a)
                        .setPositiveButton("تمام",null).show();
                } else {
                    EditText et=new EditText(this); et.setHint("مثال: باحث - يدور ويجيب معلومات");
                    new AlertDialog.Builder(this).setTitle("مساعد جديد").setView(et)
                        .setPositiveButton("ضيف",(d2,w2)->addAgent(et.getText().toString().trim()))
                        .setNegativeButton("إلغاء",null).show();
                }
            }).show();
    }
    private void addAgent(String s){
        if(s.isEmpty()) return;
        String old=prefs().getString("agents",null);
        prefs().edit().putString("agents",(old==null?"":old+"\n")+s).apply();
        say("عملت المساعد، بقى تحت إيدي من دلوقتي",false);
    }
    private void memoryMenu(){
        String mem=prefs().getString("memory","فاضية");
        String tasks=prefs().getString("tasks","مفيش مهام");
        String lessons=prefs().getString("lessons","لسه بتعلم");
        new AlertDialog.Builder(this).setTitle("ذاكرتي")
            .setMessage("اللي فاكره عنك:\n"+mem+"\n\nمهامك:\n"+tasks
                +"\n\nاللي اتعلمته بنفسي:\n"+lessons)
            .setPositiveButton("تمام",null)
            .setNegativeButton("امسح الذاكرة",(d,w)->{
                prefs().edit().remove("memory").remove("tasks").remove("lessons").apply();
                say("مسحت ذاكرتي، نبدأ على نضافة",false); })
            .show();
    }
    private void remember(String key,String s){
        String old=prefs().getString(key,null);
        prefs().edit().putString(key,(old==null?"":old+"\n")+"- "+s).apply();
    }
    private void refreshStatus(){
        if(status==null) return;
        boolean acc = JarvisAccessibilityService.instance!=null;
        String owner = vault.getPlain("owner");
        Intent bat = registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = bat==null?-1:bat.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
        String time = new SimpleDateFormat("hh:mm a",new Locale("ar","EG")).format(new Date());
        status.setText(time+" | "+(owner==null?"لسه ما اتسجلتش كصاحب الجهاز":"صاحب الجهاز: "+owner)
            +" | الشحن "+level+"%\nالتحكم: "+(acc?"شغال ✅":"مش مفعل ❌")
            +" | Gemini: "+(vault.get("gemini_key")!=null?"جاهز ✅":"من غير مفتاح ❌"));
    }
    protected void onResume(){ super.onResume(); refreshStatus(); }
    private void requestPerms(){
        List<String> need = new ArrayList<>();
        for(String p : new String[]{Manifest.permission.RECORD_AUDIO,Manifest.permission.CAMERA,
            Manifest.permission.CALL_PHONE,Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_PHONE_STATE,Manifest.permission.ANSWER_PHONE_CALLS})
            if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED) need.add(p);
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!need.isEmpty()) requestPermissions(need.toArray(new String[0]),1); else startWake();
    }
    public void onRequestPermissionsResult(int c,String[] p,int[] r){ startWake(); }
    private void startWake(){
        if(listening || speaking) return;
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) return;
        Intent s = new Intent(this,WakeService.class);
        try{ if(Build.VERSION.SDK_INT>=26) startForegroundService(s); else startService(s); }
        catch(Exception ignored){}
    }
    private void stopWake(){ try{ stopService(new Intent(this,WakeService.class)); }catch(Exception ignored){} }
    private void setup(){
        new AlertDialog.Builder(this).setTitle("إعداد Jarvis")
            .setMessage("فعل خدمة التحكم وبعدها قراءة التنبيهات.")
            .setPositiveButton("التحكم",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
            .setNeutralButton("التنبيهات",(d,w)->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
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
                            vault.putPlain("users",(old==null?"":old+"\n")+et.getText().toString().trim());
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
    private void checkSecurity(){
        for(String p:new String[]{"/system/bin/su","/system/xbin/su","/sbin/su"})
            if(new File(p).exists()){ say("تحذير، الجهاز شكله معموله روت، خلي بالك على بياناتك",false); break; }
    }
    private void brief(){
        Intent bat = registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = bat==null?-1:bat.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
        String time = new SimpleDateFormat("hh:mm a",new Locale("ar","EG")).format(new Date());
        String tasks = prefs().getString("tasks",null);
        setMood(4,"فرحان إنه شافك");
        say("أهلًا بيك يا مصطفى، الساعة "+time+" والشحن "+level+" في المية"
            +(tasks==null?"، ومفيش مهام متسجلة عليك":"، وعندك مهام متسجلة، قولي مهامي أقولها لك")
            +"، أنا جاهز",false);
    }
    private int moodOf(String s){
        if(s.contains("😢")||s.contains("آسف")||s.contains("زعلان")||s.contains("للأسف")
            ||s.contains("معلش")||s.contains("ما لقيتش")) return 5;
        if(s.contains("😲")||s.contains("يا نهار")||s.contains("مش معقول")||s.contains("إيه ده")) return 6;
        if(s.contains("بدور")||s.contains("ببحث")||s.contains("بطور")||s.contains("بجرب")) return 3;
        return 4;
    }
    private String moodName(int m){
        return new String[]{"المس الدايرة وكلمني","سامعك...","بيفكر...","بيبحث وبيطور...",
            "بيتكلم وهو مبسوط","بيتكلم وهو زعلان","بيتكلم وهو مندهش"}[m];
    }
    private void say(String text, boolean thenListen){
        lastReply = text; listenAfterSpeak = thenListen;
        int m = moodOf(text); setMood(m,moodName(m));
        runOnUiThread(() -> { if(log!=null) log.setText(text+"\n\n"+log.getText()); });
        String spoken = text.replaceAll("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]", "")
            .replace("*","").replace("#","").replace("`","");
        if(ttsReady) tts.speak(spoken,TextToSpeech.QUEUE_FLUSH,null,"jarvis");
        else if(thenListen) handler.postDelayed(() -> listen(),800);
    }
    private final Runnable listenTimeout = () -> {
        if(listening){
            forceStopListen();
            setMood(5,"ما سمعتش حاجة، المس الدايرة وكلمني");
            startWake();
        }
    };
    private void forceStopListen(){
        handler.removeCallbacks(listenTimeout);
        listening = false;
        if(recognizer != null){
            try{ recognizer.cancel(); }catch(Exception ignored){}
            try{ recognizer.destroy(); }catch(Exception ignored){}
            recognizer = null;
        }
    }
    private void listen(){
        if(speaking || listening) return;
        stopWake();
        setMood(1,"سامعك...");
        handler.postDelayed(() -> {
            if(speaking || listening) return;
            forceStopListen();
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener(){
                public void onResults(Bundle r){
                    forceStopListen(); listenRetries = 0;
                    ArrayList<String> a = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(a!=null && !a.isEmpty()) handle(a.get(0));
                    else { setMood(0,"المس الدايرة وكلمني"); startWake(); }
                }
                public void onError(int e){
                    forceStopListen();
                    if((e==SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                            || e==SpeechRecognizer.ERROR_CLIENT)
                            && listenRetries < 2){
                        listenRetries++;
                        setMood(1,"ثانية واحدة، بجهز المايك...");
                        handler.postDelayed(() -> listen(), 1300);
                        return;
                    }
                    listenRetries = 0;
                    setMood(5,"ما سمعتكش كويس، المس الدايرة وجرب تاني");
                    if(conversation) handler.postDelayed(() -> listen(),1200);
                    else startWake();
                }
                public void onReadyForSpeech(Bundle p){ setMood(1,"سامعك، اتكلم..."); }
                public void onBeginningOfSpeech(){ setMood(1,"سامعك..."); }
                public void onRmsChanged(float v){ if(reactor!=null) reactor.level=Math.max(0,v); }
                public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){ setMood(2,"بيفكر..."); }
                public void onPartialResults(Bundle p){
                    ArrayList<String> a=p.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(a!=null && !a.isEmpty())
                        runOnUiThread(() -> moodText.setText("سامعك: "+a.get(0)));
                }
                public void onEvent(int t,Bundle p){}
            });
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ar-EG");
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
            listening = true;
            try{ recognizer.startListening(i); }
            catch(Exception e){ forceStopListen(); setMood(5,"المايك مشغول، جرب تاني"); }
            handler.removeCallbacks(listenTimeout);
            handler.postDelayed(listenTimeout,9000);
        },1100);
    }
    private void handle(String cmd){
        runOnUiThread(() -> log.setText("انت: "+cmd+"\n\n"+log.getText()));
        String c = cmd.trim();
        if(c.contains("ارفع ملف")||c.contains("افتح ملف")){
            say("اختار الملف اللي عايزني أشتغل عليه",false);
            handler.postDelayed(this::openFilePicker,900); return; }
        if(c.contains("حلل الملف")||c.contains("لخص الملف")
                ||c.contains("اعمل زيه")||c.contains("اشرح الملف")){
            if(uploadedContent.isEmpty()){
                say("ارفع الملف الأول من زرار ارفع",false);
                handler.postDelayed(this::openFilePicker,1200); return; }
            askGemini(c+"، وحلل البنية والأنماط اللي مبني عليها ونقط القوة والضعف",false); return; }
        if(c.contains("اتعلم ان")||c.contains("افتكر ان")||c.contains("خليك فاكر")){
            String s=c.replace("اتعلم ان","").replace("افتكر ان","").replace("خليك فاكر","").trim();
            remember("memory",s); say("حفظتها في ذاكرتي، مش هنساها",true); return; }
        if(c.contains("ضيف مهمة")||c.contains("سجل مهمة")){
            String s=c.replace("ضيف مهمة","").replace("سجل مهمة","").trim();
            remember("tasks",s); say("سجلت المهمة عند متتبع المهام",true); return; }
        if(c.contains("مهامي")||c.contains("المهام بتاعتي")){
            String t=prefs().getString("tasks",null);
            say(t==null?"مفيش مهام متسجلة عليك":"مهامك: "+t.replace("\n","، "),true); return; }
        if(c.contains("ذاكرتك")||c.contains("فاكر ايه")){
            String m=prefs().getString("memory",null);
            say(m==null?"ذاكرتي لسه فاضية، قولي اتعلم ان كذا وأنا أحفظها"
                :"اللي فاكره عنك: "+m.replace("\n","، "),true); return; }
        if(c.contains("اعمل مساعد")||c.contains("ضيف مساعد")){
            addAgent(c.replace("اعمل مساعد","").replace("ضيف مساعد","").trim());
            listenAfterSpeak=true; return; }
        if(c.contains("المساعدين بتوعك")||c.contains("مساعدينك")){
            String a=prefs().getString("agents",null);
            say(a==null?"لسه ما عملتش مساعدين مخصوصين، بس إضافاتي شغالة: "+enabledPlugins()
                :"مساعديني: "+a.replace("\n","، "),true); return; }
        if(c.contains("شغل التصفيقة")||c.contains("فعل التصفيقة")){
            prefs().edit().putBoolean("clap",true).apply();
            say("شغلت التصفيقة، صفق مرتين أصحى",false); return; }
        if(c.contains("اقفل التصفيقة")||c.contains("الغي التصفيقة")){
            prefs().edit().putBoolean("clap",false).apply();
            say("قفلت التصفيقة، ناديني باسمي بس",false); return; }
        if(c.contains("طور نفسك")||c.contains("طور من نفسك")){
            askGemini("راجع قدراتك وذاكرتك ودروسك، واقترح تطوير واحد عملي لنفسك مع كود جافا جاهز، واشرح فايدته باختصار.",true); return; }
        if(c.contains("ملف")){
            if(c.contains("بي دي")||c.contains("pdf")){ makeFile("pdf"); return; }
            if(c.contains("ورد")||c.contains("word")){ makeFile("doc"); return; }
            if(c.contains("اكسل")||c.contains("إكسل")||c.contains("excel")){ makeFile("xls"); return; }
            if(c.contains("تكست")||c.contains("نص")){ makeFile("txt"); return; }
        }
        if(c.contains("اقفل الشاشة")){
            if(JarvisAccessibilityService.instance!=null) JarvisAccessibilityService.instance.lockScreen();
            else say("فعل التحكم الأول من الإعداد",false); return; }
        if(c.contains("الشاشة الرئيسية")||c.contains("روح هوم")){
            if(JarvisAccessibilityService.instance!=null) JarvisAccessibilityService.instance.goHome();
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
        askGemini(c,false);
    }
    private void askGemini(String c, boolean saveAsFile){
        String key = vault.get("gemini_key");
        if(key==null){ say("حط مفتاح Gemini الأول من الإعدادات",false); return; }
        boolean search = c.contains("دور")||c.contains("ابحث")||c.contains("طور")
            ||c.contains("جرب")||c.contains("حلل");
        setMood(search?3:2, search?"بيبحث وبيطور...":"بيفكر...");
        String prompt = "انت جارفيس، صاحب مصطفى ومساعده الشخصي، وتحتك مساعدين متخصصين بتوزع عليهم الشغل وتراجع نتايجهم. "
            +"اتكلم بالعامية المصرية بتاعة الشارع زي ما المصريين بيتكلموا مع صحابهم بالظبط، "
            +"ممنوع الفصحى نهائيًا وممنوع كلمات زي: حسنًا، بالتأكيد، سوف، لقد، هذا، ذلك، يجب، يمكنني، أستطيع، مرحبًا، شكرًا لك. "
            +"قول بدلها: تمام، أكيد، هعمل، ده، كده، لازم، أقدر، أهلًا، تسلم. "
            +"مثال على أسلوبك: أيوه يا مصطفى، خلصتها لك، عايز حاجة تانية؟ "
            +"ردك قصير ومباشر إلا لو طلب كود أو تحليل طويل فاكتبه كامل ومنظم. "
            +"حط إيموجي واحد بس في أول ردك: 😄 لو مبسوط، 😢 لو زعلان أو بتعتذر، 😲 لو مندهش. "
            +"لو اتعلمت حاجة جديدة، اختم ردك بسطر يبدأ بـ [درس] وبعده الدرس باختصار.\n"
            +"إضافاتك الشغالة: "+enabledPlugins()
            +"\nمساعدينك: "+prefs().getString("agents","مفيش لسه")
            +"\nذاكرتك عن مصطفى:\n"+prefs().getString("memory","فاضية")
            +"\nمهام مصطفى:\n"+prefs().getString("tasks","مفيش")
            +"\nدروس اتعلمتها بنفسك:\n"+prefs().getString("lessons","لسه")
            +(uploadedContent.isEmpty()?"":"\nالملف اللي مصطفى رفعه واسمه "+uploadedName+":\n"+uploadedContent)
            +"\nكلامنا اللي فات:\n"+history
            +"\nمصطفى بيقول: "+c;
        Gemini.ask(key,prompt,text -> {
            String clean=text;
            int i=text.indexOf("[درس]");
            if(i>=0){ remember("lessons",text.substring(i+5).trim()); clean=text.substring(0,i).trim(); }
            history += "مصطفى: "+c+"\nجارفيس: "+clean+"\n";
            if(history.length()>3000) history=history.substring(history.length()-3000);
            if(saveAsFile){ lastReply=clean; makeFile("txt"); }
            say(clean,true);
        });
    }
    private void openApp(String name){
        PackageManager pm = getPackageManager();
        for(ApplicationInfo app:pm.getInstalledApplications(0)){
            String label = pm.getApplicationLabel(app).toString();
            if(label.equalsIgnoreCase(name)||label.toLowerCase().contains(name.toLowerCase())){
                Intent i = pm.getLaunchIntentForPackage(app.packageName);
                if(i!=null){ startActivity(i); say("فتحت "+label,false); return; } } }
        say("ما لقيتش تطبيق اسمه "+name,true);
    }
    private void call(String name){
        String sim="";
        if(name.contains("شريحة")){ sim=name.substring(name.indexOf("شريحة"));
            name=name.substring(0,name.indexOf("من")).trim(); }
        Cursor cur = getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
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
            String name = "Jarvis-"+new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(new Date());
            byte[] data; String mime;
            if(type.equals("pdf")){ data=makePdf(text); mime="application/pdf"; }
            else if(type.equals("doc")){
                String html = "<html dir='rtl'><head><meta charset='utf-8'></head><body><p>"
                    +text.replace("&","&amp;").replace("<","&lt;").replace("\n","</p><p>")+"</p></body></html>";
                data=html.getBytes("UTF-8"); mime="application/msword";
            } else if(type.equals("xls")){
                StringBuilder sb = new StringBuilder("<html dir='rtl'><head><meta charset='utf-8'></head><body><table border='1'>");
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
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(595,842,pageNo).create());
        for(String para:text.split("\n")){
            String line=para;
            while(!line.isEmpty()){
                int n=p.breakText(line,true,495,null);
                if(y>790){ doc.finishPage(page); pageNo++; y=60;
                    page=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,pageNo).create()); }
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
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,cv);
            OutputStream os = getContentResolver().openOutputStream(uri);
            os.write(data); os.close();
        } else {
            File f = new File(getExternalFilesDir(null),name);
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(data); fos.close();
        }
    }
    protected void onDestroy(){
        forceStopListen();
        if(tts!=null) tts.shutdown();
        super.onDestroy();
    }
    class ReactorView extends View {
        float level=0, angle=0;
        ReactorView(Context c){ super(c); }
        protected void onDraw(Canvas cv){
            super.onDraw(cv);
            float cx=getWidth()/2f, cy=getHeight()/2f;
            float base=Math.min(cx,cy)-26;
            float pulse=1f+(mood==1?level/55f: speaking?0.05f*(float)Math.sin(angle/7):0.02f*(float)Math.sin(angle/20));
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
                cv.drawLine(cx,cy,cx+(float)(Math.cos(a)*base),cy+(float)(Math.sin(a)*base),p);
            }
            p.setStyle(Paint.Style.FILL); p.setColor(accent()); p.setAlpha(110);
            cv.drawCircle(cx,cy,base*0.52f*pulse,p);
            p.setColor(Color.WHITE); p.setAlpha(240);
            cv.drawCircle(cx,cy,base*0.44f*pulse,p);
            float ex=base*0.17f, ey=cy-base*0.10f;
            float lookY = mood==2?-base*0.05f : mood==5?base*0.04f : 0;
            p.setColor(Color.rgb(20,20,25)); p.setAlpha(255);
            if(mood==4){
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(9); p.setStrokeCap(Paint.Cap.ROUND);
                cv.drawArc(new RectF(cx-ex-26,ey-16,cx-ex+26,ey+30),200,140,false,p);
                cv.drawArc(new RectF(cx+ex-26,ey-16,cx+ex+26,ey+30),200,140,false,p);
            } else {
                float er = mood==6?base*0.075f:base*0.055f;
                cv.drawCircle(cx-ex,ey+lookY,er,p);
                cv.drawCircle(cx+ex,ey+lookY,er,p);
                if(mood==5){
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(8); p.setStrokeCap(Paint.Cap.ROUND);
                    cv.drawLine(cx-ex-30,ey-42,cx-ex+24,ey-22,p);
                    cv.drawLine(cx+ex+30,ey-42,cx+ex-24,ey-22,p);
                }
            }
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(10); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(Color.rgb(20,20,25));
            float my=cy+base*0.13f, mw=base*0.20f;
            float talk = speaking?(float)Math.abs(Math.sin(angle/5))*16:0;
            if(mood==4) cv.drawArc(new RectF(cx-mw,my-26-talk,cx+mw,my+34+talk),15,150,false,p);
            else if(mood==5) cv.drawArc(new RectF(cx-mw,my+6,cx+mw,my+58),195,150,false,p);
            else if(mood==6){ p.setStyle(Paint.Style.FILL); cv.drawCircle(cx,my+12,base*0.07f+talk/2,p); }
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
