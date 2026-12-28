package com.mrelsafy.jarvis;
import android.accessibilityservice.AccessibilityService;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.List;
public class JarvisAccessibilityService extends AccessibilityService {
    public static JarvisAccessibilityService instance;
    protected void onServiceConnected(){ instance=this; }
    public void onAccessibilityEvent(AccessibilityEvent e){}
    public void onInterrupt(){}
    public void onDestroy(){ if(instance==this) instance=null; super.onDestroy(); }
    public boolean lockScreen(){ return performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN); }
    public boolean goHome(){ return performGlobalAction(GLOBAL_ACTION_HOME); }
    public boolean goBack(){ return performGlobalAction(GLOBAL_ACTION_BACK); }
    public boolean clickText(String text){
        AccessibilityNodeInfo root=getRootInActiveWindow(); if(root==null) return false;
        List<AccessibilityNodeInfo> list=root.findAccessibilityNodeInfosByText(text);
        for(AccessibilityNodeInfo n:list){
            AccessibilityNodeInfo cur=n;
            while(cur!=null){ if(cur.isClickable()) return cur.performAction(AccessibilityNodeInfo.ACTION_CLICK); cur=cur.getParent(); }
        }
        return false;
    }
    public boolean typeText(String text){
        AccessibilityNodeInfo root=getRootInActiveWindow(); if(root==null) return false;
        AccessibilityNodeInfo focused=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if(focused==null) return false;
        Bundle b=new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text);
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b);
    }
}
