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
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(3,10,18));
        root.setPadding(40,60,40,40);
        TextView title=new TextView(this);
        title.setText("J.A.R.V.I.S"); title.setTextColor(Color.CYAN);
        title.setTextSize(34); title.setGravity(Gravity.CENTER);
        root.addView(title);
        status=new TextView(this); status.setTextColor(Color.WHITE);
        status.setGravity(Gravity.CENTER); status.setTextSize(16);
        root.addView(status);
        root.addView(btn("🎙 كلمني",v->listen()));
        root.addView(btn("⚙ إعداد الصلاحيات وAccessibility",v->setup()));
        root.addView(btn("🔑 مفتاح Gemini",v->keyDialog()));
        root.addView(btn("👤 سجلني صاحب الجهاز",v->enrollOwner()));
        root.addView(btn("👥 ضيف مستخدم",v->addUser()));
        root.addView(btn("🔔 آخر التنبيهات",v->showNotifications()));
        log=new TextView(this); log.setTextColor(Color.LTGRAY); log.setTextSize(15);
        ScrollView sv=new ScrollView(this); sv.addView(log); root.addView(sv);
        setContentView(root);
        refreshStatus();
    }
    private Button btn(String t,android.view.View.OnClickListener l){
        Button b=new Button(this); b.setText(t); b.setOnClickListener(l);
        b.setTextColor(Color.CYAN); b.setBackgroundColor(Color.rgb(8,30,45));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.setMargins(0,12,0,12); b.setLayoutParams(p); return b;
    }
    private void refreshStatus(){
        boolean acc=JarvisAccessibilityService.instance!=null;
        String owner=vault.getPlain("owner");
        status.setText((owner==null?"لسه ما اتسجلتش كصاحب الجهاز":"صاحب الجهاز: "+owner)
            +"\nالتحكم في التطبيقات: "+(acc?"شغال ✅":"مش مفعل ❌")
            +"\nGemini: "+(vault.get("gemini_key")!=null?"جاهز ✅":"من غير مفتاح ❌"));
    }
    protected void onResume(){ super.onResume(); refreshStatus(); }    private void requestPerms(){
        List<String> need=new ArrayList<>();
        String[] perms={Manifest.permission.RECORD_AUDIO,Manifest.permission.CAMERA,
            Manifest.permission.CALL_PHONE,Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_PHONE_STATE};
        for(String p:perms) if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED) need.add(p);
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!need.isEmpty()) requestPermissions(need.toArray(new String[0]),1);
        else startWake();
    }
    public void onRequestPermissionsResult(int c,String[] p,int[] r){ startWake(); }
    private void startWake(){
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) return;
        Intent s=new Intent(this,WakeService.class);
        if(Build.VERSION.SDK_INT>=26) startForegroundService(s); else startService(s);
    }
    private void setup(){
        new AlertDialog.Builder(this).setTitle("إعداد Jarvis")
            .setMessage("هنفعل خدمة التحكم Accessibility وبعدها قراءة التنبيهات، كل واحدة هتفتح صفحتها وترجع.")
            .setPositiveButton("فعل Accessibility",(d,w)->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
            .setNeutralButton("فعل التنبيهات",(d,w)->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
            .setNegativeButton("بعدين",null).show();
    }
    private void keyDialog(){
        EditText et=new EditText(this); et.setHint("الصق مفتاح Gemini هنا");
        new AlertDialog.Builder(this).setTitle("مفتاح Gemini").setView(et)
            .setPositiveButton("احفظ مشفر",(d,w)->{
                vault.put("gemini_key",et.getText().toString().trim());
                refreshStatus(); say("اتحفظ المفتاح مشفر على جهازك"); })
            .setNegativeButton("إلغاء",null).show();
    }
    private void enrollOwner(){
        EditText et=new EditText(this); et.setHint("اسمك");
        new AlertDialog.Builder(this).setTitle("تسجيل صاحب الجهاز").setView(et)
            .setPositiveButton("سجل",(d,w)->{
                vault.putPlain("owner",et.getText().toString().trim());
                refreshStatus(); say("اتسجلت صاحب الجهاز، الأوامر الحساسة ليك انت بس"); })
            .setNegativeButton("إلغاء",null).show();
    }
    private void addUser(){
        EditText et=new EditText(this); et.setHint("اسم المستخدم وصلاحيته، مثال: أحمد - عادي");
        new AlertDialog.Builder(this).setTitle("إضافة مستخدم").setView(et)
            .setPositiveButton("ضيف",(d,w)->{
                String old=vault.getPlain("users");
                vault.putPlain("users",(old==null?"":old+"\n")+et.getText().toString().trim());
                say("اتضاف المستخدم"); showUsers(); })
            .setNeutralButton("اعرض المستخدمين",(d,w)->showUsers())
            .setNegativeButton("إلغاء",null).show();
    }
    private void showUsers(){
        String u=vault.getPlain("users");
        new AlertDialog.Builder(this).setTitle("المستخدمين")
            .setMessage(u==null?"مفيش مستخدمين لسه":u)
            .setPositiveButton("تمام",null).show();
    }
    private void showNotifications(){
        StringBuilder sb=new StringBuilder();
        synchronized(JarvisNotificationService.last){
            for(String s:JarvisNotificationService.last) sb.append(s).append("\n\n");
        }
        new AlertDialog.Builder(this).setTitle("آخر التنبيهات")
            .setMessage(sb.length()==0?"مفيش تنبيهات، فعل خدمة التنبيهات من الإعداد":sb.toString())
            .setPositiveButton("تمام",null).show();
    }
    private void checkSecurity(){
        String[] paths={"/system/bin/su","/system/xbin/su","/sbin/su"};
        for(String p:paths) if(new File(p).exists()){
            say("تحذير، الجهاز شكله معموله روت، خلي بالك على بياناتك"); break;
        }
    }
    private void brief(){
        Intent bat=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level=bat==null?-1:bat.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
        String time=new SimpleDateFormat("hh:mm a",new Locale("ar","EG")).format(new Date());
        say("صباح الخير يا مصطفى، الساعة "+time+" والشحن "+level+" في المية");
    }
    private void say(String text){
        runOnUiThread(()->{ log.setText(text+"\n\n"+log.getText());
            if(ttsReady) tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,"jarvis"); });
    }
    private void listen(){
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ar-EG");
        i.putExtra(RecognizerIntent.EXTRA_PROMPT,"قول يا مصطفى");
        try{ startActivityForResult(i,2); }
        catch(Exception e){ Toast.makeText(this,"خدمة التعرف على الصوت مش متاحة",Toast.LENGTH_LONG).show(); }
    }
    protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);
        if(req==2 && res==RESULT_OK && data!=null){
            ArrayList<String> r=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if(r!=null && !r.isEmpty()) handle(r.get(0));
        }
    }
    private void handle(String cmd){
        say("سمعتك: "+cmd);
        String c=cmd.trim();
        if(c.contains("اقفل الشاشة")){
            if(JarvisAccessibilityService.instance!=null) JarvisAccessibilityService.instance.lockScreen();
            else say("فعل Accessibility الأول من الإعداد"); return;
        }
        if(c.contains("الشاشة الرئيسية")||c.contains("روح هوم")){
            if(JarvisAccessibilityService.instance!=null) JarvisAccessibilityService.instance.goHome(); return;
        }
        if(c.startsWith("افتح ")){ openApp(c.substring(5).trim()); return; }
        if(c.startsWith("اتصل ب")){ call(c.substring(6).trim()); return; }
        if(c.contains("رد على واتس")||c.contains("رد على الواتس")){
            String msg=c.substring(c.lastIndexOf("ب")+1).trim();
            boolean ok=JarvisNotificationService.instance!=null
                && JarvisNotificationService.instance.replyLatest("whatsapp",msg);
            say(ok?"رديت على الواتس":"ما لقيتش رسالة واتس أرد عليها"); return;
        }
        if(c.contains("اكتب على واتس")||c.contains("ابعت واتس")){
            openApp("WhatsApp");
            say("فتحت الواتس، قول اسم اللي هتبعتله"); return;
        }
        String key=vault.get("gemini_key");
        if(key==null){ say("حط مفتاح Gemini الأول من زرار المفتاح"); return; }
        say("بفكر");
        Gemini.ask(key,c,text->say(text));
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
        String sim="";
        if(name.contains("شريحة")){ sim=name.substring(name.indexOf("شريحة")); name=name.substring(0,name.indexOf("من")).trim(); }
        Cursor cur=getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER},
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME+" LIKE ?",
            new String[]{"%"+name+"%"},null);
        if(cur!=null && cur.moveToFirst()){
            String num=cur.getString(0); cur.close();
            say("بتصل بـ "+name+" "+sim);
            startActivity(new Intent(Intent.ACTION_CALL,Uri.parse("tel:"+num)));
        } else say("ما لقيتش "+name+" في جهات الاتصال");
    }
    protected void onDestroy(){ if(tts!=null) tts.shutdown(); super.onDestroy(); }
}
