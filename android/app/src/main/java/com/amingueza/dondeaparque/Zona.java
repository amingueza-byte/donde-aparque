package com.amingueza.dondeaparque;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Programa la alarma «Atención coche» 10 minutos antes de que caduque el tique. */
final class Zona {
    static final String ACTION_FIRE = "com.amingueza.dondeaparque.ALARMA";
    static final long ANTES_MS = 10 * 60_000L;

    static String nombre(String zone) {
        return "naranja".equals(zone) ? "zona naranja" : "zona azul";
    }

    static String hora(long t) {
        return new SimpleDateFormat("HH:mm", new Locale("es", "ES")).format(new Date(t));
    }

    /** «hoy a las 11:20», «mañana a las 9:00» o «el lunes 22 a las 10:00». */
    static String cuando(long t) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        java.util.Calendar x = java.util.Calendar.getInstance();
        x.setTimeInMillis(t);
        int days = (int) Math.round((startOfDay(x) - startOfDay(c)) / 86_400_000.0);
        String d = days == 0 ? "hoy" : days == 1 ? "mañana"
                : "el " + new SimpleDateFormat("EEEE d", new Locale("es", "ES")).format(new Date(t));
        return d + " a las " + hora(t);
    }

    private static long startOfDay(java.util.Calendar c) {
        java.util.Calendar k = (java.util.Calendar) c.clone();
        k.set(java.util.Calendar.HOUR_OF_DAY, 0);
        k.set(java.util.Calendar.MINUTE, 0);
        k.set(java.util.Calendar.SECOND, 0);
        k.set(java.util.Calendar.MILLISECOND, 0);
        return k.getTimeInMillis();
    }

    /** Devuelve la hora a la que sonará la alarma. */
    static long schedule(Context c, String zone, long paidUntil) {
        long at = Math.max(System.currentTimeMillis() + 30_000L, paidUntil - ANTES_MS);
        new Store(c).setZone(zone, paidUntil, at);
        set(c, at);
        return at;
    }

    static void reschedule(Context c) {
        long at = new Store(c).alarmAt();
        if (at > System.currentTimeMillis()) set(c, at);
    }

    static void cancel(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(fire(c));
        new Store(c).clearZone();
    }

    static boolean canExact(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = c.getSystemService(AlarmManager.class);
        return am != null && am.canScheduleExactAlarms();
    }

    private static void set(Context c, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        try {
            if (canExact(c)) {
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, Notif.openApp(c, false)), fire(c));
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire(c));
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire(c));
        }
    }

    private static PendingIntent fire(Context c) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(ACTION_FIRE);
        return PendingIntent.getBroadcast(c, 5, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
