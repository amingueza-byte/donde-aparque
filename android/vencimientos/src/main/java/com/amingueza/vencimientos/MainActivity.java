package com.amingueza.vencimientos;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;

public class MainActivity extends Activity {

    /** Sugerencias: nombre, categoría, meses entre renovaciones. */
    private static final Object[][] PRESETS = {
            {"ITV", "coche", 12},
            {"Seguro del coche", "coche", 12},
            {"Carnet de conducir", "doc", 120},
            {"DNI", "doc", 120},
            {"Pasaporte", "doc", 120},
            {"Revisión de la caldera", "casa", 12},
            {"Seguro de casa", "casa", 12},
            {"Revisión médica", "salud", 12},
    };
    private static final String[] CATS = {"coche", "doc", "casa", "salud", "otro"};
    private static final String[] CAT_NAMES = {"Coche", "Documentos", "Casa", "Salud", "Otros"};
    private static final int[][] REPEATS = {{0}, {6}, {12}, {24}, {60}, {120}};
    private static final String[] REPEAT_NAMES = {"No se repite", "Cada 6 meses", "Cada año", "Cada 2 años", "Cada 5 años", "Cada 10 años"};

    private Store store;
    private LinearLayout col;
    private int ink, mute;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        ink = getColor(R.color.ink);
        mute = getColor(R.color.mute);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(getColor(R.color.bg));
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(20), dp(20), dp(120));
        sv.addView(col);
        root.addView(sv);

        // Botón flotante «Añadir»
        LinearLayout fab = new LinearLayout(this);
        fab.setGravity(Gravity.CENTER_VERTICAL);
        fab.setBackground(Ui.ripple(this, getColor(R.color.peach), 20, 0));
        fab.setElevation(dp(6));
        fab.setPadding(dp(18), 0, dp(22), 0);
        fab.setClickable(true);
        ImageView plus = new ImageView(this);
        plus.setImageResource(R.drawable.ic_add);
        plus.setImageTintList(ColorStateList.valueOf(getColor(R.color.peachInk)));
        fab.addView(plus, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView ft = Ui.text(this, "Añadir", 16, getColor(R.color.peachInk), true);
        ft.setPadding(dp(10), 0, 0, 0);
        fab.addView(ft);
        fab.setOnClickListener(v -> edit(null, null));
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, dp(60), Gravity.BOTTOM | Gravity.END);
        flp.setMargins(0, 0, dp(20), dp(28));
        root.addView(fab, flp);
        setContentView(root);

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Reminders.run(this);
        render();
    }

    // ================= Pantalla =================

    private void render() {
        col.removeAllViews();
        List<Item> items = store.all();

        TextView title = Ui.text(this, "Vencimientos", 30, ink, false);
        col.addView(title);
        String sub;
        if (items.isEmpty()) sub = "Que no se te pase ninguna fecha.";
        else {
            Item first = items.get(0);
            int d = first.daysLeft();
            sub = d < 0 ? "¡Ojo! " + first.name + " " + Reminders.when(first) + "."
                    : "Lo próximo: " + first.name + (d == 0 ? ", hoy." : d == 1 ? ", mañana." : " en " + d + " días.");
        }
        TextView s = Ui.text(this, sub, 15, mute, false);
        s.setPadding(0, dp(4), 0, dp(6));
        col.addView(s);

        if (items.isEmpty()) {
            empty();
            return;
        }
        for (Item it : items) itemCard(it);
        TextView hint = Ui.text(this, "Te aviso 30 días antes, 7 días antes, el día anterior y el mismo día, a las 10:00.", 13, mute, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(8), dp(18), dp(8), 0);
        col.addView(hint);
    }

    private void empty() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.round(this, getColor(R.color.card), 28));
        c.setPadding(dp(22), dp(24), dp(22), dp(22));
        c.addView(Ui.text(this, "Aún no tienes vencimientos", 18, ink, true));
        TextView t = Ui.text(this, "Toca una sugerencia para empezar:", 14, mute, false);
        t.setPadding(0, dp(4), 0, dp(10));
        c.addView(t);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = null;
        for (int i = 0; i < PRESETS.length; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams rl = match();
                rl.topMargin = dp(8);
                grid.addView(row, rl);
            }
            final Object[] p = PRESETS[i];
            Button chip = Ui.button(this, (String) p[0], getColor(R.color.btn), ink, 14, 14, getColor(R.color.line));
            chip.setOnClickListener(v -> edit(null, p));
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, dp(48), 1f);
            if (i % 2 == 1) cl.leftMargin = dp(8);
            row.addView(chip, cl);
        }
        c.addView(grid);
        LinearLayout.LayoutParams lp = match();
        lp.topMargin = dp(16);
        col.addView(c, lp);
    }

    private void itemCard(Item it) {
        int d = it.daysLeft();
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.ripple(this, getColor(R.color.card), 24, 0));
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        c.setClickable(true);
        c.setOnClickListener(v -> edit(it, null));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int ci = catIndex(it.cat);
        ImageView icon = new ImageView(this);
        icon.setImageResource(catIcon(ci));
        icon.setImageTintList(ColorStateList.valueOf(getColor(catInk(ci))));
        icon.setBackground(Ui.round(this, getColor(catBg(ci)), 999));
        icon.setPadding(dp(10), dp(10), dp(10), dp(10));
        row.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(14), 0, dp(8), 0);
        mid.addView(Ui.text(this, it.name, 17, ink, true));
        String sub = Reminders.date(it.due) + (it.repeatMonths > 0 ? " · " + repeatName(it.repeatMonths).toLowerCase() : "");
        TextView st = Ui.text(this, sub, 13, mute, false);
        st.setPadding(0, dp(2), 0, 0);
        mid.addView(st);
        if (!it.note.isEmpty()) {
            TextView nt = Ui.text(this, it.note, 13, mute, false);
            nt.setPadding(0, dp(2), 0, 0);
            mid.addView(nt);
        }
        row.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        String chip = d < 0 ? "Vencido" : d == 0 ? "Hoy" : d == 1 ? "Mañana" : d < 60 ? d + " días"
                : d < 730 ? Math.round(d / 30.4) + " meses" : Math.round(d / 365.0) + " años";
        int bg = d <= 7 ? R.color.coral : d <= 30 ? R.color.peach : R.color.mint;
        int fg = d <= 7 ? R.color.coralInk : d <= 30 ? R.color.peachInk : R.color.mintInk;
        TextView ch = Ui.text(this, chip, 13, getColor(fg), true);
        ch.setBackground(Ui.round(this, getColor(bg), 10));
        ch.setGravity(Gravity.CENTER);
        ch.setPadding(dp(10), 0, dp(10), 0);
        row.addView(ch, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(30)));
        c.addView(row);

        if (d <= 30) {
            Button renew = Ui.button(this, it.repeatMonths > 0 ? "Ya está renovado" : "Ya está renovado: poner nueva fecha",
                    getColor(R.color.btn), ink, 14, 14, getColor(R.color.line));
            renew.setOnClickListener(v -> {
                if (it.repeatMonths > 0) {
                    it.renew();
                    store.put(it);
                    Reminders.run(this);
                    render();
                } else {
                    pickDate(it.due, t -> {
                        it.due = t;
                        it.resetNotified();
                        store.put(it);
                        Reminders.run(this);
                        render();
                    });
                }
            });
            LinearLayout.LayoutParams rl = match(dp(44));
            rl.topMargin = dp(12);
            c.addView(renew, rl);
        }

        LinearLayout.LayoutParams lp = match();
        lp.topMargin = dp(12);
        col.addView(c, lp);
    }

    // ================= Añadir / editar =================

    private void edit(Item existing, Object[] preset) {
        final Item it = existing != null ? existing : new Item();
        if (existing == null) {
            it.id = System.currentTimeMillis();
            Calendar c = Calendar.getInstance();
            c.add(Calendar.MONTH, 1);
            it.due = Item.midnight(c.getTimeInMillis());
            it.repeatMonths = 12;
            if (preset != null) {
                it.name = (String) preset[0];
                it.cat = (String) preset[1];
                it.repeatMonths = (Integer) preset[2];
            }
        }
        final long[] due = {it.due};
        final int[] rep = {it.repeatMonths};
        final String[] cat = {it.cat};

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(8), dp(22), 0);

        EditText name = field("Nombre (p. ej. ITV)", it.name);
        Button dateBtn = Ui.button(this, "Vence el " + Reminders.date(due[0]), getColor(R.color.sky1), getColor(R.color.skyInk), 16, 15, 0);
        Button repBtn = Ui.button(this, repeatName(rep[0]), getColor(R.color.btn), ink, 16, 15, getColor(R.color.line));
        EditText note = field("Nota (opcional): matrícula, nº de póliza…", it.note);

        // Sugerencias (solo al añadir)
        if (existing == null) {
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout chips = new LinearLayout(this);
            for (Object[] p : PRESETS) {
                Button chip = Ui.button(this, (String) p[0], getColor(R.color.lav), getColor(R.color.lavInk), 12, 13, 0);
                chip.setOnClickListener(v -> {
                    name.setText((String) p[0]);
                    cat[0] = (String) p[1];
                    rep[0] = (Integer) p[2];
                    repBtn.setText(repeatName(rep[0]));
                });
                LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40));
                cl.rightMargin = dp(8);
                chips.addView(chip, cl);
            }
            hs.addView(chips);
            box.addView(hs, match());
        }

        LinearLayout.LayoutParams fl = match(dp(52));
        fl.topMargin = dp(12);
        box.addView(name, fl);

        // Categorías
        LinearLayout cats = new LinearLayout(this);
        final ImageView[] catViews = new ImageView[CATS.length];
        for (int k = 0; k < CATS.length; k++) {
            final int kk = k;
            LinearLayout one = new LinearLayout(this);
            one.setOrientation(LinearLayout.VERTICAL);
            one.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView iv = new ImageView(this);
            iv.setImageResource(catIcon(k));
            iv.setPadding(dp(10), dp(10), dp(10), dp(10));
            catViews[k] = iv;
            one.addView(iv, new LinearLayout.LayoutParams(dp(44), dp(44)));
            TextView lbl = Ui.text(this, CAT_NAMES[k], 11, mute, false);
            lbl.setGravity(Gravity.CENTER);
            one.addView(lbl);
            one.setOnClickListener(v -> {
                cat[0] = CATS[kk];
                paintCats(catViews, cat[0]);
            });
            cats.addView(one, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        paintCats(catViews, cat[0]);
        LinearLayout.LayoutParams cl = match();
        cl.topMargin = dp(14);
        box.addView(cats, cl);

        dateBtn.setOnClickListener(v -> pickDate(due[0], t -> {
            due[0] = t;
            dateBtn.setText("Vence el " + Reminders.date(t));
        }));
        repBtn.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("¿Cada cuánto se renueva?")
                .setItems(REPEAT_NAMES, (d, w) -> {
                    rep[0] = REPEATS[w][0];
                    repBtn.setText(REPEAT_NAMES[w]);
                }).show());
        LinearLayout.LayoutParams bl = match(dp(52));
        bl.topMargin = dp(14);
        box.addView(dateBtn, bl);
        LinearLayout.LayoutParams rl = match(dp(52));
        rl.topMargin = dp(10);
        box.addView(repBtn, rl);
        LinearLayout.LayoutParams nl = match(dp(52));
        nl.topMargin = dp(10);
        box.addView(note, nl);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);

        AlertDialog.Builder ab = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Nuevo vencimiento" : "Editar")
                .setView(sv)
                .setPositiveButton("Guardar", null)
                .setNegativeButton("Cancelar", null);
        if (existing != null) ab.setNeutralButton("Borrar", (d, w) -> new AlertDialog.Builder(this)
                .setMessage("¿Borrar «" + it.name + "»?")
                .setPositiveButton("Borrar", (d2, w2) -> {
                    store.remove(it.id);
                    Reminders.run(this);
                    render();
                }).setNegativeButton("Cancelar", null).show());
        AlertDialog dlg = ab.create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) {
                name.setError("Escribe un nombre");
                return;
            }
            boolean dateChanged = due[0] != it.due;
            it.name = n;
            it.cat = cat[0];
            it.repeatMonths = rep[0];
            it.note = note.getText().toString().trim();
            it.due = due[0];
            if (existing == null || dateChanged) it.resetNotified();
            store.put(it);
            Reminders.run(this);
            render();
            dlg.dismiss();
        }));
        dlg.show();
    }

    private void paintCats(ImageView[] views, String sel) {
        for (int k = 0; k < views.length; k++) {
            boolean on = CATS[k].equals(sel);
            views[k].setBackground(Ui.round(this, on ? getColor(catBg(k)) : Color.TRANSPARENT, 999));
            views[k].setImageTintList(ColorStateList.valueOf(on ? getColor(catInk(k)) : mute));
        }
    }

    interface DateCb { void picked(long t); }

    private void pickDate(long initial, DateCb cb) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(initial);
        new DatePickerDialog(this, (v, y, m, d) -> {
            Calendar r = Calendar.getInstance();
            r.set(y, m, d, 0, 0, 0);
            cb.picked(Item.midnight(r.getTimeInMillis()));
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    // ================= Utilidades =================

    private EditText field(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setTextColor(ink);
        e.setHintTextColor(mute);
        e.setTextSize(15);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setBackground(Ui.round(this, getColor(R.color.btn), 16));
        e.setPadding(dp(16), 0, dp(16), 0);
        return e;
    }

    private static String repeatName(int months) {
        for (int k = 0; k < REPEATS.length; k++) if (REPEATS[k][0] == months) return REPEAT_NAMES[k];
        return months % 12 == 0 ? "Cada " + (months / 12) + " años" : "Cada " + months + " meses";
    }

    private static int catIndex(String c) {
        for (int k = 0; k < CATS.length; k++) if (CATS[k].equals(c)) return k;
        return CATS.length - 1;
    }

    private static int catIcon(int k) {
        switch (k) {
            case 0: return R.drawable.ic_cat_coche;
            case 1: return R.drawable.ic_cat_doc;
            case 2: return R.drawable.ic_cat_casa;
            case 3: return R.drawable.ic_cat_salud;
            default: return R.drawable.ic_cat_otro;
        }
    }

    private static int catBg(int k) {
        switch (k) {
            case 0: return R.color.sky1;
            case 1: return R.color.lav;
            case 2: return R.color.peach;
            case 3: return R.color.mint;
            default: return R.color.line;
        }
    }

    private static int catInk(int k) {
        switch (k) {
            case 0: return R.color.skyInk;
            case 1: return R.color.lavInk;
            case 2: return R.color.peachInk;
            case 3: return R.color.mintInk;
            default: return R.color.ink;
        }
    }

    private LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams match(int h) {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h);
    }

    private int dp(float v) { return Ui.dp(this, v); }
}
