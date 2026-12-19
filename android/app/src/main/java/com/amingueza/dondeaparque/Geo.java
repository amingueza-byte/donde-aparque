package com.amingueza.dondeaparque;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.Locale;

/** Traduce coordenadas a «Calle, número» (necesita internet). */
final class Geo {
    interface Cb { void done(String street, String city); }

    static void lookup(Context ctx, double lat, double lng, Cb cb) {
        final Context app = ctx.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String street = null, city = null;
            try {
                if (Geocoder.isPresent()) {
                    @SuppressWarnings("deprecation")
                    List<Address> r = new Geocoder(app, new Locale("es", "ES")).getFromLocation(lat, lng, 1);
                    if (r != null && !r.isEmpty()) {
                        Address a = r.get(0);
                        String calle = a.getThoroughfare();
                        String num = a.getSubThoroughfare();
                        if (calle != null) street = num != null ? calle + ", " + num : calle;
                        else if (a.getMaxAddressLineIndex() >= 0) street = a.getAddressLine(0);
                        city = a.getLocality();
                    }
                }
            } catch (Exception ignored) { }
            final String s = street, c = city;
            main.post(() -> cb.done(s, c));
        }, "geocoder").start();
    }
}
