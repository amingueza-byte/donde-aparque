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

/** Avisos a las 10:00, según los días que marque cada categoría. */
final class Reminders {
    static final String CH = "vencimientos";
    static final String ACTION = "com.amingueza.vencimientos.AVISO";
    static final Locale ES = new Locale("es", "ES");

    static void run(Context c) {
        Store st = new Store(c);
        List<Item> items = st.all();
        long now = System.currentTimeMillis();
        long next = Long.MAX_VALUE;
        boolean changed = false;
        for (Item it : items) {
            Cat cat = st.catOrOther(it.cat);
            int fired = -1;
            for (int off : cat.offsets) {
                int bit = Item.bit(off);
                if ((it.notified & bit) != 0) continue;
                long at = it.reminderAt(off);
                if (at <= now) {
                    it.notified |= bit;
                    changed = true;
                    if (fired < 0 || off < fired) fired = off;
                } else if (at < next) {
                    next = at;
                }
            }
            if (fired >= 0 && it.daysLeft() >= -1) notify(c, it, cat, fired);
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
    static String shortDate(long t) { return new SimpleDateFormat("d MMM yyyy", ES).format(new Date(t)).replace(".", ""); }
    static String dayMonth(long t) { return new SimpleDateFormat("d 'de' MMMM", ES).format(new Date(t)); }

    /** Consejo según la categoría y lo que falta. */
    static String tip(Item it, Cat cat) {
        int d = it.daysLeft();
        if (d < 0) return "Ya ha vencido.";
        switch (cat.id) {
            case "certificado":
                return d <= 60 ? "Ya puedes renovarlo en la web de la FNMT." : "Podrás renovarlo desde el " + dayMonth(it.due - 60L * 86_400_000L) + ".";
            case "dni": case "pasaporte": return "Pide cita previa con tiempo.";
            case "itv": case "boca": return d <= 45 ? "Pide cita estos días." : "";
            case "seguro": return d <= 45 ? "Compara ofertas antes de que se renueve solo." : "";
            case "medicacion": return d <= 30 ? "Pide la receta o repón la medicación." : "";
            default: return "";
        }
    }

    private static void notify(Context c, Item it, Cat cat, int off) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CH, "Vencimientos", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Avisos antes de que venza algo");
        nm.createNotificationChannel(ch);
        PendingIntent open = PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String title = "certificado".equals(cat.id) && off == 60
                ? "Ya puedes renovar tu certificado digital"
                : it.name + ": " + when(it);
        String tip = tip(it, cat);
        String text = "Vence el " + date(it.due) + "." + (tip.isEmpty() ? "" : " " + tip) + (it.note.isEmpty() ? "" : " " + it.note);
        Notification n = new Notification.Builder(c, CH)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setColor(cat.ink())
                .setContentIntent(open)
                .setAutoCancel(true)
                .build();
        nm.notify((int) (it.id % Integer.MAX_VALUE), n);
    }
}
