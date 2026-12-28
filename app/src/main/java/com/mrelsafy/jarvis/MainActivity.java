package com.mrelsafy.jarvis;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.speech.*;
import android.speech.tts.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private TextView status, log;
    private Vault vault;
    private TextToSpeech tts;
    private boolean ttsReady, speaking, conversation;
    private SpeechRecognizer sr;
    private ReactorView reactor;
    private final Handler h = new Handler(Looper.getMainLooper());
    // 0 ازرق كلاسيك، 1 احمر ودهبي، 2 اسود ودهبي، 3 اخضر عسكري
    private final int[][] THEMES = {
        {Color.rgb(3,10,18), Color.CYAN, Color.rgb(0,120,255)},
        {Color.rgb(18,3,3), Color.rgb(255,60,40), Color.rgb(255,190,0)},
        {Color.BLACK, Color.rgb(255,200,60), Color.rgb(160,110,0)},
        {Color.rgb(2,14,6), Color.rgb(60,255,140), Color.rgb(0,140,70)}
    };
    private int theme;
    private final String[] VOICES = {"راجل وقور زي جارفيس","ست","بنت في العشرينات","شاب"};

    protected void onCreate(Bundle b){
        super.onCreate(b);
        vault = new Vault(this);
        String t = vault.getPlain("theme"); theme = t==null?0:Integer.parseInt(t);
        buildUi();
        tts = new TextToSpeech(this, s -> {
            ttsReady = s==TextToSpeech.SUCCESS;
            if(ttsReady){ tts.setLanguage(new Locale("ar","EG")); applyVoice(); brief(); }
        });
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
            public void onStart(String id){ speaking=true; setState(3); }
            public void onDone(String id){ speaking=false; setState(0);
                if(conversation) h.postDelayed(()->listen(),700); }
            public void onError(String id){ speaking=false; setState(0); }
        });
        initRecognizer();
        checkSecurity(); requestPerms();
        if(getIntent()!=null && "clap".equals(getIntent().getStringExtra("wake")))
            h.postDelayed(()->listen(),800);
    }
    protected void onNewIntent(Intent i){ super.onNewIntent(i); setIntent(i);
        if(tts!=null) tts.stop(); h.postDelayed(()->listen(),400); }

    private void buildUi(){
        int[] c = THEMES[theme];
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(c[0]);
        reactor = new ReactorView(this, c[1], c[2]);
        reactor.setOnClickListener(v -> { // المقاطعة: المس الدايرة وهو بيتكلم
            if(speaking && tts!=null) tts.stop();
            h.postDelayed(()->listen(),250);
        });
        root.addView(reactor, new FrameLayout.LayoutParams(-1,-1));
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL); top.setPadding(40,50,40,0);
        TextView title = new TextView(this);
        title.setText("J.A.R.V.I.S"); title.setTextColor(c[1]);
        title.setTextSize(30); title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.3f); top.addView(title);
        status = new TextView(this); status.setTextColor(Color.WHITE);
        status.setGravity(Gravity.CENTER); status.setTextSize(14); top.addView(status);
        root.addView(top, new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL); bottom.setPadding(40,0,40,50);
        log = new TextView(this); log.setTextColor(Color.LTGRAY);
        log.setTextSize(15); log.setGravity(Gravity.CENTER); log.setMaxLines(3);
        bottom.addView(log);
        LinearLayout row = new LinearLayout(this);
        row.addView(btn("🎙 كلمني", v->listen(), c));
        row.addView(btn("💬 محادثة", v->{ conversation=!conversation;
            toast(conversation?"المحادثة المستمرة شغالة، قاطعني بلمس الدايرة":"وقفت المحادثة");
            if(conversation) listen(); }, c));
        row.addView(btn("⚙ الإعدادات", v->settings(), c));
        bottom.addView(row);
        root.addView(bottom, new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        setContentView(root); refreshStatus();
    }
    private Button btn(String t, View.OnClickListener l, int[] c){
        Button b=new Button(this); b.setText(t); b.setOnClickListener(l);
        b.setTextColor(c[1]); b.setBackgroundColor(Color.argb(60,255,255,255));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);
        p.setMargins(6,16,6,0); b.setLayoutParams(p); return b;
    }
    private void settings(){
        String[] items={"🎨 تغيير الواجهة","🗣 تغيير الصوت","🔐 الصلاحيات وAccessibility",
            "🔑 مفتاح Gemini","👤 سجلني صاحب الجهاز","👥 ضيف مستخدم","🔔 آخر التنبيهات"};
        new AlertDialog.Builder(this).setTitle("إعدادات Jarvis")
            .setItems(items,(d,w)->{
                if(w==0) pickTheme(); else if(w==1) pickVoice();
                else if(w==2) setup(); else if(w==3) keyDialog();
                else if(w==4) enrollOwner(); else if(w==5) addUser();
                else showNotifications();
            }).show();
    }
    private void pickTheme(){
        String[] n={"أزرق كلاسيك","أحمر ودهبي البدلة","أسود ودهبي","أخضر عسكري"};
        new AlertDialog.Builder(this).setTitle("اختار الواجهة")
            .setItems(n,(d,w)->{ theme=w; vault.putPlain("theme",""+w); buildUi(); }).show();
    }
    private void pickVoice(){
        new AlertDialog.Builder(this).setTitle("اختار الصوت")
            .setItems(VOICES,(d,w)->{ vault.putPlain("voice",""+w); applyVoice();
                say("أيوه يا مصطفى، ده صوتي الجديد، عجبك كده؟"); }).show();
    }
    private void applyVoice(){
        if(!ttsReady) return;
        String v=vault.getPlain("voice"); int i=v==null?0:Integer.parseInt(v);
        float[][] pr={{0.75f,0.92f},{1.05f,1.0f},{1.3f,1.05f},{0.95f,1.02f}};
        tts.setPitch(pr[i][0]); tts.setSpeechRate(pr[i][1]);
        try{ for(Voice voice: tts.getVoices()){
            String name=voice.getName().toLowerCase();
            boolean female=name.contains("female")||name.contains("-f")||name.contains("woman");
            if(voice.getLocale().getLanguage().equals("ar") && female==(i==1||i==2)){
                tts.setVoice(voice); break; }
        }}catch(Exception ignored){}
    }
    private void setState(int s){ runOnUiThread(()->{ if(reactor!=null) reactor.state=s; }); }
    private void refreshStatus(){
        boolean acc=JarvisAccessibilityService.instance!=null;
        String owner=vault.getPlain("owner");
        Intent bat=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level=bat==null?-1:bat.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
        status.setText((owner==null?"لسه ما اتسجلتش كصاحب الجهاز":"صاحب الجهاز: "+owner)
            +"  |  الشحن "+level+"٪"
            +"\nالتحكم: "+(acc?"شغال ✅":"مش مفعل ❌")
            +"  |  Gemini: "+(vault.get("gemini_key")!=null?"جاهز ✅":"من غير مفتاح ❌"));
    }
    protected void onResume(){ super.onResume(); refreshStatus(); }
    private void requestPerms(){
        List<String> need=new ArrayList<>();
        String[] perms={Manifest.permission.RECORD_AUDIO,Manifest.permission.CAMERA,
            Manifest.permission.CALL_PHONE,Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_PHONE_STATE};
        for(String p:perms) if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED) need.add(p);
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!need.isEmpty()) requestPermissions(need.toArray(new String[0]),1); else startWake();
    }
    public void onRequestPermissionsResult(int c,String[] p,int[] r){ startWake(); }
    private void startWake(){
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) return;
        Intent s=new Intent(this,WakeService.class);
        if(Build.VERSION.SDK_INT>=26) startForegroundService(s); else startService(s);
    }
    private void setup(){
        new AlertDialog.Builder(this).setTitle("إعداد Jarvis")
            .setMessage("فعل خدمة التحكم وبعدها قراءة التنبيهات.")
            .setPositiveButton("Accessibility",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
            .setNeutralButton("التنبيهات",(d,w)->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
            .setNegativeButton("بعدين",null).show();
    }
    private void keyDialog(){
        EditText et=new EditText(this); et.setHint("الصق مفتاح Gemini هنا");
        new AlertDialog.Builder(this).setTitle("مفتاح Gemini").setView(et)
            .setPositiveButton("احفظ مشفر",(d,w)->{ vault.put("gemini_key",et.getText().toString().trim());
                refreshStatus(); say("اتحفظ المفتاح مشفر على جهازك"); })
            .setNegativeButton("إلغاء",null).show();
    }
    private void enrollOwner(){
        EditText et=new EditText(this); et.setHint("اسمك");
        new AlertDialog.Builder(this).setTitle("تسجيل صاحب الجهاز").setView(et)
            .setPositiveButton("سجل",(d,w)->{ vault.putPlain("owner",et.getText().toString().trim());
                refreshStatus(); say("اتسجلت صاحب الجهاز، الأوامر الحساسة ليك انت بس"); })
            .setNegativeButton("إلغاء",null).show();
    }
    private void addUser(){
        EditText et=new EditText(this); et.setHint("اسم المستخدم وصلاحيته");
        new AlertDialog.Builder(this).setTitle("إضافة مستخدم").setView(et)
            .setPositiveButton("ضيف",(d,w)->{ String old=vault.getPlain("users");
                vault.putPlain("users",(old==null?"":old+"\n")+et.getText().toString().trim());
                say("اتضاف المستخدم"); showUsers(); })
            .setNeutralButton("اعرض المستخدمين",(d,w)->showUsers())
            .setNegativeButton("إلغاء",null).show();
    }
    private void showUsers(){
        String u=vault.getPlain("users");
        new AlertDialog.Builder(this).setTitle("المستخدمين")
            .setMessage(u==null?"مفيش مستخدمين لسه":u).setPositiveButton("تمام",null).show();
    }
    private void showNotifications(){
        StringBuilder sb=new StringBuilder();
        synchronized(JarvisNotificationService.last){
            for(String s:JarvisNotificationService.last) sb.append(s).append("\n\n"); }
        new AlertDialog.Builder(this).setTitle("آخر التنبيهات")
            .setMessage(sb.length()==0?"مفيش تنبيهات، فعل خدمة التنبيهات من الإعداد":sb.toString())
            .setPositiveButton("تمام",null).show();
    }
    private void checkSecurity(){
        for(String p:new String[]{"/system/bin/su","/system/xbin/su","/sbin/su"})
            if(new File(p).exists()){ toast("تحذير: الجهاز شكله معموله روت"); break; }
    }
    private void brief(){
        Intent bat=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level=bat==null?-1:bat.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
        String time=new SimpleDateFormat("hh:mm a",new Locale("ar","EG")).format(new Date());
        say("أهلًا بيك يا مصطفى، الساعة "+time+" والشحن "+level+" في المية، أنا جاهز");
    }
    private void say(String text){
        runOnUiThread(()->{ log.setText(text);
            if(ttsReady) tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,"jarvis"); });
    }
    private void toast(String t){ Toast.makeText(this,t,Toast.LENGTH_LONG).show(); }
    private void initRecognizer(){
        if(!SpeechRecognizer.isRecognitionAvailable(this)) return;
        sr=SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener(){
            public void onReadyForSpeech(Bundle p){ setState(1); log.setText("سامعك..."); }
            public void onBeginningOfSpeech(){}
            public void onRmsChanged(float rms){ if(reactor!=null) reactor.level=Math.max(0,rms); }
            public void onBufferReceived(byte[] b){}
            public void onEndOfSpeech(){ setState(2); }
            public void onError(int e){ setState(0);
                if(conversation && !speaking) h.postDelayed(()->listen(),900); }
            public void onResults(Bundle r){
                ArrayList<String> list=r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if(list!=null && !list.isEmpty()) handle(list.get(0)); else setState(0);
            }
            public void onPartialResults(Bundle r){
                ArrayList<String> list=r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if(list!=null && !list.isEmpty()) log.setText(list.get(0));
            }
            public void onEvent(int t,Bundle p){}
        });
    }
    private void listen(){
        if(speaking) return; // ما يسمعش نفسه وهو بيتكلم
        if(sr==null){ toast("خدمة التعرف على الصوت مش متاحة"); return; }
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ar-EG");
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
        try{ sr.cancel(); sr.startListening(i); }catch(Exception ignored){}
    }
    private void handle(String cmd){
        log.setText("انت: "+cmd);
        String c=cmd.trim();
        if(c.contains("اقفل الشاشة")){
            if(JarvisAccessibilityService.instance!=null){ JarvisAccessibilityService.instance.lockScreen(); }
            else say("فعل Accessibility الأول من الإعدادات"); return;
        }
        if(c.contains("الشاشة الرئيسية")||c.contains("روح هوم")){
            if(JarvisAccessibilityService.instance!=null) JarvisAccessibilityService.instance.goHome(); return;
        }
        if(c.contains("الشحن")||c.contains("البطارية")){ refreshStatus();
            Intent bat=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            say("الشحن "+bat.getIntExtra(BatteryManager.EXTRA_LEVEL,-1)+" في المية يا مصطفى"); return; }
        if(c.contains("الساعة كام")||c.contains("الوقت")){
            say("الساعة "+new SimpleDateFormat("hh:mm a",new Locale("ar","EG")).format(new Date())); return; }
        if(c.contains("التنبيهات")){ showNotifications(); return; }
        if(c.startsWith("افتح ")){ openApp(c.substring(5).trim()); return; }
        if(c.startsWith("اتصل ب")){ call(c.substring(6).trim()); return; }
        if(c.contains("رد على واتس")||c.contains("رد على الواتس")){
            String msg=c.substring(c.lastIndexOf("ب")+1).trim();
            boolean ok=JarvisNotificationService.instance!=null
                && JarvisNotificationService.instance.replyLatest("whatsapp",msg);
            say(ok?"رديت على الواتس":"ما لقيتش رسالة واتس أرد عليها"); return;
        }
        if(c.contains("اكتب على واتس")||c.contains("ابعت واتس")){
            openApp("WhatsApp"); say("فتحت الواتس، قول اسم اللي هتبعتله"); return;
        }
        String key=vault.get("gemini_key");
        if(key==null){ say("حط مفتاح Gemini الأول من الإعدادات"); return; }
        setState(2);
        String prompt="انت جارفيس، مساعد مصطفى الشخصي. رد بالعامية المصرية بس، "
            +"كلامك قصير وطبيعي زي بني آدم بيكلم صاحبه، من غير فصحى ومن غير قوائم. "
            +"هو قال: "+c;
        Gemini.ask(key,prompt,text->say(text));
    }
    private void openApp(String name){
        PackageManager pm=getPackageManager();
        for(ApplicationInfo app:pm.getInstalledApplications(0)){
            String label=pm.getApplicationLabel(app).toString();
            if(label.equalsIgnoreCase(name)||label.toLowerCase().contains(name.toLowerCase())){
                Intent i=pm.getLaunchIntentForPackage(app.packageName);
                if(i!=null){ startActivity(i); say("فتحت "+label); return; }
            }
        }
        say("ما لقيتش تطبيق اسمه "+name);
    }
    private void call(String name){
        Cursor cur=getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER},
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME+" LIKE ?",
            new String[]{"%"+name+"%"},null);
        if(cur!=null && cur.moveToFirst()){
            String num=cur.getString(0); cur.close();
            say("بتصل بـ "+name);
            startActivity(new Intent(Intent.ACTION_CALL,Uri.parse("tel:"+num)));
        } else say("ما لقيتش "+name+" في جهات الاتصال");
    }
    protected void onDestroy(){ if(tts!=null) tts.shutdown();
        if(sr!=null) sr.destroy(); super.onDestroy(); }

    // دايرة الـ Arc Reactor
    static class ReactorView extends View {
        int state=0; float level=0; private final int main, second;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        ReactorView(Context ctx,int m,int s){ super(ctx); main=m; second=s; }
        protected void onDraw(Canvas cv){
            float cx=getWidth()/2f, cy=getHeight()/2f;
            float base=Math.min(getWidth(),getHeight())*0.30f;
            float t=System.currentTimeMillis()/1000f;
            float pulse=1f+0.04f*(float)Math.sin(t*3)
                +(state==1?Math.min(level,10)/90f:0)+(state==3?0.05f*(float)Math.sin(t*14):0);
            p.setStyle(Paint.Style.STROKE);
            for(int i=0;i<4;i++){
                p.setColor(i%2==0?main:second);
                p.setAlpha(70+i*45); p.setStrokeWidth(3+i*2);
                float r=base*pulse*(0.55f+i*0.22f);
                float start=(t*(i%2==0?28:-20)+i*70)%360;
                cv.drawArc(cx-r,cy-r,cx+r,cy+r,start,250,false,p);
            }
            p.setStyle(Paint.Style.FILL); p.setColor(main); p.setAlpha(50);
            cv.drawCircle(cx,cy,base*0.42f*pulse,p);
            p.setAlpha(255); p.setColor(Color.WHITE);
            cv.drawCircle(cx,cy,base*0.20f*pulse,p);
            p.setColor(main); p.setTextSize(34); p.setTextAlign(Paint.Align.CENTER);
            String s=state==1?"سامعك":state==2?"بفكر":state==3?"بيتكلم":"المس الدايرة وكلمني";
            cv.drawText(s,cx,cy+base*1.25f,p);
            postInvalidateDelayed(33);
        }
    }
}
