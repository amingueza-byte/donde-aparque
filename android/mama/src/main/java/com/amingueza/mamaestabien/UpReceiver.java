package com.amingueza.mamaestabien;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.nio.charset.StandardCharsets;

/** Recibe de ntfy la dirección propia y los mensajes al instante del otro móvil. */
public class UpReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (a == null) return;
        Cfg f = new Cfg(c);
        String token = i.getStringExtra("token");
        if (token == null || !token.equals(f.upToken())) return;
        String id = i.getStringExtra("id");

        switch (a) {
            case "org.unifiedpush.android.connector.NEW_ENDPOINT": {
                Push.ack(c, token, id);
                String ep = i.getStringExtra("endpoint");
                if (ep != null && !ep.equals(f.myEndpoint())) {
                    f.setMyEndpoint(ep);
                    f.setEpSent(0);
                    PendingResult pr = goAsync();
                    new Thread(() -> { try { Sync.publishEndpoint(c, true); } finally { pr.finish(); } }).start();
                }
                break;
            }
            case "org.unifiedpush.android.connector.UNREGISTERED":
            case "org.unifiedpush.android.connector.REGISTRATION_FAILED":
                f.setMyEndpoint(null);
                break;
            case "org.unifiedpush.android.connector.MESSAGE": {
                Push.ack(c, token, id);
                byte[] b = i.getByteArrayExtra("bytesMessage");
                String m = b != null ? new String(b, StandardCharsets.UTF_8) : i.getStringExtra("message");
                if (m != null) handle(c, f, m.trim());
                break;
            }
        }
    }

    static void handle(Context c, Cfg f, String m) {
        if (Cfg.MAMA.equals(f.mode())) {
            if (m.startsWith("ask:")) {
                long t = parse(m.substring(4), System.currentTimeMillis());
                if (t <= f.adhoc()) return;                 // ya recibido
                f.setAdhoc(t);
                Asker.ask(c, t, 0);
            } else if (m.startsWith("ack:")) {
                f.setLastAck(System.currentTimeMillis());
                String name = m.substring(4).trim();
                Notif.ackReceived(c, name.isEmpty() ? f.myName() : name);
            }
        } else if (Cfg.YO.equals(f.mode())) {
            if (m.startsWith("ok:")) {
                long t = parse(m.substring(3), System.currentTimeMillis());
                f.setLastOk(t);
                Notif.okReceived(c, t);
            }
        }
    }

    private static long parse(String s, long def) {
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return def; }
    }
}
