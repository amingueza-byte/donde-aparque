package com.amingueza.dondeaparque;

import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;

import java.io.File;

/** Guarda el aparcamiento y la configuración en el propio móvil. */
final class Store {
    private final Context ctx;
    private final SharedPreferences p;

    Store(Context c) {
        ctx = c.getApplicationContext();
        p = ctx.getSharedPreferences("aparque", Context.MODE_PRIVATE);
    }

    // ---- aparcamiento ----
    boolean hasSpot() { return p.contains("lat"); }
    double lat() { return Double.longBitsToDouble(p.getLong("lat", 0)); }
    double lng() { return Double.longBitsToDouble(p.getLong("lng", 0)); }
    float acc() { return p.getFloat("acc", 0); }
    long time() { return p.getLong("t", 0); }
    boolean wasAuto() { return p.getBoolean("viaAuto", false); }
    String note() { return p.getString("note", ""); }
    void setNote(String n) { p.edit().putString("note", n).apply(); }

    /** Nuevo aparcamiento: borra la foto y el aviso de zona del anterior. */
    void newSpot(Location l, boolean viaAuto) {
        Zona.cancel(ctx);
        photo().delete();
        p.edit()
                .putLong("lat", Double.doubleToRawLongBits(l.getLatitude()))
                .putLong("lng", Double.doubleToRawLongBits(l.getLongitude()))
                .putFloat("acc", l.getAccuracy())
                .putLong("t", System.currentTimeMillis())
                .putBoolean("viaAuto", viaAuto)
                .putString("note", "")
                .remove("street").remove("city")
                .apply();
    }

    String street() { return p.getString("street", null); }
    String city() { return p.getString("city", null); }
    void setAddress(long forTime, String street, String city) {
        if (forTime != time() || street == null) return;   // por si mientras tanto se aparcó en otro sitio
        p.edit().putString("street", street).putString("city", city).apply();
    }

    /** Borra todo lo del aparcamiento actual (ubicación, nota, foto y aviso de zona). */
    void clearSpot() {
        Zona.cancel(ctx);
        photo().delete();
        p.edit().remove("lat").remove("lng").remove("acc").remove("t").remove("note").remove("viaAuto")
                .remove("street").remove("city").apply();
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(Notif.ID_RESULT);
    }

    // ---- foto ----
    File photo() { return new File(new File(ctx.getFilesDir(), "photos"), "coche.jpg"); }
    File photoTmp() {
        File dir = new File(ctx.getFilesDir(), "photos");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return new File(dir, "nueva.jpg");
    }

    // ---- zona azul / naranja ----
    String zone() { return p.getString("zone", null); }
    long paidUntil() { return p.getLong("paidUntil", 0); }
    long alarmAt() { return p.getLong("alarmAt", 0); }
    void setZone(String zone, long paidUntil, long alarmAt) {
        p.edit().putString("zone", zone).putLong("paidUntil", paidUntil).putLong("alarmAt", alarmAt).apply();
    }
    void alarmDone() { p.edit().putLong("alarmAt", 0).apply(); }
    void clearZone() { p.edit().remove("zone").remove("paidUntil").remove("alarmAt").apply(); }

    // ---- configuración ----
    boolean auto() { return p.getBoolean("auto", false); }
    void setAuto(boolean on) { p.edit().putBoolean("auto", on).apply(); }
    boolean autoClear() { return p.getBoolean("autoClear", true); }
    void setAutoClear(boolean on) { p.edit().putBoolean("autoClear", on).apply(); }

    String carAddr() { return p.getString("carAddr", null); }
    String carName() { return p.getString("carName", null); }
    /** Registro de lo último que ha pasado con el guardado automático (para encontrar fallos). */
    String log() { return p.getString("log", ""); }
    void addLog(String line) {
        String t = new java.text.SimpleDateFormat("dd/MM HH:mm", new java.util.Locale("es", "ES")).format(new java.util.Date());
        String all = t + "  " + line + "\n" + log();
        String[] lines = all.split("\n");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(6, lines.length); i++) sb.append(lines[i]).append('\n');
        p.edit().putString("log", sb.toString().trim()).apply();
    }

    void setCar(String addr, String name) { p.edit().putString("carAddr", addr).putString("carName", name).apply(); }
}
