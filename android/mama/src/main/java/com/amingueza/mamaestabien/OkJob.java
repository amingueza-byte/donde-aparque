package com.amingueza.mamaestabien;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Reintenta enviar el «Estoy bien» cuando hay internet. */
public class OkJob extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        Cfg f = new Cfg(this);
        if (f.pending() == 0 || f.topic() == null) return false;
        new Thread(() -> {
            boolean ok = Ntfy.sendOk(f.topic(), f.ackTopic(), f.myName());
            if (ok) {
                f.setLastSent(f.pending());
                f.setPending(0);
                Sched.ackChecks(this, 0);
            }
            jobFinished(params, !ok);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return true; }
}
