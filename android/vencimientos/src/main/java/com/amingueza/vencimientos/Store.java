package com.amingueza.vencimientos;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Guarda vencimientos y categorías propias en el móvil. */
final class Store {
    private static final java.util.Map<String, String> OLD_CATS = new java.util.HashMap<>();
    static {
        OLD_CATS.put("coche", "otro");
        OLD_CATS.put("doc", "otro");
        OLD_CATS.put("casa", "otro");
        OLD_CATS.put("salud", "otro");
    }

    private final SharedPreferences p;

    Store(Context c) { p = c.getApplicationContext().getSharedPreferences("items", Context.MODE_PRIVATE); }

    // ---- vencimientos ----
    List<Item> all() {
        List<Item> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString("list", "[]"));
            for (int i = 0; i < a.length(); i++) {
                Item it = Item.fromJson(a.getJSONObject(i));
                if (OLD_CATS.containsKey(it.cat)) it.cat = OLD_CATS.get(it.cat);
                if (cat(it.cat) == null) it.cat = "otro";
                l.add(it);
            }
        } catch (Exception ignored) { }
        Collections.sort(l, (x, y) -> Long.compare(x.due, y.due));
        return l;
    }

    void saveAll(List<Item> l) {
        JSONArray a = new JSONArray();
        for (Item i : l) a.put(i.toJson());
        p.edit().putString("list", a.toString()).apply();
    }

    void put(Item it) {
        List<Item> l = all();
        boolean found = false;
        for (int k = 0; k < l.size(); k++) if (l.get(k).id == it.id) { l.set(k, it); found = true; }
        if (!found) l.add(it);
        saveAll(l);
    }

    void remove(long id) {
        List<Item> out = new ArrayList<>();
        for (Item i : all()) if (i.id != id) out.add(i);
        saveAll(out);
    }

    // ---- categorías ----
    List<Cat> customCats() {
        List<Cat> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString("cats", "[]"));
            for (int i = 0; i < a.length(); i++) l.add(Cat.fromJson(a.getJSONObject(i)));
        } catch (Exception ignored) { }
        return l;
    }

    /** Todas: las fijas (con «Otro» al final) y las propias antes de «Otro». */
    List<Cat> cats() {
        List<Cat> l = Cat.builtins();
        Cat otro = l.remove(l.size() - 1);
        l.addAll(customCats());
        l.add(otro);
        return l;
    }

    Cat cat(String id) {
        for (Cat c : cats()) if (c.id.equals(id)) return c;
        return null;
    }

    Cat catOrOther(String id) {
        Cat c = cat(id);
        return c != null ? c : cat("otro");
    }

    void putCat(Cat c) {
        List<Cat> l = customCats();
        boolean found = false;
        for (int k = 0; k < l.size(); k++) if (l.get(k).id.equals(c.id)) { l.set(k, c); found = true; }
        if (!found) l.add(c);
        JSONArray a = new JSONArray();
        for (Cat x : l) a.put(x.toJson());
        p.edit().putString("cats", a.toString()).apply();
    }

    /** Borra una categoría propia; sus vencimientos pasan a «Otro». */
    void removeCat(String id) {
        List<Cat> l = customCats();
        JSONArray a = new JSONArray();
        for (Cat x : l) if (!x.id.equals(id)) a.put(x.toJson());
        p.edit().putString("cats", a.toString()).apply();
        List<Item> items = all();
        for (Item i : items) if (i.cat.equals(id)) i.cat = "otro";
        saveAll(items);
    }
}
