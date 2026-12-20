package com.amingueza.mamaestabien;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;

/** Pantalla principal: elegir el tipo de móvil, vincular, horarios y permisos. */
public class MainActivity extends Activity {
    private static final int RQ_NOTIF = 1;
    private static final int RQ_CALL_NOW = 2;
    private static final int RQ_CALL_SETUP = 3;

    private Cfg f;
    private LinearLayout col;
    private int ink, mute, card, line;
    /** En el móvil de mamá ya configurado, los ajustes están escondidos tras el engranaje. */
    private boolean settingsOpen = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        f = new Cfg(this);
        Notif.channels(this);
        ink = getColor(R.color.ink);
        mute = getColor(R.color.mute);
        card = getColor(R.color.card);
        line = getColor(R.color.line);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(getColor(R.color.bg));
        sv.setFillViewport(true);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        col.setPadding(p, p, p, dp(32));
        sv.addView(col);
        setContentView(sv);
    }

    private final android.os.Handler ackPoll = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable ackTick = new Runnable() {
        @Override public void run() {
            if (Cfg.MAMA.equals(f.mode())) {
                new Thread(() -> { if (Sync.pullAck(MainActivity.this)) runOnUiThread(MainActivity.this::render); }).start();
            }
            ackPoll.postDelayed(this, 20_000L);
        }
    };

    @Override
    protected void onPause() {
        super.onPause();
        ackPoll.removeCallbacks(ackTick);
        if (Cfg.YO.equals(f.mode())) new Thread(() -> Sync.publishIfNeeded(this, false)).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ackPoll.removeCallbacks(ackTick);
        ackPoll.post(ackTick);
        Sched.plan(this);
        render();
        // Al abrir la app: el móvil de mamá mira si hay horas nuevas; el mío las vuelve a publicar si hace falta
        new Thread(() -> {
            Sync.housekeeping(this);
            runOnUiThread(this::render);
        }).start();
    }

    // ================= Pantalla =================

    private void render() {
        col.removeAllViews();
        String mode = f.mode();
        if (Cfg.MAMA.equals(mode) && f.code() != null && !settingsOpen) {
            simpleMom();
            return;
        }
        if (Cfg.YO.equals(mode) && !settingsOpen) {
            simpleMe();
            return;
        }
        header();
        if (mode == null) chooser();
        else if (Cfg.YO.equals(mode)) myPhone();
        else momPhone();
        if (mode != null) {
            timesCard();
            permsCard();
            if ((Cfg.MAMA.equals(mode) && f.code() != null) || Cfg.YO.equals(mode)) {
                Button back = Ui.button(this, Cfg.YO.equals(mode) ? "Listo" : "Volver a la pantalla de mamá", getColor(R.color.sky1), getColor(R.color.skyInk), 18, 15, 0);
                back.setOnClickListener(v -> { settingsOpen = false; render(); });
                LinearLayout.LayoutParams bl = match(dp(52));
                bl.topMargin = dp(16);
                col.addView(back, bl);
            }
            Button change = Ui.button(this, "Cambiar el tipo de móvil", Color.TRANSPARENT, mute, 18, 14, 0);
            change.setOnClickListener(v -> confirm("¿Cambiar el tipo de móvil? Tendrás que volver a configurarlo.", "Cambiar", () -> {
                f.setMode(null);
                Sched.plan(this);
                render();
            }));
            LinearLayout.LayoutParams lp = wrap(dp(48));
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            lp.topMargin = dp(10);
            col.addView(change, lp);
        }
    }

    private void header() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = Ui.text(this, "Mamá está bien", 30, ink, false);
        row.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        ImageView heart = new ImageView(this);
        heart.setImageResource(R.drawable.ic_heart);
        heart.setBackground(Ui.round(this, getColor(R.color.lav), 999));
        heart.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.addView(heart, new LinearLayout.LayoutParams(dp(48), dp(48)));
        col.addView(row);
    }

    // ---------- Primera vez ----------

    private void chooser() {
        TextView q = Ui.text(this, "¿En qué móvil estás instalando la app?", 18, ink, true);
        q.setPadding(0, dp(28), 0, dp(4));
        col.addView(q);
        bigChoice("Este es el móvil de mamá",
                "Le saldrá un aviso a las " + Cfg.hhmm(f.t1()) + " y a las " + Cfg.hhmm(f.t2()) + " para que pulse «Estoy bien».",
                R.color.lav, R.color.lavInk, () -> {
                    f.setMode(Cfg.MAMA);
                    render();
                });
        bigChoice("Este es mi móvil",
                "Te avisa con una alarma si mamá no responde a tiempo.",
                R.color.sky1, R.color.skyInk, () -> {
                    f.setMode(Cfg.YO);
                    f.ensureCode();
                    settingsOpen = true;    // la primera vez, a configurar
                    Sched.plan(this);
                    render();
                    askPermissions();
                });
    }

    private void bigChoice(String title, String sub, int bg, int fg, Runnable onTap) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.ripple(this, getColor(bg), 28, 0));
        c.setPadding(dp(22), dp(22), dp(22), dp(22));
        c.setClickable(true);
        c.setOnClickListener(v -> onTap.run());
        c.addView(Ui.text(this, title, 21, getColor(fg), true));
        TextView s = Ui.text(this, sub, 15, getColor(fg), false);
        s.setAlpha(0.85f);
        s.setPadding(0, dp(6), 0, 0);
        c.addView(s);
        LinearLayout.LayoutParams lp = match();
        lp.topMargin = dp(14);
        col.addView(c, lp);
    }

    // ---------- Mi móvil ----------

    private void myPhone() {
        // Estado
        long ok = f.lastOk();
        long now = System.currentTimeMillis();
        long prev = f.prevSlot(now);
        String title, sub;
        int bg, fg;
        if (f.alerted() != 0 && f.alerted() == prev && ok < prev - Cfg.EARLY) {
            title = "Mamá no respondió";
            sub = "No contestó al aviso de las " + Notif.hora(prev) + ".";
            bg = R.color.peach; fg = R.color.peachInk;
        } else if (ok > 0 && DateUtils.isToday(ok)) {
            title = "Mamá está bien";
            sub = "Respondió hoy a las " + Notif.hora(ok) + ".";
            bg = R.color.mint; fg = R.color.mintInk;
        } else {
            title = "Esperando el aviso";
            sub = "Próximo aviso: " + when(f.nextSlot(now + 1000)) + ".";
            bg = R.color.lav; fg = R.color.lavInk;
        }
        LinearLayout st = statusCard(title, sub, bg, fg);
        if (ok > 0 && DateUtils.isToday(ok) && f.ackedOk() < ok) {
            Button ackB = Ui.button(this, "Me alegro 😊👍", getColor(R.color.green), 0xFFFFFFFF, 18, 16, 0);
            ackB.setOnClickListener(v -> {
                ackB.setEnabled(false);
                new Thread(() -> {
                    Push.send(f.peerEndpoint(), "ack:" + f.myName());
                    boolean sent = Ntfy.sendAck(f.ackTopic(), f.myName());
                    if (sent) f.setAckedOk(ok);
                    runOnUiThread(() -> {
                        Toast.makeText(this, sent ? "Enviado: «" + f.myName() + " se alegra de que estés bien 😊👍»"
                                : "No se pudo enviar. ¿Tienes internet?", Toast.LENGTH_LONG).show();
                        render();
                    });
                }).start();
            });
            LinearLayout.LayoutParams al = match(dp(52));
            al.topMargin = dp(14);
            st.addView(ackB, al);
        } else if (ok > 0 && DateUtils.isToday(ok) && f.ackedOk() >= ok) {
            TextView done = Ui.text(this, "✓ Le has dicho que te alegras", 14, getColor(fg), true);
            done.setPadding(0, dp(10), 0, 0);
            st.addView(done);
        }
        if (f.code() != null) {
            Button check = Ui.button(this, "Comprobar ahora", getColor(R.color.btn), ink, 18, 15, line);
            check.setOnClickListener(v -> checkNow());
            LinearLayout.LayoutParams lp = match(dp(48));
            lp.topMargin = dp(14);
            st.addView(check, lp);
        }

        // Código
        LinearLayout c = card("Código de vinculación");
        TextView code = Ui.text(this, Cfg.pretty(f.ensureCode()), 26, ink, true);
        code.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        code.setPadding(0, dp(6), 0, dp(6));
        c.addView(code);
        c.addView(label("Instala la app en el móvil de mamá, elige «Este es el móvil de mamá» y pega allí este código."));
        Button share = Ui.button(this, "Enviar el código", getColor(R.color.sky1), getColor(R.color.skyInk), 18, 15, 0);
        share.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "Código para la app «Mamá está bien»: " + Cfg.pretty(f.code()));
            startActivity(Intent.createChooser(i, "Enviar el código"));
        });
        LinearLayout.LayoutParams lp = match(dp(52));
        lp.topMargin = dp(12);
        c.addView(share, lp);

        // Margen y teléfono
        LinearLayout nm = card("Tu nombre");
        nm.addView(label("Sale en el mensaje que recibe mamá: «… se alegra de que estés bien 😊👍»."));
        EditText name = new EditText(this);
        name.setText(f.myName());
        name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        name.setTextColor(ink);
        name.setBackground(Ui.round(this, getColor(R.color.btn), 16));
        name.setPadding(dp(16), 0, dp(16), 0);
        name.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable s) {
                f.setMyName(s.toString().trim());
                f.setCfgSent(0);   // se volverá a enviar al móvil de mamá
            }
        });
        LinearLayout.LayoutParams nml = match(dp(52));
        nml.topMargin = dp(10);
        nm.addView(name, nml);
        android.widget.Switch auto = new android.widget.Switch(this);
        auto.setText("Responder automáticamente «se alegra de que estés bien»");
        auto.setTextColor(ink);
        auto.setTextSize(15);
        auto.setChecked(f.autoAck());
        auto.setOnCheckedChangeListener((b, on) -> f.setAutoAck(on));
        LinearLayout.LayoutParams swl = match();
        swl.topMargin = dp(12);
        nm.addView(auto, swl);

        LinearLayout m = card("Si no responde");
        Button margin = Ui.button(this, "Avisarme a los " + marginText(f.margin()), getColor(R.color.btn), ink, 18, 15, line);
        margin.setOnClickListener(v -> {
            int[] opts = {30, 60, 90, 120};
            String[] labels = new String[opts.length];
            for (int i = 0; i < opts.length; i++) labels[i] = "A los " + marginText(opts[i]);
            new AlertDialog.Builder(this).setTitle("¿Cuánto esperar antes de avisarte?")
                    .setItems(labels, (d, w) -> {
                        f.setMargin(opts[w]);
                        Sched.plan(this);
                        render();
                    }).show();
        });
        LinearLayout.LayoutParams mlp = match(dp(52));
        mlp.topMargin = dp(8);
        m.addView(margin, mlp);
        m.addView(label("Te sonará una alarma «Mamá no ha respondido» con un botón para llamarla."));
        EditText phone = new EditText(this);
        phone.setHint("Teléfono de mamá");
        phone.setText(f.phone());
        phone.setInputType(InputType.TYPE_CLASS_PHONE);
        phone.setTextColor(ink);
        phone.setHintTextColor(mute);
        phone.setBackground(Ui.round(this, getColor(R.color.btn), 16));
        phone.setPadding(dp(16), 0, dp(16), 0);
        phone.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable s) { f.setPhone(s.toString()); }
        });
        LinearLayout.LayoutParams plp = match(dp(52));
        plp.topMargin = dp(12);
        m.addView(phone, plp);

        Button test = Ui.button(this, "Probar la alarma", getColor(R.color.btn), ink, 18, 15, line);
        test.setOnClickListener(v -> AlertService.start(this, 0));

        instantCard();
        LinearLayout.LayoutParams tlp = match(dp(52));
        tlp.topMargin = dp(10);
        m.addView(test, tlp);
    }

    private void checkNow() {
        Toast.makeText(this, "Comprobando…", Toast.LENGTH_SHORT).show();
        long since = f.prevSlot(System.currentTimeMillis()) - Cfg.EARLY;
        new Thread(() -> {
            String msg;
            try {
                long ok = Ntfy.lastOkSince(f.topic(), Math.max(since, System.currentTimeMillis() - 24 * 3600_000L));
                if (ok > 0) {
                    f.setLastOk(ok);
                    msg = "Mamá respondió a las " + Notif.hora(ok) + ".";
                } else {
                    msg = "Todavía no ha respondido al último aviso.";
                }
            } catch (IOException e) {
                msg = "No he podido comprobarlo. ¿Tienes internet?";
            }
            final String m = msg;
            runOnUiThread(() -> {
                Toast.makeText(this, m, Toast.LENGTH_LONG).show();
                render();
            });
        }).start();
    }

    // ---------- Avisos al instante (ntfy) ----------

    private void instantCard() {
        boolean mom = Cfg.MAMA.equals(f.mode());
        LinearLayout c = card("Avisos al instante");
        if (!Push.ntfyInstalled(this)) {
            c.addView(label("Instala la app gratuita «ntfy» desde Play Store. No hace falta configurarla: esta app la usa por dentro para que los avisos lleguen en segundos. Hay que instalarla en los dos móviles."));
            Button get = Ui.button(this, "Instalar ntfy", getColor(R.color.sky1), getColor(R.color.skyInk), 18, 15, 0);
            get.setOnClickListener(v -> {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + Push.NTFY))); }
                catch (Exception e) { open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=" + Push.NTFY))); }
            });
            LinearLayout.LayoutParams gl = match(dp(52));
            gl.topMargin = dp(10);
            c.addView(get, gl);
            return;
        }
        if (f.myEndpoint() == null) {
            c.addView(label("ntfy está instalada. Pulsa para activar los avisos al instante en este móvil."));
            Button on = Ui.button(this, "Activar", getColor(R.color.sky1), getColor(R.color.skyInk), 18, 15, 0);
            on.setOnClickListener(v -> {
                Push.register(this);
                Toast.makeText(this, "Activando…", Toast.LENGTH_SHORT).show();
                col.postDelayed(this::render, 3000);
            });
            LinearLayout.LayoutParams ol = match(dp(52));
            ol.topMargin = dp(10);
            c.addView(on, ol);
        } else {
            TextView ok = Ui.text(this, "✓ Este móvil recibe avisos al instante", 15, getColor(R.color.green), true);
            ok.setPadding(0, dp(6), 0, 0);
            c.addView(ok);
        }
        c.addView(label(f.peerEndpoint() != null
                ? "✓ Conectado con " + (mom ? "el móvil de " + f.myName() : "el móvil de mamá")
                : "Esperando al otro móvil: tiene que tener ntfy instalada y abrir esta app una vez."));
    }

    private void askNow() {
        long t = System.currentTimeMillis();
        f.setAdhoc(t);
        Sched.plan(this);
        Toast.makeText(this, "Preguntando a mamá…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            boolean fast = Push.send(f.peerEndpoint(), "ask:" + t);
            boolean slow = Ntfy.publish(f.askTopic(), "ask:" + t);
            runOnUiThread(() -> {
                Toast.makeText(this, fast ? "Aviso enviado: le llegará al momento."
                        : slow ? "Aviso enviado: le llegará en unos minutos (instala ntfy en los dos móviles para que sea al instante)."
                        : "No se pudo enviar. ¿Tienes internet?", Toast.LENGTH_LONG).show();
                render();
            });
        }).start();
    }

    // ---------- Mi móvil: pantalla sencilla ----------

    private void simpleMe() {
        long now = System.currentTimeMillis();
        // Cabecera
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.text(this, "Mamá está bien", 28, ink, false), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_gear);
        gear.setBackground(Ui.ripple(this, getColor(R.color.card), 999, 0));
        gear.setPadding(dp(11), dp(11), dp(11), dp(11));
        gear.setContentDescription("Ajustes");
        gear.setOnClickListener(v -> { settingsOpen = true; render(); });
        row.addView(gear, new LinearLayout.LayoutParams(dp(46), dp(46)));
        col.addView(row);

        // Estado
        long ok = f.lastOk();
        long prev = f.prevSlot(now);
        boolean noAnswer = prev > 0 && f.alerted() == prev && f.okFor(prev) == 0 && DateUtils.isToday(prev);
        int c1, c2, fg;
        String title, sub;
        if (noAnswer) {
            c1 = 0xFFFFE3D3; c2 = 0xFFFFD0BC; fg = getColor(R.color.peachInk);
            title = "No ha respondido";
            sub = "Al aviso de las " + Notif.hora(prev) + ". Llámala para ver si está bien.";
        } else if (ok > 0 && DateUtils.isToday(ok)) {
            c1 = 0xFFDDF3E5; c2 = 0xFFC6EBD3; fg = getColor(R.color.mintInk);
            title = "Mamá está bien";
            sub = "Respondió hoy a las " + Notif.hora(ok);
        } else {
            c1 = 0xFFEFE6FF; c2 = 0xFFE2D5FA; fg = getColor(R.color.lavInk);
            title = "Esperando el aviso";
            sub = "Próximo aviso: " + when(f.nextSlot(now + 1000));
        }
        if (isNight()) { c1 = blend(c1); c2 = blend(c2); }
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        g.setCornerRadius(dp(32));
        hero.setBackground(g);
        hero.setPadding(dp(22), dp(22), dp(22), dp(22));
        LinearLayout hr = new LinearLayout(this);
        hr.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.FrameLayout icb = new android.widget.FrameLayout(this);
        icb.setBackground(Ui.round(this, 0xA6FFFFFF, 999));
        if (noAnswer) {
            TextView ex = Ui.text(this, "!", 28, 0xFFC62828, true);
            ex.setGravity(Gravity.CENTER);
            icb.addView(ex, new android.widget.FrameLayout.LayoutParams(-1, -1));
        } else {
            ImageView h = new ImageView(this);
            h.setImageResource(R.drawable.ic_heart);
            icb.addView(h, new android.widget.FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER));
        }
        hr.addView(icb, new LinearLayout.LayoutParams(dp(56), dp(56)));
        LinearLayout ht = new LinearLayout(this);
        ht.setOrientation(LinearLayout.VERTICAL);
        ht.setPadding(dp(14), 0, 0, 0);
        ht.addView(Ui.text(this, title, 25, fg, true));
        TextView hs = Ui.text(this, sub, 15, fg, false);
        hs.setAlpha(0.85f);
        ht.addView(hs);
        hr.addView(ht, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hero.addView(hr);
        if (!noAnswer && ok > 0 && DateUtils.isToday(ok)) {
            if (f.ackedOk() < ok) {
                Button ackB = Ui.button(this, "Me alegro 😊👍", 0xFF1E7A45, 0xFFFFFFFF, 18, 17, 0);
                ackB.setOnClickListener(v -> {
                    ackB.setEnabled(false);
                    new Thread(() -> {
                        Push.send(f.peerEndpoint(), "ack:" + f.myName());
                        boolean sent = Ntfy.sendAck(f.ackTopic(), f.myName());
                        if (sent) f.setAckedOk(ok);
                        runOnUiThread(() -> {
                            Toast.makeText(this, sent ? "Enviado: «" + f.myName() + " se alegra de que estés bien 😊👍»"
                                    : "No se pudo enviar. ¿Tienes internet?", Toast.LENGTH_LONG).show();
                            render();
                        });
                    }).start();
                });
                LinearLayout.LayoutParams al = match(dp(56));
                al.topMargin = dp(18);
                hero.addView(ackB, al);
            } else {
                TextView done = Ui.text(this, "✓ Le has dicho que te alegras", 15, fg, true);
                done.setPadding(0, dp(14), 0, 0);
                hero.addView(done);
            }
        }
        LinearLayout.LayoutParams hl = match();
        hl.topMargin = dp(20);
        col.addView(hero, hl);

        // Acciones rápidas
        LinearLayout acts = new LinearLayout(this);
        acts.addView(quick("Llamar a mamá", R.drawable.ic_phone, R.color.sky1, R.color.skyInk, () -> {
            String num = f.phone().replaceAll("[^0-9+]", "");
            if (num.isEmpty()) {
                Toast.makeText(this, "Pon el teléfono de mamá en los ajustes.", Toast.LENGTH_LONG).show();
                return;
            }
            try { startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + num))); } catch (Exception ignored) { }
        }), new LinearLayout.LayoutParams(0, dp(92), 1f));
        LinearLayout.LayoutParams ql = new LinearLayout.LayoutParams(0, dp(92), 1f);
        ql.leftMargin = dp(10);
        acts.addView(quick("Preguntar a mamá ahora", R.drawable.ic_bell, R.color.peach, R.color.peachInk,
                () -> confirm("¿Enviar ahora a mamá el aviso «¿Estás bien?»?", "Enviar", this::askNow)), ql);
        LinearLayout.LayoutParams al = match();
        al.topMargin = dp(14);
        col.addView(acts, al);

        // Hoy
        TextView sec = Ui.text(this, "HOY", 13, mute, true);
        sec.setLetterSpacing(0.03f);
        sec.setPadding(dp(4), dp(22), 0, dp(8));
        col.addView(sec);
        LinearLayout tl = new LinearLayout(this);
        tl.setOrientation(LinearLayout.VERTICAL);
        tl.setBackground(Ui.round(this, getColor(R.color.card), 24));
        tl.setPadding(dp(16), dp(4), dp(16), dp(4));
        java.util.List<Long> used = new java.util.ArrayList<>();
        for (int w = 1; w <= 2; w++) {
            long s = f.todaySlot(w);
            long okT = f.okFor(s);
            long end = s + f.margin() * Cfg.MIN;
            String st;
            int kind;   // 0 bien, 1 pendiente, 2 sin respuesta
            if (okT > 0) {
                used.add(okT);
                st = "Respondió a las " + Notif.hora(okT) + (f.ackedOk() >= okT ? " · Le dijiste que te alegras" : "");
                kind = 0;
            } else if (now < s) { st = "Pendiente"; kind = 1; }
            else if (now < end) { st = "Esperando respuesta"; kind = 1; }
            else { st = "Sin respuesta"; kind = 2; }
            timelineRow(tl, "Aviso de las " + Notif.hora(s), st, kind, w == 2);
        }
        long ad = f.adhoc();
        if (ad > 0 && DateUtils.isToday(ad)) {
            long okA = f.okFor(ad);
            String st;
            int kind;
            if (okA > 0) { used.add(okA); st = "Respondió a las " + Notif.hora(okA); kind = 0; }
            else if (now < ad + f.margin() * Cfg.MIN) { st = "Esperando respuesta"; kind = 1; }
            else { st = "Sin respuesta"; kind = 2; }
            timelineRow(tl, "Le preguntaste a las " + Notif.hora(ad), st, kind, true);
        }
        for (long t : f.okLog()) {
            if (DateUtils.isToday(t) && !used.contains(t)) timelineRow(tl, "«Estoy bien» por su cuenta", "A las " + Notif.hora(t), 0, true);
        }
        col.addView(tl, match());

        TextView next = Ui.text(this, "Próximo aviso: " + when(f.nextSlot(now + 1000)), 13, mute, false);
        next.setGravity(Gravity.CENTER);
        next.setPadding(0, dp(24), 0, 0);
        col.addView(next, match());
    }

    private View quick(String label, int icon, int bg, int fg, Runnable r) {
        LinearLayout q = new LinearLayout(this);
        q.setOrientation(LinearLayout.VERTICAL);
        q.setGravity(Gravity.CENTER);
        q.setBackground(Ui.ripple(this, getColor(bg), 24, 0));
        q.setClickable(true);
        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setImageTintList(android.content.res.ColorStateList.valueOf(getColor(fg)));
        q.addView(iv, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView t = Ui.text(this, label, 15, getColor(fg), true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(6), dp(6), dp(6), 0);
        q.addView(t, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        q.setOnClickListener(v -> r.run());
        return q;
    }

    private void timelineRow(LinearLayout parent, String title, String sub, int kind, boolean last) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(12), 0, dp(12));
        int bg = kind == 0 ? R.color.mint : kind == 1 ? R.color.lav : R.color.coral;
        int fg = kind == 0 ? R.color.mintInk : kind == 1 ? R.color.lavInk : R.color.coralInk;
        TextView d = Ui.text(this, kind == 0 ? "✓" : kind == 1 ? "·" : "!", 15, getColor(fg), true);
        d.setGravity(Gravity.CENTER);
        d.setBackground(Ui.round(this, getColor(bg), 999));
        r.addView(d, new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(12), 0, 0, 0);
        t.addView(Ui.text(this, title, 15, ink, true));
        t.addView(Ui.text(this, sub, 13, mute, false));
        r.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(r);
        if (parent.getChildCount() > 1) {
            // separador entre filas
            View sep = new View(this);
            sep.setBackgroundColor(line);
            parent.addView(sep, parent.getChildCount() - 1, new LinearLayout.LayoutParams(-1, 1));
        }
    }

    private boolean isNight() {
        return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    /** En modo oscuro, oscurece el pastel para que no deslumbre. */
    private static int blend(int c) {
        int r = ((c >> 16) & 0xFF) * 35 / 100, gg = ((c >> 8) & 0xFF) * 35 / 100, b = (c & 0xFF) * 35 / 100;
        return 0xFF000000 | (r << 16) | (gg << 8) | b;
    }

    // ---------- Móvil de mamá: pantalla sencilla ----------

    private void simpleMom() {
        LinearLayout root = col;
        // Cabecera: «Hola» y engranaje (mantener pulsado para abrir los ajustes)
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.text(this, "Hola", 32, ink, false), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_gear);
        gear.setPadding(dp(10), dp(10), dp(10), dp(10));
        gear.setOnClickListener(v -> Toast.makeText(this, "Mantén pulsado para abrir los ajustes", Toast.LENGTH_SHORT).show());
        gear.setOnLongClickListener(v -> { settingsOpen = true; render(); return true; });
        row.addView(gear, new LinearLayout.LayoutParams(dp(44), dp(44)));
        root.addView(row);

        ImageView heart = new ImageView(this);
        heart.setImageResource(R.drawable.ic_heart);
        heart.setBackground(Ui.round(this, getColor(R.color.lav), 999));
        heart.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(dp(64), dp(64));
        hl.topMargin = dp(20);
        root.addView(heart, hl);
        TextView q = Ui.text(this, "¿Qué tal estás hoy?", 26, ink, false);
        q.setPadding(0, dp(14), 0, dp(24));
        root.addView(q);

        // Botón verde enorme
        LinearLayout ok = new LinearLayout(this);
        ok.setOrientation(LinearLayout.VERTICAL);
        ok.setGravity(Gravity.CENTER);
        ok.setBackground(Ui.ripple(this, getColor(R.color.mint), 40, 0));
        ok.setClickable(true);
        ImageView chk = new ImageView(this);
        chk.setImageResource(R.drawable.ic_check_big);
        ok.addView(chk, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView okT = Ui.text(this, "Estoy bien", 40, getColor(R.color.mintInk), true);
        okT.setGravity(Gravity.CENTER);
        ok.addView(okT);
        TextView okS = Ui.text(this, "Pulsa para avisar que todo va bien", 16, getColor(R.color.mintInk), false);
        okS.setAlpha(0.85f);
        okS.setGravity(Gravity.CENTER);
        ok.addView(okS);
        ok.setOnClickListener(v -> {
            OkSender.send(this, this::render);
            okT.setText("¡Gracias!");
            okS.setText("Ya está avisado");
        });
        root.addView(ok, match(dp(230)));

        // Botón rojo
        LinearLayout help = new LinearLayout(this);
        help.setGravity(Gravity.CENTER);
        help.setBackground(Ui.ripple(this, getColor(R.color.coral), 32, 0));
        help.setClickable(true);
        ImageView ph = new ImageView(this);
        ph.setImageResource(R.drawable.ic_phone_white);
        ph.setBackground(Ui.round(this, 0xFFC62828, 999));
        ph.setPadding(dp(13), dp(13), dp(13), dp(13));
        help.addView(ph, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView hT = Ui.text(this, "Necesito ayuda", 28, getColor(R.color.coralInk), true);
        hT.setPadding(dp(14), 0, 0, 0);
        help.addView(hT);
        help.setOnClickListener(v -> {
            if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, RQ_CALL_NOW);
            } else {
                Help.call(this);
            }
        });
        LinearLayout.LayoutParams hp = match(dp(120));
        hp.topMargin = dp(16);
        root.addView(help, hp);

        // Estado
        long now = System.currentTimeMillis();
        String st = "Próximo aviso: " + when(f.nextSlot(now + 1000));
        TextView stT = Ui.text(this, st, 15, mute, false);
        stT.setGravity(Gravity.CENTER);
        stT.setPadding(0, dp(18), 0, 0);
        root.addView(stT, match());
        long ackT = f.lastAck();
        if (ackT > 0 && DateUtils.isToday(ackT)) {
            LinearLayout ac = new LinearLayout(this);
            ac.setGravity(Gravity.CENTER);
            ac.setBackground(Ui.round(this, getColor(R.color.lav), 24));
            ac.setPadding(dp(16), dp(16), dp(16), dp(16));
            TextView at = Ui.text(this, f.myName() + " se alegra de que estés bien 😊👍", 19, getColor(R.color.lavInk), true);
            at.setGravity(Gravity.CENTER);
            ac.addView(at);
            LinearLayout.LayoutParams acl = match();
            acl.topMargin = dp(18);
            root.addView(ac, acl);
        }
        long last = f.lastPress();
        if (last > 0 && DateUtils.isToday(last)) {
            TextView l = Ui.text(this, (f.pending() > 0 ? "Avisado hoy a las " + Notif.hora(last) + " (se enviará al tener internet)"
                    : "✓ Avisado hoy a las " + Notif.hora(last)), 15, getColor(R.color.green), true);
            l.setGravity(Gravity.CENTER);
            l.setPadding(0, dp(4), 0, 0);
            root.addView(l, match());
        }
    }

    // ---------- Móvil de mamá: ajustes ----------

    private void momPhone() {
        LinearLayout okCard = new LinearLayout(this);
        okCard.setOrientation(LinearLayout.VERTICAL);
        okCard.setGravity(Gravity.CENTER);
        okCard.setBackground(Ui.ripple(this, getColor(R.color.mint), 32, 0));
        okCard.setPadding(dp(22), dp(30), dp(22), dp(30));
        okCard.setClickable(true);
        TextView big = Ui.text(this, "Estoy bien", 32, getColor(R.color.mintInk), true);
        big.setGravity(Gravity.CENTER);
        okCard.addView(big);
        TextView small = Ui.text(this, "Puedes pulsarlo cuando quieras", 15, getColor(R.color.mintInk), false);
        small.setAlpha(0.85f);
        small.setGravity(Gravity.CENTER);
        okCard.addView(small);
        okCard.setOnClickListener(v -> {
            if (f.code() == null) {
                Toast.makeText(this, "Primero pon el código de vinculación.", Toast.LENGTH_LONG).show();
                return;
            }
            OkSender.send(this, this::render);
            Toast.makeText(this, "¡Gracias! Ya está avisado.", Toast.LENGTH_LONG).show();
        });
        LinearLayout.LayoutParams lp = match();
        lp.topMargin = dp(20);
        col.addView(okCard, lp);

        long now = System.currentTimeMillis();
        String st = "Próximo aviso: " + when(f.nextSlot(now + 1000)) + ".";
        long last = f.lastPress();
        if (last > 0) {
            st += "\nÚltimo «Estoy bien»: " + when(last)
                    + (f.pending() > 0 ? " · pendiente de enviar (sin internet)" : " · enviado ✓");
        }
        TextView s = label(st);
        s.setPadding(dp(4), dp(12), dp(4), 0);
        col.addView(s);

        LinearLayout c = card("Código de vinculación");
        if (f.code() != null) {
            TextView code = Ui.text(this, Cfg.pretty(f.code()), 22, ink, true);
            code.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            c.addView(code);
            c.addView(label("Vinculado. Los «Estoy bien» llegan al otro móvil."));
            Button chg = Ui.button(this, "Cambiar el código", getColor(R.color.btn), ink, 18, 15, line);
            chg.setOnClickListener(v -> {
                f.setCode(null);
                Sched.plan(this);
                render();
            });
            LinearLayout.LayoutParams clp = match(dp(48));
            clp.topMargin = dp(10);
            c.addView(chg, clp);
        } else {
            c.addView(label("Pega el código que aparece en el otro móvil."));
            EditText et = new EditText(this);
            et.setHint("XXXX-XXXX-XXXX-XXXX");
            et.setTextColor(ink);
            et.setHintTextColor(mute);
            et.setTypeface(Typeface.MONOSPACE);
            et.setBackground(Ui.round(this, getColor(R.color.btn), 16));
            et.setPadding(dp(16), 0, dp(16), 0);
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            LinearLayout.LayoutParams elp = match(dp(52));
            elp.topMargin = dp(10);
            c.addView(et, elp);
            LinearLayout row = new LinearLayout(this);
            Button paste = Ui.button(this, "Pegar", getColor(R.color.btn), ink, 18, 15, line);
            paste.setOnClickListener(v -> {
                ClipboardManager cm = getSystemService(ClipboardManager.class);
                ClipData cd = cm == null ? null : cm.getPrimaryClip();
                if (cd != null && cd.getItemCount() > 0 && cd.getItemAt(0).getText() != null) {
                    String t = cd.getItemAt(0).getText().toString();
                    java.util.regex.Matcher mt = java.util.regex.Pattern.compile("[A-Za-z0-9]{4}(-[A-Za-z0-9]{4}){3}").matcher(t);
                    et.setText(mt.find() ? mt.group() : t);
                }
            });
            Button save = Ui.button(this, "Guardar", getColor(R.color.sky1), getColor(R.color.skyInk), 18, 15, 0);
            save.setOnClickListener(v -> {
                String code = Cfg.clean(et.getText().toString());
                if (code.length() != 16) {
                    Toast.makeText(this, "El código tiene 16 letras y números.", Toast.LENGTH_LONG).show();
                    return;
                }
                f.setCode(code);
                Sched.plan(this);
                render();
                askPermissions();
                new Thread(() -> { if (Sync.pull(this)) runOnUiThread(this::render); }).start();
            });
            row.addView(paste, new LinearLayout.LayoutParams(0, dp(52), 1f));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(52), 1f);
            slp.leftMargin = dp(10);
            row.addView(save, slp);
            LinearLayout.LayoutParams rlp = match();
            rlp.topMargin = dp(10);
            c.addView(row, rlp);
        }

        instantCard();

        LinearLayout hc = card("Botón rojo «Necesito ayuda»");
        hc.addView(label("Teléfono al que llamará el botón rojo:"));
        EditText hp = new EditText(this);
        hp.setHint("Tu número de teléfono");
        hp.setText(f.helpPhone());
        hp.setInputType(InputType.TYPE_CLASS_PHONE);
        hp.setTextColor(ink);
        hp.setHintTextColor(mute);
        hp.setBackground(Ui.round(this, getColor(R.color.btn), 16));
        hp.setPadding(dp(16), 0, dp(16), 0);
        hp.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable s) { f.setHelpPhone(s.toString()); }
        });
        LinearLayout.LayoutParams hpl = match(dp(52));
        hpl.topMargin = dp(10);
        hc.addView(hp, hpl);

        Button test = Ui.button(this, "Probar el aviso", getColor(R.color.btn), ink, 18, 15, line);
        test.setOnClickListener(v -> {
            Toast.makeText(this, "Bloquea el móvil: en unos segundos vibrará el reloj y luego saldrá el aviso en la pantalla.", Toast.LENGTH_LONG).show();
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                Notif.ask(this, System.currentTimeMillis());
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                    try { startActivity(new Intent(this, AskActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception ignored) { }
                }, 6_000L);
            }, 8_000L);
        });
        LinearLayout.LayoutParams tlp = match(dp(52));
        tlp.topMargin = dp(12);
        col.addView(test, tlp);
    }

    // ---------- Comunes ----------

    private void timesCard() {
        LinearLayout c = card("Horas de los avisos");
        if (Cfg.MAMA.equals(f.mode())) {
            c.addView(Ui.text(this, Cfg.hhmm(f.t1()) + "  y  " + Cfg.hhmm(f.t2()), 22, ink, true));
            c.addView(label("Se cambian desde tu móvil y aquí se actualizan solas."));
            return;
        }
        c.addView(label("El móvil de mamá se actualiza solo con estas horas (puede tardar hasta 15 minutos)."));
        LinearLayout row = new LinearLayout(this);
        Button a = Ui.button(this, Cfg.hhmm(f.t1()), getColor(R.color.btn), ink, 18, 20, line);
        Button b = Ui.button(this, Cfg.hhmm(f.t2()), getColor(R.color.btn), ink, 18, 20, line);
        a.setOnClickListener(v -> pickTime(true));
        b.setOnClickListener(v -> pickTime(false));
        row.addView(a, new LinearLayout.LayoutParams(0, dp(56), 1f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, dp(56), 1f);
        blp.leftMargin = dp(10);
        row.addView(b, blp);
        LinearLayout.LayoutParams lp = match();
        lp.topMargin = dp(10);
        c.addView(row, lp);
    }

    private void pickTime(boolean first) {
        int cur = first ? f.t1() : f.t2();
        new TimePickerDialog(this, (v, h, m) -> {
            int t = h * 60 + m;
            if (first) f.setTimes(t, f.t2()); else f.setTimes(f.t1(), t);
            Sched.plan(this);
            render();
            new Thread(() -> {
                Sync.publishIfNeeded(this, true);
                runOnUiThread(() -> Toast.makeText(this, new Cfg(this).cfgSent() > System.currentTimeMillis() - 60_000L
                        ? "Horas enviadas al móvil de mamá." : "No hay internet: se enviarán más tarde.", Toast.LENGTH_LONG).show());
            }).start();
        }, cur / 60, cur % 60, true).show();
    }

    private void permsCard() {
        boolean notif = Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS);
        boolean full = fullScreenOk();
        boolean bat = ignoringBattery();
        boolean exact = Sched.canExact(this);
        boolean mom = Cfg.MAMA.equals(f.mode());
        boolean overlay = !mom || Settings.canDrawOverlays(this);
        boolean call = !mom || has(Manifest.permission.CALL_PHONE);
        if (notif && full && bat && exact && overlay && call) {
            TextView ok = label("✓ Todos los permisos están bien.");
            ok.setTextColor(getColor(R.color.green));
            ok.setPadding(dp(4), dp(16), dp(4), 0);
            col.addView(ok);
            return;
        }
        LinearLayout c = card("Permisos que faltan");
        StringBuilder sb = new StringBuilder();
        if (!notif) sb.append("✗  Notificaciones\n");
        if (!full) sb.append("✗  Avisos a pantalla completa\n");
        if (!exact) sb.append("✗  Alarmas a la hora exacta\n");
        if (!bat) sb.append("✗  Sin ahorro de batería\n");
        if (!overlay) sb.append("✗  Mostrar sobre otras apps (aviso a pantalla completa)\n");
        if (!call) sb.append("✗  Hacer llamadas (botón rojo)\n");
        TextView t = Ui.text(this, sb.toString().trim(), 15, ink, false);
        t.setLineSpacing(dp(4), 1f);
        c.addView(t);
        Button b = Ui.button(this, "Dar los permisos", getColor(R.color.peach), getColor(R.color.peachInk), 18, 15, 0);
        b.setOnClickListener(v -> askPermissions());
        LinearLayout.LayoutParams lp = match(dp(52));
        lp.topMargin = dp(12);
        c.addView(b, lp);
        c.addView(label("En Xiaomi, activa también «Inicio automático» en los ajustes de la app."));
    }

    private void askPermissions() {
        if (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, RQ_NOTIF);
            return;
        }
        if (!fullScreenOk()) {
            open(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())));
            return;
        }
        if (!Sched.canExact(this)) {
            open(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
            return;
        }
        if (!ignoringBattery()) {
            @SuppressLint("BatteryLife") Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName()));
            open(i);
            return;
        }
        if (Cfg.MAMA.equals(f.mode())) {
            if (!Settings.canDrawOverlays(this)) {
                open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
                return;
            }
            if (!has(Manifest.permission.CALL_PHONE)) {
                requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, RQ_CALL_SETUP);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int rq, String[] p, int[] r) {
        super.onRequestPermissionsResult(rq, p, r);
        if (rq == RQ_CALL_NOW) {
            Help.call(this);        // con permiso llama; sin permiso abre el teclado con el número
            return;
        }
        if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) askPermissions();
        render();
    }

    // ---------- Utilidades ----------

    private String when(long t) {
        String d = DateUtils.isToday(t) ? "hoy"
                : DateUtils.isToday(t - DateUtils.DAY_IN_MILLIS) ? "mañana"
                : DateUtils.isToday(t + DateUtils.DAY_IN_MILLIS) ? "ayer" : "el día " + new java.text.SimpleDateFormat("d", new java.util.Locale("es", "ES")).format(new java.util.Date(t));
        return d + " a las " + Notif.hora(t);
    }

    private static String marginText(int min) {
        return min < 60 ? min + " minutos" : min == 60 ? "60 minutos (1 hora)" : min == 90 ? "90 minutos (1 hora y media)" : (min / 60) + " horas";
    }

    private LinearLayout statusCard(String title, String sub, int bg, int fg) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.round(this, getColor(bg), 28));
        c.setPadding(dp(22), dp(22), dp(22), dp(22));
        c.addView(Ui.text(this, title, 24, getColor(fg), true));
        TextView s = Ui.text(this, sub, 15, getColor(fg), false);
        s.setPadding(0, dp(4), 0, 0);
        c.addView(s);
        LinearLayout.LayoutParams lp = match();
        lp.topMargin = dp(20);
        col.addView(c, lp);
        return c;
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.round(this, card, 28));
        c.setPadding(dp(20), dp(18), dp(20), dp(20));
        c.addView(Ui.text(this, title, 16, ink, true));
        LinearLayout.LayoutParams lp = match();
        lp.topMargin = dp(14);
        col.addView(c, lp);
        return c;
    }

    private TextView label(String t) {
        TextView v = Ui.text(this, t, 14, mute, false);
        v.setPadding(0, dp(4), 0, 0);
        return v;
    }

    private LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams match(int h) {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h);
    }

    private LinearLayout.LayoutParams wrap(int h) {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, h);
    }

    private int dp(float v) { return Ui.dp(this, v); }

    private boolean has(String perm) { return checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED; }

    private boolean fullScreenOk() {
        if (Build.VERSION.SDK_INT < 34) return true;
        NotificationManager nm = getSystemService(NotificationManager.class);
        return nm != null && nm.canUseFullScreenIntent();
    }

    private boolean ignoringBattery() {
        PowerManager pm = getSystemService(PowerManager.class);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    private void open(Intent i) {
        try { startActivity(i); } catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
            catch (Exception ignored) { }
        }
    }

    private void confirm(String q, String yes, Runnable r) {
        new AlertDialog.Builder(this).setMessage(q).setPositiveButton(yes, (d, w) -> r.run())
                .setNegativeButton("Cancelar", null).show();
    }
}
