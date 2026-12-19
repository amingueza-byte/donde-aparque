package com.amingueza.dondeaparque;

import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Pide una ubicación nueva al GPS (y a la red como apoyo) con un tiempo límite. */
final class Fixer {
    interface Cb { void done(Location loc); }

    private static final float GOOD_ENOUGH_M = 25f;

    static void get(Context ctx, long timeoutMs, Cb cb) {
        final LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
        final Handler h = new Handler(Looper.getMainLooper());
        final Location[] best = {null};
        final boolean[] finished = {false};
        final int[] pending = {0};
        final CancellationSignal cs = new CancellationSignal();
        final List<LocationListener> listeners = new ArrayList<>();

        final Runnable finish = new Runnable() {
            @Override public void run() {
                if (finished[0]) return;
                finished[0] = true;
                h.removeCallbacksAndMessages(null);
                cs.cancel();
                for (LocationListener l : listeners) {
                    try { lm.removeUpdates(l); } catch (Exception ignored) { }
                }
                Location b = best[0];
                if (b == null) b = lastKnown(lm);
                cb.done(b);
            }
        };

        final Consumer<Location> onLoc = loc -> {
            if (finished[0]) return;
            pending[0]--;
            if (loc != null && (best[0] == null || loc.getAccuracy() < best[0].getAccuracy())) best[0] = loc;
            if (loc != null && LocationManager.GPS_PROVIDER.equals(loc.getProvider()) && loc.getAccuracy() <= GOOD_ENOUGH_M) {
                finish.run();
            } else if (pending[0] <= 0) {
                finish.run();
            }
        };

        String[] providers = {LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER};
        for (String prov : providers) {
            boolean enabled;
            try { enabled = lm.isProviderEnabled(prov); } catch (Exception e) { enabled = false; }
            if (!enabled) continue;
            try {
                if (Build.VERSION.SDK_INT >= 30) {
                    lm.getCurrentLocation(prov, cs, ctx.getMainExecutor(), onLoc);
                } else {
                    LocationListener ll = new LocationListener() {
                        @Override public void onLocationChanged(Location location) { onLoc.accept(location); }
                        @Override public void onStatusChanged(String p, int s, Bundle b) { }
                        @Override public void onProviderEnabled(String p) { }
                        @Override public void onProviderDisabled(String p) { }
                    };
                    listeners.add(ll);
                    lm.requestSingleUpdate(prov, ll, Looper.getMainLooper());
                }
                pending[0]++;
            } catch (SecurityException | IllegalArgumentException e) {
                // sin permiso o proveedor no disponible: se prueba el siguiente
            }
        }

        if (pending[0] == 0) {
            h.post(finish);
        } else {
            h.postDelayed(finish, timeoutMs);
        }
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
