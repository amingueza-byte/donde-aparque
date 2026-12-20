package com.amingueza.mamaestabien;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class Notif {
    static final String CH_ASK = "aviso_mama";
    static final String CH_OK = "mama_bien";
    static final String CH_ALERT = "mama_no_responde";
    static final String CH_INFO = "avisos";
    static final int ID_ASK = 10, ID_OK = 11, ID_ALERT = 12, ID_INFO = 13;

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ask = new NotificationChannel(CH_ASK, "Aviso «¿Estás bien?»", NotificationManager.IMPORTANCE_HIGH);
        ask.setDescription("El aviso para pulsar «Estoy bien»");
        ask.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build());
        ask.enableVibration(true);
        ask.setVibrationPattern(new long[]{0, 500, 300, 500});
        ask.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        NotificationChannel ok = new NotificationChannel(CH_OK, "Mamá está bien", NotificationManager.IMPORTANCE_LOW);
        ok.setDescription("Aviso tranquilo cuando mamá responde");
        NotificationChannel alert = new NotificationChannel(CH_ALERT, "Mamá no ha respondido", NotificationManager.IMPORTANCE_HIGH);
        alert.setDescription("Alarma si mamá no responde a tiempo");
        alert.setSound(null, null);
        alert.enableVibration(false);
        alert.setBypassDnd(true);
        alert.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        NotificationChannel info = new NotificationChannel(CH_INFO, "Otros avisos", NotificationManager.IMPORTANCE_DEFAULT);
        nm.createNotificationChannel(ask);
        nm.createNotificationChannel(ok);
        nm.createNotificationChannel(alert);
        nm.createNotificationChannel(info);
    }

    static String hora(long t) { return new SimpleDateFormat("HH:mm", new Locale("es", "ES")).format(new Date(t)); }

    private static PendingIntent openMain(Context c) {
        Intent i = new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 20, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Móvil de mamá: «¿Estás bien?» con botón «Estoy bien». */
    static void ask(Context c, long slot) {
        channels(c);
        Intent full = new Intent(c, AskActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent fullPi = PendingIntent.getActivity(c, 21, full, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent ok = new Intent(c, AlarmReceiver.class).setAction(Sched.ACTION_OK);
        PendingIntent okPi = PendingIntent.getBroadcast(c, 22, ok, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Action okAction = new Notification.Action.Builder(null, "Estoy bien", okPi).build();
        // Sin «ongoing»: así la notificación pasa también al reloj (Galaxy Watch / Wear OS),
        // vibra en la muñeca y muestra el botón «Estoy bien» para pulsarlo desde el reloj.
        // Con «Mostrar sobre otras apps», la pantalla completa la abre la app unos segundos después.
        // Así el móvil sigue con la pantalla apagada mientras se envía la notificación al reloj
        // (Samsung no pasa notificaciones al reloj si el móvil se está usando).
        boolean delayedScreen = android.provider.Settings.canDrawOverlays(c);
        Notification.Builder nb = new Notification.Builder(c, CH_ASK);
        if (!delayedScreen) nb.setFullScreenIntent(fullPi, true);
        Notification n = nb
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("👍 ¿Estás bien?")
                .setContentText("Toca para decir «Estoy bien»")
                .setLargeIcon(card(c))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(0xFF2E9D5B)
                .setContentIntent(fullPi)
                .addAction(okAction)
                // En el reloj: el botón «Estoy bien» arriba y tocar el aviso cuenta como «Estoy bien»
                .extend(new Notification.WearableExtender().addAction(okAction).setContentAction(0))
                .setLocalOnly(false)
                .setOnlyAlertOnce(false)
                .setAutoCancel(false)
                .build();
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.cancel(ID_ASK);          // al repetir el aviso, que vuelva a vibrar también en el reloj
        nm.notify(ID_ASK, n);
    }

    /** Mi móvil: aviso tranquilo de que mamá ha respondido. */
    static void okReceived(Context c, long when) {
        Cfg f = new Cfg(c);
        if (when <= f.notifiedOk()) return;      // ya avisado
        f.setNotifiedOk(when);
        channels(c);
        if (f.autoAck() && f.ackedOk() < when) {
            // Respuesta automática: «Andrés se alegra de que estés bien 😊👍»
            f.setAckedOk(when);
            Notification n = new Notification.Builder(c, CH_OK)
                    .setSmallIcon(R.drawable.ic_notif)
                    .setContentTitle("Mamá está bien")
                    .setContentText("Respondió a las " + hora(when) + ". Le hemos dicho que te alegras 😊👍")
                    .setColor(0xFF1E7A45)
                    .setContentIntent(openMain(c))
                    .setAutoCancel(true)
                    .build();
            c.getSystemService(NotificationManager.class).notify(ID_OK, n);
            final Context app = c.getApplicationContext();
            new Thread(() -> {
                Push.send(f.peerEndpoint(), "ack:" + f.myName());
                Ntfy.sendAck(f.ackTopic(), f.myName());
            }).start();
            return;
        }
        Intent ack = new Intent(c, AlarmReceiver.class).setAction(Sched.ACTION_ACK).putExtra(Sched.EXTRA_SLOT, when);
        PendingIntent ackPi = PendingIntent.getBroadcast(c, 25, ack, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(c, CH_OK)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Mamá está bien")
                .setContentText("Respondió a las " + hora(when) + ". Pulsa «Me alegro» para decírselo.")
                .setColor(0xFF1E7A45)
                .setContentIntent(openMain(c))
                .addAction(new Notification.Action.Builder(null, "Me alegro 😊👍", ackPi).build())
                .setAutoCancel(true)
                .build();
        c.getSystemService(NotificationManager.class).notify(ID_OK, n);
    }

    /** Mi móvil: confirmación de que la respuesta ha salido. */
    static void ackSent(Context c, boolean ok) {
        channels(c);
        Notification n = new Notification.Builder(c, CH_OK)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(ok ? "Respuesta enviada a mamá ✓" : "No se pudo enviar la respuesta")
                .setContentText(ok ? "Le llegará «" + new Cfg(c).myName() + " se alegra de que estés bien 😊👍»." : "Comprueba que tienes internet e inténtalo desde la app.")
                .setColor(0xFF1E7A45)
                .setContentIntent(openMain(c))
                .setTimeoutAfter(ok ? 8_000L : 0L)
                .setAutoCancel(true)
                .build();
        c.getSystemService(NotificationManager.class).notify(ID_OK, n);
    }

    /** Móvil de mamá (y su reloj): «Andrés se alegra de que estés bien 😊👍». */
    static void ackReceived(Context c, String name) {
        channels(c);
        String text = name + " se alegra de que estés bien 😊👍";
        Notification n = new Notification.Builder(c, CH_ASK)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(text)
                .setContentText("Gracias por avisar.")
                .setColor(0xFFE8618C)
                .setContentIntent(openMain(c))
                .setLocalOnly(false)
                .setAutoCancel(true)
                .build();
        c.getSystemService(NotificationManager.class).notify(ID_INFO + 10, n);
    }

    static void noInternet(Context c, long slot) {
        channels(c);
        Notification n = new Notification.Builder(c, CH_INFO)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("No he podido comprobar si mamá está bien")
                .setContentText("Este móvil no tenía internet para el aviso de las " + hora(slot) + ".")
                .setStyle(new Notification.BigTextStyle().bigText("Este móvil no tenía internet para comprobar el aviso de las " + hora(slot) + ". Llámala si te quedas más tranquila."))
                .setContentIntent(openMain(c))
                .setAutoCancel(true)
                .build();
        c.getSystemService(NotificationManager.class).notify(ID_INFO, n);
    }

    /** Mi móvil: alarma a pantalla completa. */
    static Notification alert(Context c, String text) {
        channels(c);
        Intent full = new Intent(c, AlertActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        PendingIntent fullPi = PendingIntent.getActivity(c, 23, full, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop = new Intent(c, AlertService.class).setAction(AlertService.ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(c, 24, stop, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(c, CH_ALERT)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("MAMÁ NO HA RESPONDIDO")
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

    /** Imagen llamativa para el reloj: fondo verde, 👍 grande y «¿Estás bien?». */
    private static android.graphics.Bitmap card(Context c) {
        int w = 480, h = 480;
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(b);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setShader(new android.graphics.LinearGradient(0, 0, w, h, 0xFF8FE0AE, 0xFF2E9D5B, android.graphics.Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, h, p);
        p.setShader(null);
        p.setColor(0x26FFFFFF);
        cv.drawCircle(w / 2f, 190, 130, p);
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(android.graphics.Paint.Align.CENTER);
        p.setTextSize(170);
        cv.drawText("👍", w / 2f, 255, p);
        p.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        p.setTextSize(62);
        cv.drawText("¿Estás bien?", w / 2f, 395, p);
        return b;
    }
}
