package com.amingueza.mamaestabien;

import android.app.NotificationManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

/** Envía el «Estoy bien». Si no hay internet, lo reintenta solo en cuanto vuelva la conexión. */
final class OkSender {
    interface Done { void done(); }

    static void send(Context ctx, Done done) {
        final Context c = ctx.getApplicationContext();
        Cfg f = new Cfg(c);
        long now = System.currentTimeMillis();
        f.setLastPress(now);
        f.setPending(now);
        Sched.cancelReask(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.cancel(Notif.ID_ASK);
        new Thread(() -> {
            Push.send(f.peerEndpoint(), "ok:" + now);            // al instante, si hay ntfy
            boolean ok = f.topic() != null && Ntfy.sendOk(f.topic(), f.ackTopic(), f.myName());
            if (ok) {
                f.setPending(0);
                f.setLastSent(now);
                Sched.ackChecks(c, 0);
            } else {
                retryLater(c);
            }
            if (done != null) new Handler(Looper.getMainLooper()).post(done::done);
        }).start();
    }

    static void retryLater(Context c) {
        JobInfo job = new JobInfo.Builder(42, new ComponentName(c, OkJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setBackoffCriteria(60_000L, JobInfo.BACKOFF_POLICY_LINEAR)
                .build();
        c.getSystemService(JobScheduler.class).schedule(job);
    }
}
