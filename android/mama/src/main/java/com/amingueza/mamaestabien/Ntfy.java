package com.amingueza.mamaestabien;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Mensajes entre los dos móviles a través de ntfy.sh, con el código privado como canal. */
final class Ntfy {
    private static final String BASE = "https://ntfy.sh/";

    /** Envía «ok». Devuelve true si llegó. */
    static boolean sendOk(String topic) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(BASE).openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            String hora = new java.text.SimpleDateFormat("HH:mm", new java.util.Locale("es", "ES")).format(new java.util.Date());
            JSONObject body = new JSONObject()
                    .put("topic", topic)
                    .put("title", "Mamá está bien")
                    .put("message", "ok · Ha pulsado «Estoy bien» a las " + hora)
                    .put("tags", new org.json.JSONArray().put("heart"));
            try (OutputStream o = c.getOutputStream()) {
                o.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = c.getResponseCode();
            return code >= 200 && code < 300;
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /**
     * Busca el último «ok» desde «sinceMs». Devuelve su hora (ms) o 0 si no hay.
     * Lanza IOException si no hay conexión.
     */
    static long lastOkSince(String topic, long sinceMs) throws IOException {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(BASE + topic + "/json?poll=1&since=" + (sinceMs / 1000)).openConnection();
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            if (c.getResponseCode() / 100 != 2) throw new IOException("HTTP " + c.getResponseCode());
            long last = 0;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    try {
                        JSONObject o = new JSONObject(line);
                        if ("message".equals(o.optString("event")) && o.optString("message").startsWith("ok")) {
                            long t = o.optLong("time") * 1000L;
                            if (t >= sinceMs && t > last) last = t;
                        }
                    } catch (Exception ignored) { }
                }
            }
            return last;
        } finally {
            if (c != null) c.disconnect();
        }
    }
}
