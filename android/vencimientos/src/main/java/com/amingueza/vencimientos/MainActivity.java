package com.amingueza.vencimientos;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    private static final int[] REPEATS = {0, 6, 12, 24, 36, 48, 60, 120};
    private static final int SOON_DAYS = 45;

    private Store store;
    private LinearLayout col;
    private int ink, mute, line, surface;
    private String filter = null;   // id de categoría o null = todas
    private boolean night;
    private int PEACH, PEACH_INK, MINT, MINT_INK, SEL, SEL_INK, OUTLINE, OFF_INK, PRIMARY, ON_PRIMARY, FAB, FAB_INK, TILE, FIELD;

    private int c(int light, int dark) { return night ? dark : light; }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        Cat.setNight((getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES);
        ink = getColor(R.color.ink);
        mute = getColor(R.color.mute);
        line = getColor(R.color.line);
        surface = getColor(R.color.btn);
        night = Cat.night;
        // Colores que cambian en modo oscuro
        PEACH = c(0xFFFFE3D3, 0xFF5A3418); PEACH_INK = c(0xFF5C2400, 0xFFFFDBC8);
        MINT = c(0xFFCDEFD9, 0xFF1F4D33); MINT_INK = c(0xFF0F3D24, 0xFFCDEFD9);
        SEL = c(0xFFE8DEF8, 0xFF4A4458); SEL_INK = c(0xFF1D192B, 0xFFE8DEF8);
        OUTLINE = c(0xFFCAC4D0, 0xFF938F99); OFF_INK = c(0xFF49454F, 0xFFE6E0E9);
        PRIMARY = c(0xFF21005D, 0xFFD0BCFF); ON_PRIMARY = c(0xFFFFFFFF, 0xFF381E72);
        FAB = c(0xFFE8DEF8, 0xFF4F378B); FAB_INK = c(0xFF21005D, 0xFFEADDFF);
        TILE = c(getColor(R.color.card), 0xFF2B2930);
        FIELD = c(surface, getColor(R.color.bg));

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
        fab.setBackground(Ui.ripple(this, FAB, 20, 0));
        fab.setElevation(dp(6));
        fab.setPadding(dp(18), 0, dp(22), 0);
        fab.setClickable(true);
        fab.addView(icon("plus", FAB_INK, 24), new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView ft = Ui.text(this, "Añadir", 16, FAB_INK, true);
        ft.setPadding(dp(10), 0, 0, 0);
        fab.addView(ft);
        fab.setOnClickListener(v -> editItem(null));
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

    // ===================== Pantalla principal =====================

    private void render() {
        col.removeAllViews();
        List<Item> items = store.all();
        int soon = 0;
        for (Item it : items) if (it.daysLeft() <= SOON_DAYS) soon++;

        col.addView(Ui.text(this, "Avísame", 30, ink, false));
        String sub = items.isEmpty() ? "Que no se te pase ninguna fecha."
                : items.size() + (items.size() == 1 ? " fecha guardada" : " fechas guardadas") + (soon > 0 ? " · " + soon + " pronto" : "");
        TextView s = Ui.text(this, sub, 15, mute, false);
        s.setPadding(0, dp(2), 0, 0);
        col.addView(s);

        if (items.isEmpty()) {
            empty();
            return;
        }

        hero(items.get(0));
        filters(items);

        List<Item> near = new ArrayList<>(), later = new ArrayList<>();
        for (Item it : items) {
            if (filter != null && !filter.equals(it.cat)) continue;
            (it.daysLeft() <= SOON_DAYS ? near : later).add(it);
        }
        if (!near.isEmpty()) {
            section("PRONTO");
            for (Item it : near) itemCard(it);
        }
        if (!later.isEmpty()) {
            section("MÁS ADELANTE");
            for (Item it : later) itemCard(it);
        }
    }

    private void hero(Item it) {
        Cat cat = store.catOrOther(it.cat);
        int d = it.daysLeft();
        boolean urgent = d <= SOON_DAYS;
        int c1 = urgent ? c(0xFFFFE3D3, 0xFF5A3418) : c(0xFFDDF3E5, 0xFF1F4D33);
        int c2 = urgent ? c(0xFFFFD0BC, 0xFF4A2810) : c(0xFFC6EBD3, 0xFF173D28);
        int fg = urgent ? PEACH_INK : MINT_INK;
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        g.setCornerRadius(dp(28));
        h.setBackground(g);
        h.setPadding(dp(18), dp(18), dp(18), dp(18));
        h.setClickable(true);
        h.setOnClickListener(v -> editItem(it));

        LinearLayout num = new LinearLayout(this);
        num.setOrientation(LinearLayout.VERTICAL);
        num.setGravity(Gravity.CENTER);
        num.setBackground(Ui.round(this, c(0xA6FFFFFF, 0x47000000), 24));
        String big = d < 0 ? "!" : d < 100 ? String.valueOf(d) : String.valueOf(Math.round(d / 30.4));
        String unit = d < 0 ? "vencido" : d == 1 ? "día" : d < 100 ? "días" : "meses";
        TextView bigT = Ui.text(this, big, 40, fg, true);
        bigT.setGravity(Gravity.CENTER);
        bigT.setIncludeFontPadding(false);
        TextView unitT = Ui.text(this, unit, 13, fg, true);
        unitT.setGravity(Gravity.CENTER);
        num.addView(bigT, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        num.addView(unitT, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        h.addView(num, new LinearLayout.LayoutParams(dp(88), dp(88)));

        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(16), 0, 0, 0);
        t.addView(Ui.text(this, it.name, 18, fg, true));
        String tip = Reminders.tip(it, cat);
        TextView dd = Ui.text(this, "Vence el " + Reminders.dayMonth(it.due) + "." + (tip.isEmpty() ? "" : "\n" + tip), 14, fg, false);
        dd.setAlpha(0.85f);
        dd.setPadding(0, dp(2), 0, 0);
        t.addView(dd);
        h.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams lp = match();
        lp.topMargin = dp(18);
        col.addView(h, lp);
    }

    private void filters(List<Item> items) {
        Set<String> used = new LinkedHashSet<>();
        for (Cat c : store.cats()) for (Item it : items) if (it.cat.equals(c.id)) { used.add(c.id); break; }
        if (used.size() < 2) { filter = null; return; }
        if (filter != null && !used.contains(filter)) filter = null;
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.addView(filterChip("Todas", null));
        for (String id : used) row.addView(filterChip(store.catOrOther(id).name, id));
        hs.addView(row);
        LinearLayout.LayoutParams lp = match();
        lp.topMargin = dp(16);
        col.addView(hs, lp);
    }

    private View filterChip(String label, String id) {
        boolean on = (id == null && filter == null) || (id != null && id.equals(filter));
        TextView t = Ui.text(this, label, 13, on ? SEL_INK : OFF_INK, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable d = Ui.round(this, on ? SEL : Color.TRANSPARENT, 10);
        if (!on) d.setStroke(dp(1), OUTLINE);
        t.setBackground(d);
        t.setOnClickListener(v -> { filter = id; render(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
        lp.rightMargin = dp(8);
        t.setLayoutParams(lp);
        return t;
    }

    private void section(String title) {
        TextView t = Ui.text(this, title, 13, mute, true);
        t.setLetterSpacing(0.03f);
        t.setPadding(dp(4), dp(20), 0, dp(8));
        col.addView(t);
    }

    private void itemCard(Item it) {
        Cat cat = store.catOrOther(it.cat);
        int d = it.daysLeft();
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.ripple(this, c(surface, getColor(R.color.card)), 22, c(getColor(R.color.line), 0xFF2B2930)));
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        c.setClickable(true);
        c.setOnClickListener(v -> editItem(it));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(iconBox(cat, 48, 26));

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(14), 0, dp(10), 0);
        mid.addView(Ui.text(this, it.name, 16, ink, true));
        String sub;
        if ("certificado".equals(cat.id) && d > 60) sub = Reminders.shortDate(it.due) + " · renovable desde el " + Reminders.dayMonth(it.due - 60L * 86_400_000L);
        else sub = Reminders.shortDate(it.due) + (it.repeatMonths > 0 ? " · " + repeatName(it.repeatMonths).toLowerCase() : "");
        TextView st = Ui.text(this, sub, 13, mute, false);
        st.setPadding(0, dp(2), 0, 0);
        mid.addView(st);
        if (!it.note.isEmpty()) {
            TextView nt = Ui.text(this, it.note, 13, mute, false);
            nt.setPadding(0, dp(2), 0, 0);
            mid.addView(nt);
        }
        // barra de progreso: se llena a medida que se acerca la fecha
        int period = it.repeatMonths > 0 ? Math.round(it.repeatMonths * 30.4f) : 365;
        float frac = Math.max(0.04f, Math.min(1f, 1f - (float) d / period));
        int barColor = d <= 7 ? 0xFFF0897A : d <= SOON_DAYS ? 0xFFF2A672 : 0xFF7FC79A;
        FrameLayout bar = new FrameLayout(this);
        bar.setBackground(Ui.round(this, c(getColor(R.color.line), 0xFF36343B), 4));
        View fill = new View(this);
        fill.setBackground(Ui.round(this, barColor, 4));
        bar.addView(fill, new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));
        bar.post(() -> {
            ViewGroup.LayoutParams p = fill.getLayoutParams();
            p.width = Math.round(bar.getWidth() * frac);
            fill.setLayoutParams(p);
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(4));
        blp.topMargin = dp(8);
        mid.addView(bar, blp);
        row.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        String chip = d < 0 ? "Vencido" : d == 0 ? "Hoy" : d == 1 ? "Mañana" : d < 60 ? d + " días"
                : d < 730 ? Math.round(d / 30.4) + " meses" : Math.round(d / 365.0) + " años";
        int bg = d <= 7 ? c(getColor(R.color.coral), 0xFF6B2420) : d <= SOON_DAYS ? PEACH : MINT;
        int fg = d <= 7 ? getColor(R.color.coralInk) : d <= SOON_DAYS ? PEACH_INK : MINT_INK;
        TextView ch = Ui.text(this, chip, 13, fg, true);
        ch.setBackground(Ui.round(this, bg, 10));
        ch.setGravity(Gravity.CENTER);
        ch.setPadding(dp(10), 0, dp(10), 0);
        row.addView(ch, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(30)));
        c.addView(row);

        if (d <= 30) {
            Button renew = Ui.button(this, it.repeatMonths > 0 ? "Ya está renovado" : "Ya está renovado: poner nueva fecha",
                    getColor(R.color.bg), ink, 14, 14, line);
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
        lp.bottomMargin = dp(10);
        col.addView(c, lp);
    }

    private void empty() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setBackground(Ui.round(this, getColor(R.color.card), 28));
        c.setPadding(dp(22), dp(28), dp(22), dp(26));
        ImageView bell = icon("bell", PEACH_INK, 32);
        bell.setBackground(Ui.round(this, PEACH, 999));
        bell.setPadding(dp(16), dp(16), dp(16), dp(16));
        c.addView(bell, new LinearLayout.LayoutParams(dp(64), dp(64)));
        TextView t = Ui.text(this, "Aún no tienes vencimientos", 18, ink, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(14), 0, dp(4));
        c.addView(t);
        TextView s = Ui.text(this, "Pulsa «Añadir» y elige una categoría: ITV, DNI, seguro, medicación…", 14, mute, false);
        s.setGravity(Gravity.CENTER);
        c.addView(s);
        LinearLayout.LayoutParams lp = match();
        lp.topMargin = dp(24);
        col.addView(c, lp);
    }

    // ===================== Añadir / editar vencimiento =====================

    private void editItem(Item existing) {
        final boolean isNew = existing == null;
        final Item it = isNew ? new Item() : existing;
        if (isNew) {
            it.id = System.currentTimeMillis();
            it.cat = "";
            it.due = 0;
        }
        final String[] cat = {it.cat};
        final long[] due = {it.due};
        final int[] rep = {it.repeatMonths};
        final boolean[] repTouched = {!isNew};

        Dialog dlg = sheet();
        LinearLayout box = sheetBox(dlg, isNew ? "Nuevo vencimiento" : "Editar");

        // Campos (se crean antes para poder actualizarlos al elegir categoría)
        EditText name = field("Nombre");
        name.setText(it.name);
        LinearLayout dateField = new LinearLayout(this);
        TextView dateText = Ui.text(this, due[0] == 0 ? "Elige la fecha" : Reminders.date(due[0]), 16, ink, false);
        TextView repText = Ui.text(this, repeatName(rep[0]), 16, ink, false);
        TextView info = Ui.text(this, "", 13.5f, PEACH_INK, false);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(3);
        Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            grid.removeAllViews();
            for (Cat c : store.cats()) grid.addView(catTile(c, c.id.equals(cat[0]), v -> {
                String prevName = store.cat(cat[0]) == null ? "" : store.cat(cat[0]).name;
                cat[0] = c.id;
                String cur = name.getText().toString().trim();
                if (cur.isEmpty() || cur.equals(prevName)) name.setText(c.id.equals("otro") ? "" : c.name);
                if (!repTouched[0]) { rep[0] = c.repeat; repText.setText(repeatName(rep[0])); }
                info.setText(infoText(c, rep[0]));
                refresh[0].run();
            }, c.builtin ? null : v -> {
                editCat(c, () -> { refresh[0].run(); render(); });
                return true;
            }));
            grid.addView(newCatTile(v -> editCat(null, () -> refresh[0].run())));
        };
        refresh[0].run();
        LinearLayout.LayoutParams gl = match();
        gl.topMargin = dp(14);
        box.addView(grid, gl);

        LinearLayout.LayoutParams fl = match(dp(56));
        fl.topMargin = dp(14);
        box.addView(name, fl);

        // Fecha
        dateField.setGravity(Gravity.CENTER_VERTICAL);
        dateField.setBackground(Ui.ripple(this, FIELD, 16, OUTLINE));
        dateField.setPadding(dp(16), 0, dp(16), 0);
        dateField.addView(icon("cal", mute, 22), new LinearLayout.LayoutParams(dp(22), dp(22)));
        LinearLayout dcol = new LinearLayout(this);
        dcol.setOrientation(LinearLayout.VERTICAL);
        dcol.setPadding(dp(12), 0, 0, 0);
        dcol.addView(Ui.text(this, "Vence el", 12, mute, false));
        dcol.addView(dateText);
        dateField.addView(dcol);
        dateField.setOnClickListener(v -> pickDate(due[0] == 0 ? defaultDate() : due[0], t -> {
            due[0] = t;
            dateText.setText(Reminders.date(t));
        }));
        LinearLayout.LayoutParams dl = match(dp(60));
        dl.topMargin = dp(10);
        box.addView(dateField, dl);

        // Repetición
        LinearLayout repField = new LinearLayout(this);
        repField.setGravity(Gravity.CENTER_VERTICAL);
        repField.setBackground(Ui.ripple(this, FIELD, 16, OUTLINE));
        repField.setPadding(dp(16), 0, dp(16), 0);
        LinearLayout rcol = new LinearLayout(this);
        rcol.setOrientation(LinearLayout.VERTICAL);
        rcol.addView(Ui.text(this, "Se renueva", 12, mute, false));
        rcol.addView(repText);
        repField.addView(rcol);
        repField.setOnClickListener(v -> {
            String[] names = new String[REPEATS.length];
            for (int k = 0; k < REPEATS.length; k++) names[k] = repeatName(REPEATS[k]);
            new AlertDialog.Builder(this).setTitle("¿Cada cuánto se renueva?").setItems(names, (d, w) -> {
                rep[0] = REPEATS[w];
                repTouched[0] = true;
                repText.setText(names[w]);
                Cat c = store.cat(cat[0]);
                if (c != null) info.setText(infoText(c, rep[0]));
            }).show();
        });
        LinearLayout.LayoutParams rl = match(dp(60));
        rl.topMargin = dp(10);
        box.addView(repField, rl);

        EditText note = field("Nota: matrícula, nº de póliza…");
        note.setText(it.note);
        LinearLayout.LayoutParams nl = match(dp(56));
        nl.topMargin = dp(10);
        box.addView(note, nl);

        // Aviso
        LinearLayout ib = new LinearLayout(this);
        ib.setBackground(Ui.round(this, PEACH, 16));
        ib.setPadding(dp(14), dp(12), dp(14), dp(12));
        ib.addView(icon("bell", PEACH_INK, 20), new LinearLayout.LayoutParams(dp(20), dp(20)));
        info.setPadding(dp(10), 0, 0, 0);
        ib.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Cat cur = store.cat(cat[0]);
        info.setText(cur == null ? "Elige una categoría para ver cuándo te avisaré." : infoText(cur, rep[0]));
        LinearLayout.LayoutParams il = match();
        il.topMargin = dp(12);
        box.addView(ib, il);

        Button save = Ui.button(this, "Guardar", PRIMARY, ON_PRIMARY, 18, 16, 0);
        save.setOnClickListener(v -> {
            if (cat[0] == null || cat[0].isEmpty()) { toast("Elige una categoría"); return; }
            String n = name.getText().toString().trim();
            if (n.isEmpty()) { name.setError("Escribe un nombre"); return; }
            if (due[0] == 0) { toast("Elige la fecha de vencimiento"); return; }
            boolean dateChanged = due[0] != it.due;
            it.name = n;
            it.cat = cat[0];
            it.repeatMonths = rep[0];
            it.note = note.getText().toString().trim();
            it.due = due[0];
            if (isNew || dateChanged) it.resetNotified();
            store.put(it);
            Reminders.run(this);
            render();
            dlg.dismiss();
        });
        LinearLayout.LayoutParams sl = match(dp(56));
        sl.topMargin = dp(16);
        box.addView(save, sl);

        if (!isNew) {
            Button del = Ui.button(this, "Borrar este vencimiento", Color.TRANSPARENT, getColor(R.color.red), 18, 14, 0);
            del.setOnClickListener(v -> confirm("¿Borrar «" + it.name + "»?", "Borrar", () -> {
                store.remove(it.id);
                Reminders.run(this);
                render();
                dlg.dismiss();
            }));
            LinearLayout.LayoutParams dlp = match(dp(48));
            dlp.topMargin = dp(4);
            box.addView(del, dlp);
        }
        dlg.show();
    }

    private String infoText(Cat c, int rep) {
        String s = "Te avisaré " + c.offsetsText() + ".";
        if (rep > 0) s += " Se renueva " + repeatName(rep).toLowerCase() + ".";
        if ("certificado".equals(c.id)) s += " El certificado se puede renovar desde 60 días antes de que caduque; si caduca, hay que pedir uno nuevo.";
        return s;
    }

    private long defaultDate() {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.MONTH, 1);
        return Item.midnight(c.getTimeInMillis());
    }

    // ===================== Crear / editar categoría =====================

    private void editCat(Cat existing, Runnable done) {
        final boolean isNew = existing == null;
        final String[] icon = {isNew ? "paw" : existing.icon};
        final int[] color = {isNew ? 5 : existing.color};
        final Set<Integer> offs = new LinkedHashSet<>();
        if (isNew) { offs.add(30); offs.add(7); offs.add(1); }
        else for (int o : existing.offsets) offs.add(o);

        Dialog dlg = sheet();
        LinearLayout box = sheetBox(dlg, isNew ? "Nueva categoría" : "Editar categoría");

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout preview = new FrameLayout(this);
        ImageView pv = new ImageView(this);
        preview.addView(pv, new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
        top.addView(preview, new LinearLayout.LayoutParams(dp(64), dp(64)));
        EditText name = field("Nombre de la categoría");
        if (!isNew) name.setText(existing.name);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(0, dp(56), 1f);
        nl.leftMargin = dp(14);
        top.addView(name, nl);
        LinearLayout.LayoutParams tl = match();
        tl.topMargin = dp(16);
        box.addView(top, tl);

        GridLayout icons = new GridLayout(this);
        icons.setColumnCount(6);
        LinearLayout colors = new LinearLayout(this);
        Runnable[] paint = new Runnable[1];
        paint[0] = () -> {
            preview.setBackground(Ui.round(this, Cat.BG[color[0]], 20));
            pv.setImageResource(Cat.iconRes(icon[0]));
            pv.setImageTintList(ColorStateList.valueOf(Cat.INK[color[0]]));
            icons.removeAllViews();
            int cell = (getResources().getDisplayMetrics().widthPixels - dp(40) - dp(8) * 5) / 6;
            for (String k : Cat.ICONS) {
                boolean on = k.equals(icon[0]);
                ImageView iv = new ImageView(this);
                iv.setImageResource(Cat.iconRes(k));
                iv.setImageTintList(ColorStateList.valueOf(on ? Cat.INK[color[0]] : c(0xFF49454F, 0xFFCAC4D0)));
                GradientDrawable bg = Ui.round(this, on ? Cat.BG[color[0]] : TILE, 14);
                if (on) bg.setStroke(dp(1.5f), Cat.INK[color[0]]);
                iv.setBackground(bg);
                int pad = (cell - dp(24)) / 2;
                iv.setPadding(pad, dp(12), pad, dp(12));
                iv.setOnClickListener(v -> { icon[0] = k; paint[0].run(); });
                GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
                gp.width = cell;
                gp.height = dp(48);
                gp.setMargins(0, 0, dp(8), dp(8));
                icons.addView(iv, gp);
            }
            colors.removeAllViews();
            for (int k = 0; k < Cat.BG.length; k++) {
                final int kk = k;
                View dot = new View(this);
                GradientDrawable dd = new GradientDrawable();
                dd.setShape(GradientDrawable.OVAL);
                dd.setColor(Cat.BG[k]);
                if (k == color[0]) dd.setStroke(dp(3), Cat.INK[k]);
                dot.setBackground(dd);
                dot.setOnClickListener(v -> { color[0] = kk; paint[0].run(); });
                LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(0, dp(36), 1f);
                dotLp.rightMargin = k < Cat.BG.length - 1 ? dp(8) : 0;
                colors.addView(dot, dotLp);
            }
        };

        box.addView(label("ICONO"));
        box.addView(icons, match());
        box.addView(label("COLOR"));
        box.addView(colors, match());

        box.addView(label("AVISOS"));
        LinearLayout chips1 = new LinearLayout(this), chips2 = new LinearLayout(this);
        int[] chipOffs = {60, 45, 30, 14, 7, 1, 0};
        for (int k = 0; k < chipOffs.length; k++) {
            final int o = chipOffs[k];
            TextView ch = Ui.text(this, o == 0 ? "El mismo día" : o == 1 ? "1 día" : o + " días", 13, ink, true);
            ch.setGravity(Gravity.CENTER);
            ch.setPadding(dp(12), 0, dp(12), 0);
            Runnable style = () -> {
                boolean on = offs.contains(o);
                GradientDrawable d = Ui.round(this, on ? SEL : Color.TRANSPARENT, 10);
                if (!on) d.setStroke(dp(1), OUTLINE);
                ch.setBackground(d);
                ch.setTextColor(on ? SEL_INK : OFF_INK);
            };
            style.run();
            ch.setOnClickListener(v -> {
                if (offs.contains(o)) offs.remove(o); else offs.add(o);
                style.run();
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(36));
            cp.rightMargin = dp(8);
            (k < 4 ? chips1 : chips2).addView(ch, cp);
        }
        box.addView(chips1, match());
        LinearLayout.LayoutParams c2 = match();
        c2.topMargin = dp(8);
        box.addView(chips2, c2);

        paint[0].run();

        Button save = Ui.button(this, isNew ? "Crear categoría" : "Guardar", PRIMARY, ON_PRIMARY, 18, 16, 0);
        save.setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) { name.setError("Escribe un nombre"); return; }
            List<Integer> sorted = new ArrayList<>(offs);
            sorted.sort((a, b2) -> b2 - a);
            int[] arr = new int[sorted.size()];
            for (int k = 0; k < arr.length; k++) arr[k] = sorted.get(k);
            Cat c = new Cat(isNew ? "c" + System.currentTimeMillis() : existing.id, n, icon[0], color[0], arr,
                    isNew ? 12 : existing.repeat, false);
            store.putCat(c);
            Reminders.run(this);
            dlg.dismiss();
            done.run();
        });
        LinearLayout.LayoutParams sl = match(dp(56));
        sl.topMargin = dp(20);
        box.addView(save, sl);

        if (!isNew) {
            Button del = Ui.button(this, "Borrar categoría", Color.TRANSPARENT, getColor(R.color.red), 18, 14, 0);
            del.setOnClickListener(v -> confirm("¿Borrar la categoría «" + existing.name + "»? Sus vencimientos pasarán a «Otro».", "Borrar", () -> {
                store.removeCat(existing.id);
                Reminders.run(this);
                dlg.dismiss();
                done.run();
            }));
            LinearLayout.LayoutParams dl = match(dp(48));
            dl.topMargin = dp(4);
            box.addView(del, dl);
        }
        dlg.show();
    }

    // ===================== Piezas de la interfaz =====================

    private View catTile(Cat c, boolean selected, View.OnClickListener onTap, View.OnLongClickListener onLong) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER);
        GradientDrawable bg = Ui.round(this, selected ? c.bg() : TILE, 20);
        if (selected) bg.setStroke(dp(1.5f), c.ink());
        t.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x22000000), bg, null));
        t.setPadding(dp(6), dp(14), dp(6), dp(12));
        t.addView(icon(c.icon, c.ink(), 28), new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView n = Ui.text(this, c.name, 12.5f, selected ? c.ink() : ink, true);
        n.setGravity(Gravity.CENTER);
        n.setMaxLines(2);
        n.setPadding(0, dp(8), 0, 0);
        t.addView(n);
        t.setOnClickListener(onTap);
        if (onLong != null) t.setOnLongClickListener(onLong);
        t.setLayoutParams(gridCell());
        return t;
    }

    private View newCatTile(View.OnClickListener onTap) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER);
        GradientDrawable bg = Ui.round(this, Color.TRANSPARENT, 20);
        bg.setStroke(dp(1.5f), c(0xFF9A8FB0, 0xFF938F99), dp(5), dp(4));
        t.setBackground(bg);
        t.setPadding(dp(6), dp(14), dp(6), dp(12));
        t.addView(icon("plus", c(0xFF21005D, 0xFFD0BCFF), 28), new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView n = Ui.text(this, "Nueva categoría", 12.5f, c(0xFF21005D, 0xFFD0BCFF), true);
        n.setGravity(Gravity.CENTER);
        n.setPadding(0, dp(8), 0, 0);
        t.addView(n);
        t.setOnClickListener(onTap);
        t.setLayoutParams(gridCell());
        return t;
    }

    private GridLayout.LayoutParams gridCell() {
        int w = (getResources().getDisplayMetrics().widthPixels - dp(40) - dp(16)) / 3;
        GridLayout.LayoutParams p = new GridLayout.LayoutParams();
        p.width = w;
        p.height = dp(96);
        p.setMargins(0, 0, dp(8), dp(8));
        return p;
    }

    private View iconBox(Cat c, int sizeDp, int iconDp) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(Ui.round(this, c.bg(), 16));
        f.addView(icon(c.icon, c.ink(), iconDp), new FrameLayout.LayoutParams(dp(iconDp), dp(iconDp), Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return f;
    }

    private ImageView icon(String key, int color, int sizeDp) {
        ImageView iv = new ImageView(this);
        int res;
        switch (key) {
            case "plus": res = R.drawable.li_plus; break;
            case "bell": res = R.drawable.li_bell; break;
            case "cal": res = R.drawable.li_cal; break;
            default: res = Cat.iconRes(key);
        }
        iv.setImageResource(res);
        iv.setImageTintList(ColorStateList.valueOf(color));
        return iv;
    }

    /** Hoja que sale desde abajo, con esquinas redondeadas. */
    private Dialog sheet() {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.32f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        return d;
    }

    private LinearLayout sheetBox(Dialog d, String title) {
        ScrollView sv = new ScrollView(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(c(getColor(R.color.bg), getColor(R.color.card)));
        float r = dp(28);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sv.setBackground(bg);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(24));
        View handle = new View(this);
        handle.setBackground(Ui.round(this, OUTLINE, 4));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(dp(32), dp(4));
        hl.gravity = Gravity.CENTER_HORIZONTAL;
        hl.bottomMargin = dp(14);
        box.addView(handle, hl);
        box.addView(Ui.text(this, title, 24, ink, false));
        sv.addView(box);
        d.setContentView(sv);
        Window w = d.getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            w.setAttributes(lp);
        }
        int max = Math.round(getResources().getDisplayMetrics().heightPixels * 0.9f);
        sv.addOnLayoutChangeListener((v, l, t, rr, bb, ol, ot, orr, ob) -> {
            if (v.getHeight() > max) {
                ViewGroup.LayoutParams p = v.getLayoutParams();
                p.height = max;
                v.setLayoutParams(p);
            }
        });
        return box;
    }

    private TextView label(String t) {
        TextView v = Ui.text(this, t, 13, mute, true);
        v.setLetterSpacing(0.03f);
        v.setPadding(dp(2), dp(18), 0, dp(8));
        return v;
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextColor(ink);
        e.setHintTextColor(mute);
        e.setTextSize(16);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        GradientDrawable d = Ui.round(this, FIELD, 16);
        d.setStroke(dp(1), OUTLINE);
        e.setBackground(d);
        e.setPadding(dp(16), 0, dp(16), 0);
        return e;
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

    private static String repeatName(int months) {
        switch (months) {
            case 0: return "No se repite";
            case 6: return "Cada 6 meses";
            case 12: return "Cada año";
            default: return months % 12 == 0 ? "Cada " + (months / 12) + " años" : "Cada " + months + " meses";
        }
    }

    private void toast(String s) { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show(); }

    private void confirm(String q, String yes, Runnable r) {
        new AlertDialog.Builder(this).setMessage(q).setPositiveButton(yes, (d, w) -> r.run())
                .setNegativeButton("Cancelar", null).show();
    }

    private LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams match(int h) {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h);
    }

    private int dp(float v) { return Ui.dp(this, v); }
}
