package com.amingueza.dondeaparque;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;

/** Guarda el aparcamiento y la configuración en el propio móvil. */
final class Store {
    private final SharedPreferences p;

    Store(Context c) {
        p = c.getApplicationContext().getSharedPreferences("aparque", Context.MODE_PRIVATE);
    }

    boolean hasSpot() { return p.contains("lat"); }
    double lat() { return Double.longBitsToDouble(p.getLong("lat", 0)); }
    double lng() { return Double.longBitsToDouble(p.getLong("lng", 0)); }
    float acc() { return p.getFloat("acc", 0); }
    long time() { return p.getLong("t", 0); }
    boolean wasAuto() { return p.getBoolean("viaAuto", false); }
    String note() { return p.getString("note", ""); }

    void saveSpot(Location l, boolean viaAuto) {
        p.edit()
                .putLong("lat", Double.doubleToRawLongBits(l.getLatitude()))
                .putLong("lng", Double.doubleToRawLongBits(l.getLongitude()))
                .putFloat("acc", l.getAccuracy())
                .putLong("t", System.currentTimeMillis())
                .putBoolean("viaAuto", viaAuto)
                .putString("note", "")
                .apply();
    }

    void setNote(String n) { p.edit().putString("note", n).apply(); }

    void clearSpot() {
        p.edit().remove("lat").remove("lng").remove("acc").remove("t").remove("note").remove("viaAuto").apply();
    }

    boolean auto() { return p.getBoolean("auto", false); }
    void setAuto(boolean on) { p.edit().putBoolean("auto", on).apply(); }

    String carAddr() { return p.getString("carAddr", null); }
    String carName() { return p.getString("carName", null); }
    void setCar(String addr, String name) { p.edit().putString("carAddr", addr).putString("carName", name).apply(); }
}
