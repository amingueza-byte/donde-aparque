package com.amingueza.dondeaparque;

import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

/**
 * Busca la ubicación lo más precisa posible: escucha el GPS (y la red como apoyo)
 * durante un rato, se queda con las mejores lecturas y las promedia.
 */
final class Fixer {
    interface Cb { void done(Location loc); }
    interface Progress { void update(float bestAccuracyM); }

    /** Precisión a partir de la cual paramos antes de tiempo. */
    private static final float EXCELLENT_M = 4f;
    /** Lecturas GPS "buenas" (≤ GOOD_M) que queremos para promediar. */
    private static final float GOOD_M = 10f;
    private static final int GOOD_SAMPLES = 6;

    static void get(Context ctx, long timeoutMs, Cb cb) { get(ctx, timeoutMs, null, cb); }

    static void get(Context ctx, long timeoutMs, Progress progress, Cb cb) {
        final LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
        final Handler h = new Handler(Looper.getMainLooper());
        final List<Location> gps = new ArrayList<>();
        final List<Location> net = new ArrayList<>();
        final boolean[] finished = {false};
        final long startNanos = SystemClock.elapsedRealtimeNanos();
        final List<LocationListener> listeners = new ArrayList<>();

        final Runnable finish = new Runnable() {
            @Override public void run() {
                if (finished[0]) return;
                finished[0] = true;
                h.removeCallbacksAndMessages(null);
                for (LocationListener l : listeners) {
                    try { lm.removeUpdates(l); } catch (Exception ignored) { }
                }
                Location r = combine(gps);
                if (r == null) r = best(net);
                if (r == null) r = lastKnown(lm);
                cb.done(r);
            }
        };

        for (String prov : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            boolean enabled;
            try { enabled = lm.isProviderEnabled(prov); } catch (Exception e) { enabled = false; }
            if (!enabled) continue;
            final boolean isGps = LocationManager.GPS_PROVIDER.equals(prov);
            LocationListener ll = new LocationListener() {
                @Override public void onLocationChanged(Location l) {
                    if (finished[0] || l == null || !l.hasAccuracy()) return;
                    // descarta lecturas viejas guardadas en caché
                    if (l.getElapsedRealtimeNanos() < startNanos - 3_000_000_000L) return;
                    (isGps ? gps : net).add(l);
                    if (progress != null) {
                        Location b = best(gps);
                        if (b == null) b = best(net);
                        if (b != null) progress.update(b.getAccuracy());
                    }
                    if (isGps && (l.getAccuracy() <= EXCELLENT_M || countGood(gps) >= GOOD_SAMPLES)) finish.run();
                }
                @Override public void onStatusChanged(String p, int s, Bundle b) { }
                @Override public void onProviderEnabled(String p) { }
                @Override public void onProviderDisabled(String p) { }
            };
            try {
                lm.requestLocationUpdates(prov, isGps ? 0L : 1000L, 0f, ll, Looper.getMainLooper());
                listeners.add(ll);
            } catch (SecurityException | IllegalArgumentException ignored) { }
        }

        if (listeners.isEmpty()) h.post(finish);
        else h.postDelayed(finish, timeoutMs);
    }

    private static int countGood(List<Location> l) {
        int n = 0;
        for (Location x : l) if (x.getAccuracy() <= GOOD_M) n++;
        return n;
    }

    private static Location best(List<Location> l) {
        Location b = null;
        for (Location x : l) if (b == null || x.getAccuracy() < b.getAccuracy()) b = x;
        return b;
    }

    /** Media ponderada (peso 1/precisión²) de las mejores lecturas GPS. */
    private static Location combine(List<Location> fixes) {
        Location b = best(fixes);
        if (b == null) return null;
        float limit = Math.max(b.getAccuracy() * 1.5f, b.getAccuracy() + 3f);
        double sw = 0, slat = 0, slng = 0;
        int n = 0;
        for (Location x : fixes) {
            if (x.getAccuracy() > limit) continue;
            double w = 1.0 / Math.max(1.0, (double) x.getAccuracy() * x.getAccuracy());
            sw += w; slat += w * x.getLatitude(); slng += w * x.getLongitude();
            n++;
        }
        Location r = new Location(b);
        if (n >= 2) {
            r.setLatitude(slat / sw);
            r.setLongitude(slng / sw);
        }
        r.setAccuracy(b.getAccuracy());
        return r;
    }

    private static Location lastKnown(LocationManager lm) {
        Location best = null;
        for (String prov : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            try {
                Location l = lm.getLastKnownLocation(prov);
                // solo vale si es reciente (menos de 2 minutos)
                if (l != null && System.currentTimeMillis() - l.getTime() < 120_000
                        && (best == null || l.getAccuracy() < best.getAccuracy())) best = l;
            } catch (SecurityException | IllegalArgumentException ignored) { }
        }
        return best;
    }
}
