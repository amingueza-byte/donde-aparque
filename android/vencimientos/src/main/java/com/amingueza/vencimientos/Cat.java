package com.amingueza.vencimientos;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Categoría: nombre, icono, color, avisos y repetición por defecto. */
final class Cat {
    /** Todos los avisos posibles (días antes). Los bits de Item.notified siguen este orden. */
    static final int[] ALL_OFFSETS = {60, 45, 30, 14, 7, 1, 0};

    /** Paleta pastel: fondo e icono/texto. */
    static final int[] BG_LIGHT = {0xFFD6E8FF, 0xFFCDEFD9, 0xFFFFE3D3, 0xFFFFF1C2, 0xFFFFD9E4, 0xFFE4D7FF, 0xFFD2F1F4, 0xFFE8E2D9};
    static final int[] INK_LIGHT = {0xFF0B3A75, 0xFF0F3D24, 0xFF5C2400, 0xFF5C4400, 0xFF6B1B3A, 0xFF3E2A6B, 0xFF0E4A50, 0xFF4A3F33};
    /** Modo oscuro: contenedores oscuros con el tono pastel claro encima. */
    static final int[] BG_DARK = {0xFF1F3B63, 0xFF1F4D33, 0xFF5A3418, 0xFF4D3D10, 0xFF5C2238, 0xFF4A3A73, 0xFF1A4A4F, 0xFF4A4238};
    static final int[] INK_DARK = {0xFFD6E8FF, 0xFFCDEFD9, 0xFFFFDBC8, 0xFFFFE08A, 0xFFFFD9E4, 0xFFEADDFF, 0xFFC9F0F3, 0xFFEDE4D8};
    static boolean night = false;
    static int[] BG = BG_LIGHT;
    static int[] INK = INK_LIGHT;

    static void setNight(boolean n) {
        night = n;
        BG = n ? BG_DARK : BG_LIGHT;
        INK = n ? INK_DARK : INK_LIGHT;
    }

    static final String[] ICONS = {"pill", "park", "id", "pass", "shield", "cert", "itv", "tooth", "other",
            "paw", "heart", "book", "bag", "card", "home", "plane", "wrench", "gift", "dumb", "glasses",
            "star", "key", "doc", "phone", "bus", "leaf", "drop", "bolt", "wifi", "music", "cut"};

    String id, name, icon;
    int color;
    int[] offsets;
    int repeat;          // meses; 0 = no se repite
    boolean builtin;

    Cat(String id, String name, String icon, int color, int[] offsets, int repeat, boolean builtin) {
        this.id = id; this.name = name; this.icon = icon; this.color = color;
        this.offsets = offsets; this.repeat = repeat; this.builtin = builtin;
    }

    static List<Cat> builtins() {
        List<Cat> l = new ArrayList<>();
        l.add(new Cat("medicacion", "Medicación", "pill", 1, new int[]{30, 7, 1}, 0, true));
        l.add(new Cat("aparcamiento", "Tarjeta aparcamiento", "park", 0, new int[]{30, 7, 1}, 12, true));
        l.add(new Cat("dni", "DNI", "id", 5, new int[]{60, 30}, 120, true));
        l.add(new Cat("pasaporte", "Pasaporte", "pass", 5, new int[]{60, 30}, 120, true));
        l.add(new Cat("seguro", "Seguro del coche", "shield", 3, new int[]{45, 7, 1}, 12, true));
        l.add(new Cat("certificado", "Certificado digital", "cert", 5, new int[]{60, 30, 7, 1}, 0, true));
        l.add(new Cat("itv", "ITV", "itv", 0, new int[]{45, 7, 1}, 12, true));
        l.add(new Cat("boca", "Limpieza de boca", "tooth", 4, new int[]{45, 7, 1}, 12, true));
        l.add(new Cat("otro", "Otro", "other", 7, new int[]{30, 7, 1}, 0, true));
        return l;
    }

    int bg() { return BG[Math.max(0, Math.min(BG.length - 1, color))]; }
    int ink() { return INK[Math.max(0, Math.min(INK.length - 1, color))]; }

    static int iconRes(String key) {
        switch (key) {
            case "pill": return R.drawable.li_pill;
            case "park": return R.drawable.li_park;
            case "id": return R.drawable.li_id;
            case "pass": return R.drawable.li_pass;
            case "shield": return R.drawable.li_shield;
            case "cert": return R.drawable.li_cert;
            case "itv": return R.drawable.li_itv;
            case "tooth": return R.drawable.li_tooth;
            case "paw": return R.drawable.li_paw;
            case "heart": return R.drawable.li_heart;
            case "book": return R.drawable.li_book;
            case "bag": return R.drawable.li_bag;
            case "card": return R.drawable.li_card;
            case "home": return R.drawable.li_home;
            case "plane": return R.drawable.li_plane;
            case "wrench": return R.drawable.li_wrench;
            case "gift": return R.drawable.li_gift;
            case "dumb": return R.drawable.li_dumb;
            case "glasses": return R.drawable.li_glasses;
            case "star": return R.drawable.li_star;
            case "key": return R.drawable.li_key;
            case "doc": return R.drawable.li_doc;
            case "phone": return R.drawable.li_phone;
            case "bus": return R.drawable.li_bus;
            case "leaf": return R.drawable.li_leaf;
            case "drop": return R.drawable.li_drop;
            case "bolt": return R.drawable.li_bolt;
            case "wifi": return R.drawable.li_wifi;
            case "music": return R.drawable.li_music;
            case "cut": return R.drawable.li_cut;
            default: return R.drawable.li_other;
        }
    }

    /** «45 días antes, 7 días antes y el día anterior». */
    String offsetsText() {
        List<String> parts = new ArrayList<>();
        for (int o : offsets) parts.add(o == 0 ? "el mismo día" : o == 1 ? "el día anterior" : o + " días antes");
        if (parts.isEmpty()) return "sin avisos";
        if (parts.size() == 1) return parts.get(0);
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " y " + parts.get(parts.size() - 1);
    }

    JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            JSONArray a = new JSONArray();
            for (int x : offsets) a.put(x);
            o.put("id", id).put("name", name).put("icon", icon).put("color", color).put("off", a).put("rep", repeat);
        } catch (Exception ignored) { }
        return o;
    }

    static Cat fromJson(JSONObject o) {
        JSONArray a = o.optJSONArray("off");
        int[] off = new int[a == null ? 0 : a.length()];
        for (int i = 0; i < off.length; i++) off[i] = a.optInt(i);
        return new Cat(o.optString("id"), o.optString("name"), o.optString("icon", "other"),
                o.optInt("color", 7), off, o.optInt("rep"), false);
    }
}
