package br.com.meusremedios;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Dados do app e agendamento dos alarmes. Horários sempre no fuso de Brasília. */
public final class Store {
    public static final ZoneId BR = ZoneId.of("America/Sao_Paulo");
    public static final String[] SLOTS = {"m", "t", "n"};
    static final String CHANNEL = "alarme_remedios_v1";
    static final int RETRY_MIN = 5;          // "Vou tomar" e sem resposta: toca de novo em 5 min
    static final int GIVE_UP_MIN = 180;      // para de insistir 3 h depois do horário

    private Store() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("dados", Context.MODE_PRIVATE);
    }

    public static String defaults() {
        return "{\"slots\":{\"m\":\"08:00\",\"t\":\"13:00\",\"n\":\"19:30\"},\"meds\":["
            + med("benicar", "Benicar", "#d9480f", "m").replace("}", ",\"photo\":\"benicar.jpg\",\"dose\":\"40 mg\"}")
            + "," + med("concor", "Concor", "#1c7ed6", "m").replace("}", ",\"photo\":\"concor.jpg\",\"dose\":\"1,25 mg\"}")
            + "," + med("voextor", "Voextor", "#7048e8", "m").replace("}", ",\"photo\":\"voextor.jpg\",\"dose\":\"10 mg\"}")
            + "," + med("omega_t", "Ômega 3", "#e8a400", "t").replace("}", ",\"photo\":\"omega.jpg\",\"dose\":\"Omegafor Plus\"}")
            + "," + med("omega_n", "Ômega 3", "#e8a400", "n").replace("}", ",\"photo\":\"omega.jpg\",\"dose\":\"Omegafor Plus\"}")
            + "," + med("lipitor", "Lipitor", "#0c8599", "n").replace("}", ",\"photo\":\"lipitor.jpg\",\"dose\":\"20 mg\"}")
            + "," + med("coglive", "Coglive", "#c2255c", "n").replace("}", ",\"photo\":\"coglive.jpg\",\"dose\":\"16 mg\"}")
            + "],\"log\":{}}";
    }

    private static String med(String id, String name, String color, String slot) {
        return "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"color\":\"" + color
            + "\",\"slots\":[\"" + slot + "\"],\"info\":\"" + id.replace("_t", "").replace("_n", "") + "\"}";
    }

    public static String get(Context c) {
        return prefs(c).getString("json", defaults());
    }

    public static void set(Context c, String json) {
        prefs(c).edit().putString("json", json).commit();
    }

    static JSONObject data(Context c) {
        try { return new JSONObject(get(c)); } catch (Exception e) {
            try { return new JSONObject(defaults()); } catch (Exception x) { throw new RuntimeException(x); }
        }
    }

    public static String today() { return LocalDate.now(BR).toString(); }

    static LocalTime slotTime(JSONObject d, String slot) {
        try { return LocalTime.parse(d.getJSONObject("slots").getString(slot)); }
        catch (Exception e) { return slot.equals("m") ? LocalTime.of(8, 0) : slot.equals("t") ? LocalTime.of(13, 0) : LocalTime.of(19, 30); }
    }

    /** Verdadeiro se não há remédio pendente nesse período hoje. */
    static boolean slotDone(Context c, String slot) {
        try {
            JSONObject d = data(c);
            JSONArray meds = d.getJSONArray("meds");
            JSONObject log = d.optJSONObject("log");
            JSONObject day = log == null ? null : log.optJSONObject(today());
            JSONObject rec = day == null ? null : day.optJSONObject(slot);
            int need = 0;
            for (int i = 0; i < meds.length(); i++) {
                JSONObject m = meds.getJSONObject(i);
                JSONArray s = m.getJSONArray("slots");
                boolean has = false;
                for (int k = 0; k < s.length(); k++) if (slot.equals(s.getString(k))) has = true;
                if (!has) continue;
                need++;
                if (rec == null || !rec.has(m.getString("id"))) return false;
            }
            return true;
        } catch (Exception e) { return false; }
    }

    static int idx(String slot) { return slot.equals("m") ? 0 : slot.equals("t") ? 1 : 2; }

    static PendingIntent pi(Context c, String slot, boolean retry) {
        Intent i = new Intent(c, AlarmReceiver.class);
        i.setAction("alarme." + slot + (retry ? ".retry" : ""));
        i.putExtra("slot", slot);
        i.putExtra("retry", retry);
        return PendingIntent.getBroadcast(c, (retry ? 20 : 10) + idx(slot), i,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void setAt(Context c, long when, PendingIntent p) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent open = new Intent(c, MainActivity.class);
        PendingIntent show = PendingIntent.getActivity(c, 99, open, PendingIntent.FLAG_IMMUTABLE);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(when, show), p);
        } catch (SecurityException e) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, p);
        }
    }

    /** Agenda o próximo horário diário de cada período (fuso de Brasília). */
    public static void scheduleAll(Context c) {
        JSONObject d = data(c);
        ZonedDateTime now = ZonedDateTime.now(BR);
        for (String s : SLOTS) {
            ZonedDateTime t = now.with(slotTime(d, s)).withSecond(0).withNano(0);
            if (!t.isAfter(now)) t = t.plusDays(1);
            setAt(c, t.toInstant().toEpochMilli(), pi(c, s, false));
        }
    }

    public static void scheduleRetry(Context c, String slot, int minutes) {
        setAt(c, System.currentTimeMillis() + minutes * 60_000L, pi(c, slot, true));
    }

    public static void cancelRetry(Context c, String slot) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pi(c, slot, true));
    }

    /** Minutos passados desde o horário do período hoje (negativo = ainda não chegou). */
    static long minutesSince(Context c, String slot) {
        ZonedDateTime now = ZonedDateTime.now(BR);
        ZonedDateTime t = now.with(slotTime(data(c), slot)).withSecond(0).withNano(0);
        return java.time.Duration.between(t, now).toMinutes();
    }

    static void ensureChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Alarme dos remédios", NotificationManager.IMPORTANCE_HIGH);
        Uri snd = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (snd == null) snd = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        ch.setSound(snd, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 800, 400, 800, 400, 800});
        ch.setBypassDnd(true);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }

    static String slotName(String s) { return s.equals("m") ? "Manhã" : s.equals("t") ? "Tarde" : "Noite"; }

    /** Toca o alarme: notificação insistente (repete o som) que abre a tela de alarme. */
    static void ring(Context c, String slot) {
        ensureChannel(c);
        Intent a = new Intent(c, AlarmActivity.class);
        a.putExtra("slot", slot);
        a.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent full = PendingIntent.getActivity(c, 30 + idx(slot), a,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        JSONObject d = data(c);
        Notification n = new Notification.Builder(c, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Hora do remédio! " + slotName(slot) + " " + slotTime(d, slot))
            .setContentText("Toque aqui para ver quais remédios tomar")
            .setCategory(Notification.CATEGORY_ALARM)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .setOngoing(true)
            .setAutoCancel(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build();
        n.flags |= Notification.FLAG_INSISTENT;
        c.getSystemService(NotificationManager.class).notify(100 + idx(slot), n);
        try { c.startActivity(a); } catch (Exception ignored) { }
    }

    public static void silence(Context c, String slot) {
        c.getSystemService(NotificationManager.class).cancel(100 + idx(slot));
    }

    public static boolean canFullScreen(Context c) {
        if (Build.VERSION.SDK_INT < 34) return true;
        return c.getSystemService(NotificationManager.class).canUseFullScreenIntent();
    }
}
