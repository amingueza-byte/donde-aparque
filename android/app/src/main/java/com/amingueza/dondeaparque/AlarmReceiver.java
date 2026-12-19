package com.amingueza.dondeaparque;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Salta a la hora del aviso (o al reiniciar el móvil, para volver a programarlo). */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        String a = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(a) || "android.intent.action.LOCKED_BOOT_COMPLETED".equals(a)) {
            Zona.reschedule(ctx);
            return;
        }
        if (!Zona.ACTION_FIRE.equals(a)) return;
        Store s = new Store(ctx);
        if (s.zone() == null) return;
        s.alarmDone();
        try {
            ctx.startForegroundService(new Intent(ctx, AlarmService.class));
        } catch (Exception e) {
            Notif.show(ctx, "Atención coche",
                    "Tu tique de " + Zona.nombre(s.zone()) + " caduca a las " + Zona.hora(s.paidUntil()) + ".", false);
        }
    }
}
