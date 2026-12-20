package com.amingueza.mamaestabien;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Mi móvil: cada ~15 minutos mira si mamá ha pulsado «Estoy bien» (a cualquier hora) y te avisa. */
public class CheckJob extends JobService {
    static final int ID = 77;

    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        Cfg f = new Cfg(c);
        if (f.mode() == null || f.code() == null) { js.cancel(ID); return; }
        // Con avisos al instante (ntfy en los dos móviles) basta con una comprobación por hora
        long period = (f.myEndpoint() != null && f.peerEndpoint() != null) ? 60 * 60_000L : 15 * 60_000L;
        JobInfo cur = js.getPendingJob(ID);
        if (cur != null && cur.getIntervalMillis() == period) return;
        js.schedule(new JobInfo.Builder(ID, new ComponentName(c, CheckJob.class))
                .setPeriodic(period)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build());
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        Cfg f = new Cfg(this);
        if (f.mode() == null || f.topic() == null) return false;
        if (Cfg.MAMA.equals(f.mode())) {
            new Thread(() -> { Sync.housekeeping(this); jobFinished(params, false); }).start();
            return true;
        }
        new Thread(() -> {
            Sync.housekeeping(this);
            try {
                long since = Math.max(f.notifiedOk() + 1000, System.currentTimeMillis() - 24 * 3600_000L);
                long ok = Ntfy.lastOkSince(f.topic(), since);
                if (ok > 0) {
                    f.setLastOk(ok);
                    Notif.okReceived(this, ok);
                }
            } catch (Exception ignored) { }
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return true; }
}
