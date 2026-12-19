package com.amingueza.vencimientos;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Guarda los vencimientos en el móvil. */
final class Store {
    private final SharedPreferences p;

    Store(Context c) { p = c.getApplicationContext().getSharedPreferences("items", Context.MODE_PRIVATE); }

    List<Item> all() {
        List<Item> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString("list", "[]"));
            for (int i = 0; i < a.length(); i++) l.add(Item.fromJson(a.getJSONObject(i)));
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
        List<Item> l = all();
        List<Item> out = new ArrayList<>();
        for (Item i : l) if (i.id != id) out.add(i);
        saveAll(out);
    }
}
