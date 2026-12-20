package com.amingueza.mamaestabien;

import android.app.BroadcastOptions;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Avisos al instante con UnifiedPush, usando la app ntfy como «cartero».
 * Cada móvil obtiene una dirección (endpoint) y se la pasa al otro por el canal del código.
 */
final class Push {
    static final String NTFY = "io.heckel.ntfy";

    static boolean ntfyInstalled(Context c) {
        try {
            c.getPackageManager().getPackageInfo(NTFY, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** Pide a ntfy una dirección para recibir avisos. La respuesta llega a UpReceiver. */
    static void register(Context c) {
        if (!ntfyInstalled(c)) return;
        Cfg f = new Cfg(c);
        String token = f.upToken();
        if (token == null) {
            token = UUID.randomUUID().toString();
            f.setUpToken(token);
        }
        Intent i = new Intent("org.unifiedpush.android.distributor.REGISTER")
                .setPackage(NTFY)
                .putExtra("token", token)
                .putExtra("message", "Mamá está bien")
                .putExtra("application", c.getPackageName())
                .putExtra("pi", PendingIntent.getBroadcast(c, 0,
                        new Intent().setPackage("org.unifiedpush.dummy_app"), PendingIntent.FLAG_IMMUTABLE));
        if (Build.VERSION.SDK_INT >= 34) {
            BroadcastOptions o = BroadcastOptions.makeBasic();
            o.setShareIdentityEnabled(true);
            c.sendBroadcast(i, null, o.toBundle());
        } else {
            c.sendBroadcast(i);
        }
    }

    static void ack(Context c, String token, String id) {
        if (id == null) return;
        Intent i = new Intent("org.unifiedpush.android.distributor.MESSAGE_ACK")
                .setPackage(NTFY).putExtra("token", token).putExtra("id", id);
        c.sendBroadcast(i);
    }

    /** Envía un mensaje a la dirección del otro móvil. */
    static boolean send(String endpoint, String text) {
        if (endpoint == null || endpoint.isEmpty()) return false;
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(endpoint).openConnection();
            h.setRequestMethod("POST");
            h.setConnectTimeout(10_000);
            h.setReadTimeout(10_000);
            h.setDoOutput(true);
            h.setRequestProperty("Priority", "5");
            try (OutputStream o = h.getOutputStream()) {
                o.write(text.getBytes(StandardCharsets.UTF_8));
            }
            return h.getResponseCode() / 100 == 2;
        } catch (Exception e) {
            return false;
        } finally {
            if (h != null) h.disconnect();
        }
    }
}
