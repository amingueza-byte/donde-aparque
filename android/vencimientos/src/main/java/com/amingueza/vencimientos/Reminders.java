package com.amingueza.vencimientos;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Avisos: 30 días antes, 7 días antes, el día anterior y el mismo día, a las 10:00. */
final class Reminders {
    static final String CH = "vencimientos";
    static final String ACTION = "com.amingueza.vencimientos.AVISO";
    static final Locale ES = new Locale("es", "ES");

    /** Envía los avisos que tocan ahora y programa el siguiente. */
    static void run(Context c) {
        Store st = new Store(c);
        List<Item> items = st.all();
        long now = System.currentTimeMillis();
        long next = Long.MAX_VALUE;
        boolean changed = false;
        for (Item it : items) {
            int fire = -1;
            for (int k = 0; k < Item.OFFSETS.length; k++) {
                if ((it.notified & (1 << k)) != 0) continue;
                long at = it.reminderAt(Item.OFFSETS[k]);
                if (at <= now) {
                    fire = k;                        // el más reciente de los que ya tocaban
                    it.notified |= (1 << k);
                    changed = true;
                } else if (at < next) {
                    next = at;
                }
            }
            if (fire >= 0 && it.daysLeft() >= -1) notify(c, it);
        }
        if (changed) st.saveAll(items);
        schedule(c, next);
    }

    private static void schedule(Context c, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 1,
                new Intent(c, ReminderReceiver.class).setAction(ACTION),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
        if (at == Long.MAX_VALUE) return;
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                return;
            }
        } catch (SecurityException ignored) { }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    static String when(Item it) {
        int d = it.daysLeft();
        if (d < 0) return "venció hace " + (-d) + (d == -1 ? " día" : " días");
        if (d == 0) return "vence hoy";
        if (d == 1) return "vence mañana";
        return "vence en " + d + " días";
    }

    static String date(long t) { return new SimpleDateFormat("d 'de' MMMM 'de' yyyy", ES).format(new Date(t)); }

    private static void notify(Context c, Item it) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CH, "Vencimientos", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Avisos antes de que venza algo");
        nm.createNotificationChannel(ch);
        PendingIntent open = PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String title = it.name + ": " + when(it);
        String text = "Fecha: " + date(it.due) + (it.note.isEmpty() ? "" : ". " + it.note);
        Notification n = new Notification.Builder(c, CH)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setColor(0xFFE8743B)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build();
        nm.notify((int) (it.id % Integer.MAX_VALUE), n);
    }
}
