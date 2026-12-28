package com.mrelsafy.jarvis;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.webkit.*;
public class MainActivity extends Activity {
    WebView web;
    protected void onCreate(Bundle b){
        super.onCreate(b);
        requestPermissions(new String[]{"android.permission.RECORD_AUDIO","android.permission.POST_NOTIFICATIONS"},1);
        web=new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setMediaPlaybackRequiresUserGesture(false);
        web.setWebChromeClient(new WebChromeClient(){
            public void onPermissionRequest(PermissionRequest r){ r.grant(r.getResources()); }
        });
        web.setWebViewClient(new WebViewClient());
        setContentView(web);
        web.loadUrl("https://mrelsafy.github.io/Jarvis-Mobile/");
        startForegroundService(new Intent(this,WakeService.class));
    }
    public void onBackPressed(){ if(web.canGoBack()) web.goBack(); else super.onBackPressed(); }
}
