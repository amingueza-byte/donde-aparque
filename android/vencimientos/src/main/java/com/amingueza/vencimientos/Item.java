package com.amingueza.vencimientos;

import org.json.JSONObject;

import java.util.Calendar;

/** Un vencimiento: ITV, seguro, DNI… */
final class Item {
    static final int[] OFFSETS = {30, 7, 1, 0};   // días antes en los que se avisa

    long id;
    String name = "";
    String cat = "otro";
    long due;            // medianoche del día que vence
    int repeatMonths;    // 0 = no se repite
    String note = "";
    int notified;        // bits de OFFSETS ya avisados

    JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id).put("name", name).put("cat", cat).put("due", due)
                    .put("rep", repeatMonths).put("note", note).put("ntf", notified);
        } catch (Exception ignored) { }
        return o;
    }

    static Item fromJson(JSONObject o) {
        Item i = new Item();
        i.id = o.optLong("id");
        i.name = o.optString("name");
        i.cat = o.optString("cat", "otro");
        i.due = o.optLong("due");
        i.repeatMonths = o.optInt("rep");
        i.note = o.optString("note");
        i.notified = o.optInt("ntf");
        return i;
    }

    static long midnight(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Días que faltan (negativo si ya venció). */
    int daysLeft() {
        long today = midnight(System.currentTimeMillis());
        return (int) Math.round((midnight(due) - today) / 86_400_000.0);
    }

    /** Momento del aviso «off» días antes, a las 10:00. */
    long reminderAt(int off) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(due);
        c.add(Calendar.DAY_OF_YEAR, -off);
        c.set(Calendar.HOUR_OF_DAY, 10);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Pasa a la siguiente fecha (renovado). */
    void renew() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(due);
        long today = midnight(System.currentTimeMillis());
        do { c.add(Calendar.MONTH, Math.max(1, repeatMonths)); } while (c.getTimeInMillis() < today);
        due = midnight(c.getTimeInMillis());
        notified = 0;
    }

    /** Al cambiar la fecha a mano, marca como ya avisados los avisos que quedan en el pasado. */
    void resetNotified() {
        notified = 0;
        long now = System.currentTimeMillis();
        for (int k = 0; k < OFFSETS.length; k++) if (reminderAt(OFFSETS[k]) <= now) notified |= (1 << k);
    }
}
