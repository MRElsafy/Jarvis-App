package com.mrelsafy.jarvis;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
public class MainActivity extends Activity {
    WebView web; ValueCallback<Uri[]> fileCb;
    protected void onCreate(Bundle b){
        super.onCreate(b);
        requestPermissions(new String[]{
            "android.permission.CAMERA","android.permission.RECORD_AUDIO",
            "android.permission.ACCESS_FINE_LOCATION","android.permission.POST_NOTIFICATIONS",
            "android.permission.CALL_PHONE","android.permission.READ_CONTACTS","android.permission.SEND_SMS"},1);
        web=new WebView(this);
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false); s.setGeolocationEnabled(true);
        s.setAllowFileAccess(true); s.setAllowContentAccess(true);
        web.setWebChromeClient(new WebChromeClient(){
            public void onPermissionRequest(PermissionRequest r){ runOnUiThread(()->r.grant(r.getResources())); }
            public void onGeolocationPermissionsShowPrompt(String o,GeolocationPermissions.Callback c){ c.invoke(o,true,false); }
            public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams p){
                fileCb=cb; startActivityForResult(p.createIntent(),2); return true; }
        });
        web.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                String u=r.getUrl().toString();
                if(u.startsWith("http")) return false;
                try{ startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u))); }catch(Exception e){}
                return true; }
        });
        setContentView(web);
        web.loadUrl("https://mrelsafy.github.io/Jarvis-Mobile/");
    }
    public void onRequestPermissionsResult(int c,String[] p,int[] g){
        if(checkSelfPermission("android.permission.RECORD_AUDIO")==PackageManager.PERMISSION_GRANTED){
            try{ startForegroundService(new Intent(this,WakeService.class)); }catch(Exception e){}
        }
    }
    protected void onActivityResult(int c,int r,Intent d){
        if(c==2&&fileCb!=null){ fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r,d)); fileCb=null; }
    }
    public void onBackPressed(){ if(web.canGoBack()) web.goBack(); else super.onBackPressed(); }
}
