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
    static boolean sendOk(String topic) { return sendOk(topic, null, null); }

    static boolean sendOk(String topic, String ackTopic, String name) {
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
            if (ackTopic != null && name != null && !name.isEmpty()) {
                // En la app ntfy aparece un botón que responde directamente a mamá
                body.put("actions", new org.json.JSONArray().put(new JSONObject()
                        .put("action", "http").put("label", "Me alegro 😊👍")
                        .put("url", BASE + ackTopic).put("method", "POST")
                        .put("body", "ack:" + name).put("clear", true)));
            }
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

    /** Publica las horas («cfg:720,1200»). Devuelve true si llegó. */
    static boolean sendCfg(String cfgTopic, int t1, int t2, String name) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(BASE + cfgTopic).openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            c.setDoOutput(true);
            try (OutputStream o = c.getOutputStream()) {
                o.write(("cfg:" + t1 + "," + t2 + "," + name.replace(",", " ")).getBytes(StandardCharsets.UTF_8));
            }
            return c.getResponseCode() / 100 == 2;
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Nombre que venía en la última configuración leída. */
    static String lastCfgName = null;

    /** La configuración más reciente desde «sinceMs»: {hora_ms, t1, t2} o null. */
    static long[] lastCfgSince(String cfgTopic, long sinceMs) throws IOException {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(BASE + cfgTopic + "/json?poll=1&since=" + (sinceMs / 1000)).openConnection();
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            if (c.getResponseCode() / 100 != 2) throw new IOException("HTTP " + c.getResponseCode());
            long[] best = null;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    try {
                        JSONObject o = new JSONObject(line.trim());
                        String m = o.optString("message");
                        if (!"message".equals(o.optString("event")) || !m.startsWith("cfg:")) continue;
                        String[] p = m.substring(4).split(",");
                        long t = o.optLong("time") * 1000L;
                        if (best == null || t > best[0]) {
                            best = new long[]{t, Long.parseLong(p[0].trim()), Long.parseLong(p[1].trim())};
                            lastCfgName = p.length > 2 ? p[2].trim() : null;
                        }
                    } catch (Exception ignored) { }
                }
            }
            return best;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Mi móvil: responde «me alegro». */
    static boolean sendAck(String ackTopic, String name) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(BASE + ackTopic).openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            c.setDoOutput(true);
            try (OutputStream o = c.getOutputStream()) {
                o.write(("ack:" + name).getBytes(StandardCharsets.UTF_8));
            }
            return c.getResponseCode() / 100 == 2;
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Móvil de mamá: último «me alegro» desde «sinceMs»: {hora_ms} y el nombre en lastAckName. */
    static String lastAckName = null;

    static long lastAckSince(String ackTopic, long sinceMs) throws IOException {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(BASE + ackTopic + "/json?poll=1&since=" + (sinceMs / 1000)).openConnection();
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            if (c.getResponseCode() / 100 != 2) throw new IOException("HTTP " + c.getResponseCode());
            long last = 0;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    try {
                        JSONObject o = new JSONObject(line.trim());
                        String m = o.optString("message");
                        if (!"message".equals(o.optString("event")) || !m.startsWith("ack")) continue;
                        long t = o.optLong("time") * 1000L;
                        if (t > last) {
                            last = t;
                            lastAckName = m.startsWith("ack:") ? m.substring(4).trim() : null;
                        }
                    } catch (Exception ignored) { }
                }
            }
            return last;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Publica un texto simple en un canal. */
    static boolean publish(String topic, String text) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(BASE + topic).openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            c.setDoOutput(true);
            try (OutputStream o = c.getOutputStream()) {
                o.write(text.getBytes(StandardCharsets.UTF_8));
            }
            return c.getResponseCode() / 100 == 2;
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Último mensaje con ese prefijo desde «sinceMs»: {texto sin prefijo, hora_ms} o null. */
    static String[] lastWithPrefix(String topic, long sinceMs, String prefix) throws IOException {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(BASE + topic + "/json?poll=1&since=" + (sinceMs / 1000)).openConnection();
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            if (c.getResponseCode() / 100 != 2) throw new IOException("HTTP " + c.getResponseCode());
            String[] best = null;
            long bestT = 0;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    try {
                        JSONObject o = new JSONObject(line.trim());
                        String m = o.optString("message");
                        long t = o.optLong("time") * 1000L;
                        if ("message".equals(o.optString("event")) && m.startsWith(prefix) && t > bestT) {
                            bestT = t;
                            best = new String[]{m.substring(prefix.length()), String.valueOf(t)};
                        }
                    } catch (Exception ignored) { }
                }
            }
            return best;
        } finally {
            if (c != null) c.disconnect();
        }
    }
}
