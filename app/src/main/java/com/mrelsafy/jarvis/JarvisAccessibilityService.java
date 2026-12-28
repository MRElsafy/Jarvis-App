package com.mrelsafy.jarvis;
import android.accessibilityservice.*;
import android.graphics.Path;
import android.os.Build;
import android.os.Bundle;
import android.view.accessibility.*;
import java.util.List;

public class JarvisAccessibilityService extends AccessibilityService {
    public static JarvisAccessibilityService instance;
    public static String lastPackage = "";
    public static String lastText = "";

    protected void onServiceConnected(){
        instance = this;
    }

    public void onAccessibilityEvent(AccessibilityEvent e){
        if(e == null) return;
        if(e.getPackageName() != null)
            lastPackage = e.getPackageName().toString();
        if(e.getText() != null && !e.getText().isEmpty())
            lastText = e.getText().get(0).toString();
    }

    public void onInterrupt(){}

    public boolean onUnbind(android.content.Intent i){
        instance = null;
        return super.onUnbind(i);
    }

    public void lockScreen(){
        if(Build.VERSION.SDK_INT >= 28)
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }

    public void goHome(){
        performGlobalAction(GLOBAL_ACTION_HOME);
    }

    public void goBack(){
        performGlobalAction(GLOBAL_ACTION_BACK);
    }

    public void recents(){
        performGlobalAction(GLOBAL_ACTION_RECENTS);
    }

    public void notifications(){
        performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
    }

    public void quickSettings(){
        performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS);
    }

    public void screenshot(){
        if(Build.VERSION.SDK_INT >= 28)
            performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT);
    }

    public boolean clickText(String text){
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if(root == null) return false;
        List<AccessibilityNodeInfo> nodes =
            root.findAccessibilityNodeInfosByText(text);
        if(nodes == null) return false;
        for(AccessibilityNodeInfo n : nodes){
            AccessibilityNodeInfo cur = n;
            while(cur != null){
                if(cur.isClickable()){
                    return cur.performAction(
                        AccessibilityNodeInfo.ACTION_CLICK);
                }
                cur = cur.getParent();
            }
        }
        return false;
    }

    public boolean typeText(String text){
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if(root == null) return false;
        AccessibilityNodeInfo focused =
            root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if(focused == null) return false;
        Bundle args = new Bundle();
        args.putCharSequence(
            AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        return focused.performAction(
            AccessibilityNodeInfo.ACTION_SET_TEXT, args);
    }

    public void swipe(float x1, float y1, float x2, float y2){
        Path path = new Path();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        GestureDescription gesture = new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(path, 0, 350))
            .build();
        dispatchGesture(gesture, null, null);
    }

    public void scrollDown(){
        int w = getResources().getDisplayMetrics().widthPixels;
        int h = getResources().getDisplayMetrics().heightPixels;
        swipe(w / 2f, h * 0.75f, w / 2f, h * 0.30f);
    }

    public void scrollUp(){
        int w = getResources().getDisplayMetrics().widthPixels;
        int h = getResources().getDisplayMetrics().heightPixels;
        swipe(w / 2f, h * 0.30f, w / 2f, h * 0.75f);
    }

    public void tap(float x, float y){
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(path, 0, 80))
            .build();
        dispatchGesture(gesture, null, null);
    }
}
