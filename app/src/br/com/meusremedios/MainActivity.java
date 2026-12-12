package br.com.meusremedios;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;

public class MainActivity extends Activity {
    private WebView web;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(0xFF12355B);
        Store.scheduleAll(this);
        web = Web.make(this, "");
        setContentView(web);
    }
    @Override protected void onResume() {
        super.onResume();
        if (web != null) web.evaluateJavascript("window.onResumeApp&&onResumeApp()", null);
    }
    @Override public void onBackPressed() {
        web.evaluateJavascript("window.goBack?goBack():false", v -> { if (!"true".equals(v)) finish(); });
    }
}
