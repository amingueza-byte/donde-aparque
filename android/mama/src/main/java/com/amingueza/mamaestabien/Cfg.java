package com.amingueza.mamaestabien;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;
import java.util.Calendar;

/** Configuración y estado, guardados en el móvil. */
final class Cfg {
    static final String MAMA = "mama";
    static final String YO = "yo";
    static final long MIN = 60_000L;
    /** Un «Estoy bien» pulsado hasta 30 min antes del aviso también cuenta. */
    static final long EARLY = 30 * MIN;

    private final SharedPreferences p;

    Cfg(Context c) { p = c.getApplicationContext().getSharedPreferences("cfg", Context.MODE_PRIVATE); }

    String mode() { return p.getString("mode", null); }
    void setMode(String m) { p.edit().putString("mode", m).apply(); }

    /** Código privado que une los dos móviles. */
    String code() { return p.getString("code", null); }
    void setCode(String c) { p.edit().putString("code", c).apply(); }
    String ensureCode() {
        String c = code();
        if (c == null) {
            String abc = "abcdefghjkmnpqrstuvwxyz23456789";
            SecureRandom r = new SecureRandom();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16; i++) sb.append(abc.charAt(r.nextInt(abc.length())));
            c = sb.toString();
            setCode(c);
        }
        return c;
    }
    static String clean(String s) {
        return s == null ? "" : s.toLowerCase().replaceAll("[^a-z0-9]", "");
    }
    static String pretty(String c) {
        if (c == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < c.length(); i++) {
            if (i > 0 && i % 4 == 0) sb.append('-');
            sb.append(Character.toUpperCase(c.charAt(i)));
        }
        return sb.toString();
    }
    String topic() { return code() == null ? null : "mamaok" + code(); }
    /** Canal aparte para la configuración (así no sale en la app ntfy). */
    String cfgTopic() { return code() == null ? null : "mamaok" + code() + "cfg"; }
    String ackTopic() { return code() == null ? null : "mamaok" + code() + "ack"; }
    /** Nombre de quien recibe los avisos (sale en «… se alegra de que estés bien»). */
    String myName() { return p.getString("myName", "Andrés"); }
    void setMyName(String n) { p.edit().putString("myName", n).apply(); }
    /** Mi móvil: responder «se alegra» automáticamente al recibir un «Estoy bien». */
    boolean autoAck() { return p.getBoolean("autoAck", true); }
    void setAutoAck(boolean on) { p.edit().putBoolean("autoAck", on).apply(); }
    /** Mi móvil: último «Estoy bien» al que ya he respondido. */
    long ackedOk() { return p.getLong("ackedOk", 0); }
    void setAckedOk(long t) { p.edit().putLong("ackedOk", t).apply(); }
    /** Móvil de mamá: último «se alegra» ya mostrado. */
    long lastAck() { return p.getLong("lastAck", 0); }
    void setLastAck(long t) { p.edit().putLong("lastAck", t).apply(); }
    long cfgTime() { return p.getLong("cfgTime", 0); }
    void setCfgTime(long t) { p.edit().putLong("cfgTime", t).apply(); }
    long cfgSent() { return p.getLong("cfgSent", 0); }
    void setCfgSent(long t) { p.edit().putLong("cfgSent", t).apply(); }

    /** Horas de los avisos, en minutos desde medianoche. */
    int t1() { return p.getInt("t1", 12 * 60); }
    int t2() { return p.getInt("t2", 20 * 60); }
    void setTimes(int a, int b) { p.edit().putInt("t1", Math.min(a, b)).putInt("t2", Math.max(a, b)).apply(); }

    /** Minutos de margen antes de avisarme si mamá no responde. */
    int margin() { return p.getInt("margin", 60); }
    void setMargin(int m) { p.edit().putInt("margin", m).apply(); }

    String helpPhone() { return p.getString("helpPhone", ""); }
    void setHelpPhone(String s) { p.edit().putString("helpPhone", s).apply(); }

    String phone() { return p.getString("phone", ""); }
    void setPhone(String s) { p.edit().putString("phone", s).apply(); }

    // ---- estado del móvil de mamá ----
    long lastPress() { return p.getLong("lastPress", 0); }
    void setLastPress(long t) { p.edit().putLong("lastPress", t).apply(); }
    long pending() { return p.getLong("pending", 0); }
    void setPending(long t) { p.edit().putLong("pending", t).apply(); }
    long lastSent() { return p.getLong("lastSent", 0); }
    void setLastSent(long t) { p.edit().putLong("lastSent", t).apply(); }
    /** Para un aviso pedido a mano (ad hoc) solo vale un «Estoy bien» posterior. */
    boolean answered(long slot) { return lastPress() >= (slot == adhoc() ? slot : slot - EARLY); }
    long adhoc() { return p.getLong("adhoc", 0); }
    void setAdhoc(long t) { p.edit().putLong("adhoc", t).apply(); }
    // ---- avisos al instante (UnifiedPush / ntfy) ----
    String upToken() { return p.getString("upToken", null); }
    void setUpToken(String t) { p.edit().putString("upToken", t).apply(); }
    String myEndpoint() { return p.getString("myEp", null); }
    void setMyEndpoint(String e) { p.edit().putString("myEp", e).apply(); }
    String peerEndpoint() { return p.getString("peerEp", null); }
    void setPeerEndpoint(String e) { p.edit().putString("peerEp", e).apply(); }
    long epSent() { return p.getLong("epSent", 0); }
    void setEpSent(long t) { p.edit().putLong("epSent", t).apply(); }
    long peerEpTime() { return p.getLong("peerEpTime", 0); }
    void setPeerEpTime(long t) { p.edit().putLong("peerEpTime", t).apply(); }
    /** Canal donde cada móvil publica su dirección para el otro. */
    String epTopic(boolean ofMom) { return code() == null ? null : "mamaok" + code() + (ofMom ? "epmama" : "epyo"); }
    String askTopic() { return code() == null ? null : "mamaok" + code() + "ask"; }

    // ---- estado de mi móvil ----
    long lastOk() { return p.getLong("lastOk", 0); }
    void setLastOk(long t) {
        if (t > lastOk()) p.edit().putLong("lastOk", t).apply();
        // Historial de «Estoy bien» (últimos 30) para el resumen del día
        java.util.List<Long> l = okLog();
        if (!l.contains(t)) {
            l.add(t);
            java.util.Collections.sort(l);
            while (l.size() > 30) l.remove(0);
            StringBuilder sb = new StringBuilder();
            for (long x : l) sb.append(x).append(',');
            p.edit().putString("okLog", sb.toString()).apply();
        }
    }
    java.util.List<Long> okLog() {
        java.util.List<Long> l = new java.util.ArrayList<>();
        for (String x : p.getString("okLog", "").split(",")) {
            try { if (!x.isEmpty()) l.add(Long.parseLong(x)); } catch (Exception ignored) { }
        }
        return l;
    }
    /** Primer «Estoy bien» que cuenta para el aviso «slot», o 0. */
    long okFor(long slot) {
        long end = slot + margin() * MIN;
        long start = slot == adhoc() ? slot : slot - EARLY;
        for (long t : okLog()) if (t >= start && t <= end) return t;
        return 0;
    }
    /** Hora (en ms) del aviso de hoy número 1 o 2. */
    long todaySlot(int which) { return at(System.currentTimeMillis(), which == 1 ? t1() : t2(), 0); }
    long notifiedOk() { return p.getLong("notifiedOk", 0); }
    void setNotifiedOk(long t) { p.edit().putLong("notifiedOk", t).apply(); }
    long resolved() { return p.getLong("resolved", 0); }
    void setResolved(long slot) { p.edit().putLong("resolved", slot).apply(); }
    long alerted() { return p.getLong("alerted", 0); }
    void setAlerted(long slot) { p.edit().putLong("alerted", slot).apply(); }

    long showSlot() { return p.getLong("showSlot", 0); }
    void setShowSlot(long s) { p.edit().putLong("showSlot", s).apply(); }

    // ---- horarios ----
    private static long at(long dayRef, int minutes, int addDays) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(dayRef);
        c.add(Calendar.DAY_OF_YEAR, addDays);
        c.set(Calendar.HOUR_OF_DAY, minutes / 60);
        c.set(Calendar.MINUTE, minutes % 60);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Primer aviso a partir de «from» (incluido). */
    long nextSlot(long from) {
        long best = Long.MAX_VALUE;
        for (int d = 0; d <= 1; d++)
            for (int m : new int[]{t1(), t2()}) {
                long s = at(from, m, d);
                if (s >= from && s < best) best = s;
            }
        return best;
    }

    /** Último aviso que ya ha llegado (≤ now). */
    long prevSlot(long now) {
        long best = 0;
        for (int d = -1; d <= 0; d++)
            for (int m : new int[]{t1(), t2()}) {
                long s = at(now, m, d);
                if (s <= now && s > best) best = s;
            }
        return best;
    }

    static String hhmm(int minutes) {
        return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }
}
