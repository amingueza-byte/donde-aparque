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
    static final String CH_ALARM = "atencion_coche";
    static final int ID_RESULT = 1;
    static final int ID_WORK = 2;
    static final int ID_ALARM = 3;

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel r = new NotificationChannel(CH_RESULT, "Coche aparcado", NotificationManager.IMPORTANCE_HIGH);
        r.setDescription("Aviso cuando se guarda dónde has aparcado");
        NotificationChannel w = new NotificationChannel(CH_WORK, "Buscando ubicación", NotificationManager.IMPORTANCE_LOW);
        w.setDescription("Se muestra unos segundos mientras se busca la señal GPS");
        NotificationChannel a = new NotificationChannel(CH_ALARM, "Atención coche", NotificationManager.IMPORTANCE_HIGH);
        a.setDescription("Alarma 10 minutos antes de que caduque el tique de la zona azul o naranja");
        a.setSound(null, null);          // el sonido lo pone la propia alarma
        a.enableVibration(false);        // y la vibración también
        a.setBypassDnd(true);
        a.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(r);
        nm.createNotificationChannel(w);
        nm.createNotificationChannel(a);
    }

    static PendingIntent openApp(Context c, boolean park) {
        Intent i = new Intent(c, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (park) i.setAction(MainActivity.ACTION_PARK);
        return PendingIntent.getActivity(c, park ? 1 : 0, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static PendingIntent zoneIntent(Context c, String zone) {
        Intent i = new Intent(c, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.setAction(MainActivity.ACTION_ZONE);
        i.putExtra(MainActivity.EXTRA_ZONE, zone);
        return PendingIntent.getActivity(c, "naranja".equals(zone) ? 3 : 2, i,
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

    /** Coche aparcado, con botones para avisar de zona azul o naranja. */
    /** Coche aparcado: notificación fija + pantalla que no se quita hasta que respondes. */
    static void parked(Context c, String hora, int precision, String street) {
        channels(c);
        String text = (street != null ? street + ". " : "") + "¿Zona libre, azul o naranja? Toca para responder.";
        Intent screen = new Intent(c, ParkedActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent screenPi = PendingIntent.getActivity(c, 30, screen,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent free = new Intent(c, ParkedActivity.class).putExtra(ParkedActivity.EXTRA_ANSWER, "libre")
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        PendingIntent freePi = PendingIntent.getActivity(c, 31, free,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(c, CH_RESULT)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Coche aparcado a las " + hora)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setFullScreenIntent(screenPi, true)
                .setContentIntent(screenPi)
                .addAction(new Notification.Action.Builder(null, "Zona libre", freePi).build())
                .addAction(new Notification.Action.Builder(null, "Zona azul", zoneIntent(c, "azul")).build())
                .addAction(new Notification.Action.Builder(null, "Zona naranja", zoneIntent(c, "naranja")).build())
                .setOngoing(true)          // no se puede quitar deslizando: hay que responder
                .setAutoCancel(false)
                .build();
        c.getSystemService(NotificationManager.class).notify(ID_RESULT, n);
        // Con el permiso «mostrar sobre otras apps», la pantalla sale también con el móvil desbloqueado
        if (android.provider.Settings.canDrawOverlays(c)) {
            try { c.startActivity(screen); } catch (Exception ignored) { }
        }
    }

    static void askToPark(Context c) {
        show(c, "¿Has aparcado?", "Toca aquí para guardar dónde has dejado el coche.", true);
    }

    /** Notificación de la alarma: abre la pantalla completa roja. */
    static Notification alarm(Context c, String text) {
        channels(c);
        Intent full = new Intent(c, AlarmActivity.class);
        full.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        PendingIntent fullPi = PendingIntent.getActivity(c, 7, full,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop = new Intent(c, AlarmService.class).setAction(AlarmService.ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(c, 8, stop,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(c, CH_ALARM)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("ATENCIÓN COCHE")
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(0xFFDC2626)
                .setColorized(true)
                .setFullScreenIntent(fullPi, true)
                .setContentIntent(fullPi)
                .addAction(new Notification.Action.Builder(null, "Parar alarma", stopPi).build())
                .setOngoing(true)
                .build();
    }
}
