package br.com.meusremedios;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.webkit.JavascriptInterface;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/** Ponte entre a tela (HTML) e o Android. */
public class Bridge {
    private final Activity a;
    Bridge(Activity a) { this.a = a; }

    @JavascriptInterface public String getData() { return Store.get(a); }

    @JavascriptInterface public void saveData(String json) {
        Store.set(a, json);
        Store.scheduleAll(a);
        for (String s : Store.SLOTS) if (Store.slotDone(a, s)) { Store.cancelRetry(a, s); Store.silence(a, s); }
    }

    @JavascriptInterface public String clock() {
        return ZonedDateTime.now(Store.BR).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss e"));
    }

    /** "Vou tomar": silencia agora e volta a tocar em 5 minutos. */
    @JavascriptInterface public void willTake(String slot) {
        Store.silence(a, slot);
        Store.scheduleRetry(a, slot, Store.RETRY_MIN);
    }

    @JavascriptInterface public void silence(String slot) { Store.silence(a, slot); }

    @JavascriptInterface public void close() { a.runOnUiThread(a::finish); }

    @JavascriptInterface public void openMain() {
        Intent i = new Intent(a, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        a.startActivity(i);
        a.runOnUiThread(a::finish);
    }

    @JavascriptInterface public boolean notifOk() {
        return Build.VERSION.SDK_INT < 33 || a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    @JavascriptInterface public void askNotif() {
        if (Build.VERSION.SDK_INT >= 33) a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    @JavascriptInterface public boolean fullOk() { return Store.canFullScreen(a); }

    @JavascriptInterface public void askFull() {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + a.getPackageName()));
            a.startActivity(i);
        } catch (Exception e) { openAppSettings(); }
    }

    @JavascriptInterface public boolean batteryOk() {
        PowerManager pm = (PowerManager) a.getSystemService(Context.POWER_SERVICE);
        return pm.isIgnoringBatteryOptimizations(a.getPackageName());
    }

    @JavascriptInterface public void askBattery() {
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + a.getPackageName()));
            a.startActivity(i);
        } catch (Exception e) { openAppSettings(); }
    }

    @JavascriptInterface public void openAppSettings() {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName()));
        a.startActivity(i);
    }

    /** Alarme de teste daqui a 1 minuto (dá tempo de bloquear a tela). */
    @JavascriptInterface public void testAlarm(String slot) {
        Intent i = new Intent(a, AlarmReceiver.class);
        i.setAction("alarme.teste");
        i.putExtra("slot", slot);
        i.putExtra("test", true);
        PendingIntent p = PendingIntent.getBroadcast(a, 40, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Store.setAt(a, System.currentTimeMillis() + 60_000L, p);
    }
}
