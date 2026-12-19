package com.amingueza.dondeaparque;

import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/** Servicio corto: busca la ubicación, la guarda y avisa. */
public class ParkService extends Service {
    private boolean running = false;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(Notif.ID_WORK, Notif.working(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            } else {
                startForeground(Notif.ID_WORK, Notif.working(this));
            }
        } catch (Exception e) {
            new Store(this).addLog("No se pudo buscar la ubicación en segundo plano (" + e.getClass().getSimpleName() + "). ¿Falta «Permitir todo el tiempo»?");
            Notif.askToPark(this);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (running) return START_NOT_STICKY;
        running = true;

        Fixer.get(this, 60_000, loc -> {
            if (loc == null) {
                new Store(this).addLog("Sin señal GPS: no se guardó");
                Notif.show(this, "No he podido guardar dónde has aparcado",
                        "No había señal GPS. Toca aquí para guardarlo a mano.", true);
                finish();
                return;
            }
            Store st = new Store(this);
            st.newSpot(loc, true);
            st.addLog("Guardado automático OK (" + Math.round(loc.getAccuracy()) + " m)");
            final long t = st.time();
            final String hora = Zona.hora(System.currentTimeMillis());
            final int prec = Math.round(loc.getAccuracy());
            final boolean[] sent = {false};
            final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
            // Busca la calle (máx. 8 s) para ponerla en la notificación
            Runnable send = () -> {
                if (sent[0]) return;
                sent[0] = true;
                Notif.parked(this, hora, prec, st.street());
                finish();
            };
            Geo.lookup(this, loc.getLatitude(), loc.getLongitude(), (street, city) -> {
                st.setAddress(t, street, city);
                send.run();
            });
            h.postDelayed(send, 8_000);
        });
        return START_NOT_STICKY;
    }

    private void finish() {
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
