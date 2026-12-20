package com.amingueza.mamaestabien;

import android.content.Context;

/** Las horas de los avisos se cambian en mi móvil y el de mamá las copia solo. */
final class Sync {
    /** Mi móvil: publica las horas (al cambiarlas, y cada 6 h por si el otro móvil estuvo sin internet). */
    static void publishIfNeeded(Context c, boolean force) {
        Cfg f = new Cfg(c);
        if (!Cfg.YO.equals(f.mode()) || f.cfgTopic() == null) return;
        if (!force && System.currentTimeMillis() - f.cfgSent() < 6 * 3600_000L) return;
        if (Ntfy.sendCfg(f.cfgTopic(), f.t1(), f.t2(), f.myName())) f.setCfgSent(System.currentTimeMillis());
    }

    /** Móvil de mamá: aplica las horas nuevas si las hay. Devuelve true si cambiaron. */
    static boolean pull(Context c) {
        Cfg f = new Cfg(c);
        if (!Cfg.MAMA.equals(f.mode()) || f.cfgTopic() == null) return false;
        try {
            long[] cfg = Ntfy.lastCfgSince(f.cfgTopic(), Math.max(f.cfgTime() + 1000, System.currentTimeMillis() - 12 * 3600_000L));
            if (cfg == null || cfg[0] <= f.cfgTime()) return false;
            f.setCfgTime(cfg[0]);
            if (Ntfy.lastCfgName != null && !Ntfy.lastCfgName.isEmpty()) f.setMyName(Ntfy.lastCfgName);
            boolean changed = cfg[1] != f.t1() || cfg[2] != f.t2();
            if (changed) {
                f.setTimes((int) cfg[1], (int) cfg[2]);
                Sched.plan(c);
            }
            return changed;
        } catch (Exception e) {
            return false;
        }
    }

    /** Móvil de mamá: si hay un «me alegro» nuevo, lo muestra (también en el reloj). */
    static boolean pullAck(Context c) {
        Cfg f = new Cfg(c);
        if (!Cfg.MAMA.equals(f.mode()) || f.ackTopic() == null) return false;
        try {
            long since = Math.max(f.lastAck() + 1000, System.currentTimeMillis() - 12 * 3600_000L);
            long t = Ntfy.lastAckSince(f.ackTopic(), since);
            if (t <= 0) return false;
            f.setLastAck(t);
            String name = Ntfy.lastAckName != null && !Ntfy.lastAckName.isEmpty() ? Ntfy.lastAckName : f.myName();
            Notif.ackReceived(c, name);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
