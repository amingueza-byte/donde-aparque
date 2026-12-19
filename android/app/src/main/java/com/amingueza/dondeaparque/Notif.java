package com.amingueza.dondeaparque;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/** Notificaciones de la app. */
final class Notif {
    static final String CH_RESULT = "aparcado";
    static final String CH_WORK = "guardando";
    static final int ID_RESULT = 1;
    static final int ID_WORK = 2;

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel r = new NotificationChannel(CH_RESULT, "Coche aparcado", NotificationManager.IMPORTANCE_DEFAULT);
        r.setDescription("Aviso cuando se guarda dónde has aparcado");
        NotificationChannel w = new NotificationChannel(CH_WORK, "Buscando ubicación", NotificationManager.IMPORTANCE_LOW);
        w.setDescription("Se muestra unos segundos mientras se busca la señal GPS");
        nm.createNotificationChannel(r);
        nm.createNotificationChannel(w);
    }

    static PendingIntent openApp(Context c, boolean park) {
        Intent i = new Intent(c, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (park) i.setAction(MainActivity.ACTION_PARK);
        return PendingIntent.getActivity(c, park ? 1 : 0, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static Notification working(Context c) {
        channels(c);
        return new Notification.Builder(c, CH_WORK)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Guardando dónde has aparcado…")
                .setContentText("Buscando la señal GPS")
                .setOngoing(true)
                .build();
    }

    static void show(Context c, String title, String text, boolean tapToPark) {
        channels(c);
        Notification n = new Notification.Builder(c, CH_RESULT)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(openApp(c, tapToPark))
                .setAutoCancel(true)
                .build();
        c.getSystemService(NotificationManager.class).notify(ID_RESULT, n);
    }

    static void askToPark(Context c) {
        show(c, "¿Has aparcado?", "Toca aquí para guardar dónde has dejado el coche.", true);
    }
}
