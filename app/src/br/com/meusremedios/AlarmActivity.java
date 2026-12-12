package br.com.meusremedios;

import android.app.Activity;
import android.os.Build;
import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;
import android.webkit.WebView;

public class AlarmActivity extends Activity {
    private WebView web;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(0xFFFF7A1A);
        String slot = getIntent().getStringExtra("slot");
        web = Web.make(this, "#alarme-" + (slot == null ? "m" : slot));
        setContentView(web);
    }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        String slot = i.getStringExtra("slot");
        if (web != null && slot != null) web.evaluateJavascript("window.showAlarm&&showAlarm('" + slot.replaceAll("[^a-z]", "") + "')", null);
    }
    @Override public void onBackPressed() { /* não fecha sem escolher */ }
}
