package br.com.meusremedios;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

final class Web {
    private Web() {}
    static ValueCallback<Uri[]> pending;
    static final int PICK = 7;
    @SuppressLint("SetJavaScriptEnabled")
    static WebView make(Activity a, String hash) {
        WebView w = new WebView(a);
        w.setBackgroundColor(Color.parseColor("#12355b"));
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setTextZoom(100);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        w.setWebViewClient(new WebViewClient());
        w.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (pending != null) pending.onReceiveValue(null);
                pending = cb;
                try { a.startActivityForResult(p.createIntent(), PICK); }
                catch (Exception e) { pending = null; return false; }
                return true;
            }
        });
        w.addJavascriptInterface(new Bridge(a), "Android");
        w.loadUrl("file:///android_asset/index.html" + hash);
        return w;
    }
}
