package br.com.meusremedios;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String slot = i.getStringExtra("slot");
        boolean retry = i.getBooleanExtra("retry", false);
        if (i.getBooleanExtra("test", false)) { Store.ring(c, slot); return; }
        if (!retry) Store.scheduleAll(c);          // já deixa o de amanhã marcado
        if (slot == null) return;
        if (Store.slotDone(c, slot)) { Store.silence(c, slot); return; }
        long since = Store.minutesSince(c, slot);
        if (retry && (since < 0 || since > Store.GIVE_UP_MIN)) { Store.silence(c, slot); return; }
        Store.ring(c, slot);
        Store.scheduleRetry(c, slot, Store.RETRY_MIN);  // se ninguém responder, toca de novo
    }
}
