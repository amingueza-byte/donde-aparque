package com.amingueza.mamaestabien;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

/** Móvil de mamá: muestra el aviso «¿Estás bien?» (notificación + reloj, y la pantalla completa a los 6 s). */
final class Asker {
    static void ask(Context c, long slot, int attempt) {
        Cfg f = new Cfg(c);
        if (f.answered(slot)) return;
        Notif.ask(c, slot);
        if (android.provider.Settings.canDrawOverlays(c)) {
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    if (!new Cfg(c).answered(slot)) {
                        c.startActivity(new Intent(c, AskActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    }
                } catch (Exception ignored) { }
            }, 6_000L);
        }
        if (attempt < Sched.REASK_AT.length) Sched.reask(c, slot, attempt + 1);
    }
}
