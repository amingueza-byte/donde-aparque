package com.amingueza.mamaestabien;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.io.IOException;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String a = intent.getAction();
        if (a == null) return;
        Cfg f = new Cfg(c);
        long slot = intent.getLongExtra(Sched.EXTRA_SLOT, 0);

        if (Sched.ACTION_OK.equals(a)) {
            PendingResult pr = goAsync();
            OkSender.send(c, pr::finish);
            return;
        }

        if (Sched.ACTION_ACKCHECK.equals(a)) {
            int step = intent.getIntExtra(Sched.EXTRA_TRY, 0);
            PendingResult pr = goAsync();
            new Thread(() -> {
                try {
                    if (!Sync.pullAck(c)) Sched.ackChecks(c, step + 1);
                } finally {
                    pr.finish();
                }
            }).start();
            return;
        }

        if (Sched.ACTION_ACK.equals(a)) {
            // Mi móvil: botón «Me alegro» de la notificación
            long okTime = intent.getLongExtra(Sched.EXTRA_SLOT, 0);
            PendingResult pr = goAsync();
            new Thread(() -> {
                try {
                    boolean sent = Ntfy.sendAck(f.ackTopic(), f.myName());
                    if (sent) f.setAckedOk(Math.max(okTime, f.lastOk()));
                    Notif.ackSent(c, sent);
                } finally {
                    pr.finish();
                }
            }).start();
            return;
        }

        if (Sched.ACTION_ASK.equals(a)) {
            int attempt = intent.getIntExtra(Sched.EXTRA_TRY, 0);
            if (attempt == 0) Sched.plan(c);                  // deja programado el siguiente aviso
            if (!Cfg.MAMA.equals(f.mode()) || slot == 0) return;
            if (!f.answered(slot)) {
                Notif.ask(c, slot);
                // Con «Mostrar sobre otras apps», la pantalla sale aunque esté usando el móvil
                if (android.provider.Settings.canDrawOverlays(c)) {
                    // Espera 6 s antes de encender la pantalla: da tiempo a que la notificación llegue al reloj
                    PendingResult pr = goAsync();
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                        try {
                            if (!new Cfg(c).answered(slot)) {
                                c.startActivity(new Intent(c, AskActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                            }
                        } catch (Exception ignored) {
                        } finally {
                            pr.finish();
                        }
                    }, 6_000L);
                }
                if (attempt < Sched.REASK_AT.length) Sched.reask(c, slot, attempt + 1);   // insiste a los 2, 15 y 30 min
            }
            return;
        }

        if (Sched.ACTION_CHECK.equals(a)) {
            if (!Cfg.YO.equals(f.mode()) || slot == 0) return;
            PendingResult pr = goAsync();
            new Thread(() -> {
                try {
                    check(c, f, slot);
                } finally {
                    pr.finish();
                }
            }).start();
            return;
        }

        // Reinicio, actualización de la app o cambio de permiso de alarmas
        Sched.plan(c);
    }

    private static void check(Context c, Cfg f, long slot) {
        long now = System.currentTimeMillis();
        long deadline = slot + f.margin() * Cfg.MIN;
        try {
            long ok = Ntfy.lastOkSince(f.topic(), slot - Cfg.EARLY);
            if (ok > 0) {
                f.setLastOk(ok);
                f.setResolved(slot);
                Notif.okReceived(c, ok);
                Sched.plan(c);
            } else if (now >= deadline - 30_000L) {
                f.setResolved(slot);
                f.setAlerted(slot);
                AlertService.start(c, slot);
                Sched.plan(c);
            } else {
                Sched.checkAgain(c, slot, Math.min(now + Sched.CHECK_EVERY, deadline));
            }
        } catch (IOException e) {
            if (now >= deadline - 30_000L) {
                f.setResolved(slot);
                Notif.noInternet(c, slot);
                Sched.plan(c);
            } else {
                Sched.checkAgain(c, slot, Math.min(now + Sched.CHECK_EVERY, deadline));
            }
        }
    }
}
