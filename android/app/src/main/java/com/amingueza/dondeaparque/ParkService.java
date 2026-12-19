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
            Notif.askToPark(this);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (running) return START_NOT_STICKY;
        running = true;

        Fixer.get(this, 60_000, loc -> {
            if (loc != null) {
                new Store(this).newSpot(loc, true);
                Notif.parked(this, Zona.hora(System.currentTimeMillis()), Math.round(loc.getAccuracy()));
            } else {
                Notif.show(this, "No he podido guardar dónde has aparcado",
                        "No había señal GPS. Toca aquí para guardarlo a mano.", true);
            }
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        });
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
