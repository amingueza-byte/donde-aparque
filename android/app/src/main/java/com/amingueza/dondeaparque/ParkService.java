package com.amingueza.dondeaparque;

import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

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

        Fixer.get(this, 30_000, loc -> {
            if (loc != null) {
                new Store(this).saveSpot(loc, true);
                String hora = new SimpleDateFormat("HH:mm", new Locale("es", "ES")).format(new Date());
                Notif.show(this, "Coche aparcado a las " + hora,
                        "He guardado dónde lo has dejado (precisión " + Math.round(loc.getAccuracy()) + " m). Toca para verlo.", false);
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
