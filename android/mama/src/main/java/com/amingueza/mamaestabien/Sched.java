package com.amingueza.mamaestabien;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Programa los avisos (móvil de mamá) y las comprobaciones (mi móvil). */
final class Sched {
    static final String ACTION_ASK = "com.amingueza.mamaestabien.ASK";
    static final String ACTION_CHECK = "com.amingueza.mamaestabien.CHECK";
    static final String ACTION_OK = "com.amingueza.mamaestabien.OK";
    static final String EXTRA_SLOT = "slot";
    static final String EXTRA_TRY = "try";
    static final long CHECK_EVERY = 10 * Cfg.MIN;
    static final long REASK_EVERY = 15 * Cfg.MIN;

    static void plan(Context c) {
        CheckJob.schedule(c);
        Cfg f = new Cfg(c);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(pi(c, ACTION_ASK, 1, 0, 0));
        am.cancel(pi(c, ACTION_CHECK, 3, 0, 0));
        if (f.code() == null || f.mode() == null) return;
        long now = System.currentTimeMillis();
        if (Cfg.MAMA.equals(f.mode())) {
            long next = f.nextSlot(now + 1000);
            setClock(c, next, pi(c, ACTION_ASK, 1, next, 0));
        } else {
            long s = f.prevSlot(now);
            long deadline = s + f.margin() * Cfg.MIN;
            long t;
            if (s > 0 && now < deadline && f.resolved() != s) {
                t = Math.min(Math.max(now + 60_000L, s + CHECK_EVERY), deadline);
            } else {
                s = f.nextSlot(now + 1000);
                t = s + CHECK_EVERY;
            }
            setExact(c, t, pi(c, ACTION_CHECK, 3, s, 0));
        }
    }

    static void reask(Context c, long slot, int attempt) {
        setExact(c, System.currentTimeMillis() + REASK_EVERY, pi(c, ACTION_ASK, 2, slot, attempt));
    }

    static void cancelReask(Context c) {
        c.getSystemService(AlarmManager.class).cancel(pi(c, ACTION_ASK, 2, 0, 0));
    }

    static void checkAgain(Context c, long slot, long at) {
        setExact(c, at, pi(c, ACTION_CHECK, 3, slot, 0));
    }

    static PendingIntent pi(Context c, String action, int rq, long slot, int attempt) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(action)
                .putExtra(EXTRA_SLOT, slot).putExtra(EXTRA_TRY, attempt);
        return PendingIntent.getBroadcast(c, rq, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static boolean canExact(Context c) {
        return Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    private static void setClock(Context c, long at, PendingIntent pi) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        try {
            if (canExact(c)) {
                Intent open = new Intent(c, MainActivity.class);
                PendingIntent show = PendingIntent.getActivity(c, 9, open, PendingIntent.FLAG_IMMUTABLE);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), pi);
                return;
            }
        } catch (SecurityException ignored) { }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    private static void setExact(Context c, long at, PendingIntent pi) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        try {
            if (canExact(c)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                return;
            }
        } catch (SecurityException ignored) { }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }
}
