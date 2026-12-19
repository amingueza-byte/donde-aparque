package com.amingueza.dondeaparque;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Pantalla que aparece al aparcar y no se quita hasta que respondes:
 * zona libre, zona azul o zona naranja (o «no he aparcado»).
 */
public class ParkedActivity extends Activity {
    static final String EXTRA_ANSWER = "respuesta";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // Respuesta directa desde un botón de la notificación
        String answer = getIntent().getStringExtra(EXTRA_ANSWER);
        if ("libre".equals(answer)) { answered(); finish(); return; }

        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        setFinishOnTouchOutside(false);

        Store s = new Store(this);
        int bg = getColor(R.color.bg), ink = getColor(R.color.ink), mute = getColor(R.color.mute);
        getWindow().setStatusBarColor(bg);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(bg);
        root.setPadding(dp(24), dp(64), dp(24), dp(32));

        ImageView pin = new ImageView(this);
        pin.setImageResource(R.drawable.ic_pin);
        GradientDrawable pb = new GradientDrawable();
        pb.setShape(GradientDrawable.OVAL);
        pb.setColor(getColor(R.color.sky1));
        pin.setBackground(pb);
        pin.setPadding(dp(26), dp(26), dp(26), dp(26));
        root.addView(pin, new LinearLayout.LayoutParams(dp(112), dp(112)));

        TextView title = text("Coche aparcado", 32, ink, false);
        title.setPadding(0, dp(24), 0, dp(6));
        root.addView(title, full());
        String street = s.street();
        String sub = (street != null ? street + "\n" : "")
                + "Guardado a las " + Zona.hora(s.hasSpot() ? s.time() : System.currentTimeMillis())
                + (s.hasSpot() ? " · " + Math.round(s.acc()) + " m de precisión" : "");
        root.addView(text(sub, 16, mute, false), full());

        TextView q = text("¿Dónde has aparcado?", 20, ink, true);
        q.setPadding(0, dp(36), 0, dp(14));
        root.addView(q, full());

        root.addView(choice("Zona libre", R.color.mint, R.color.mintInk, () -> { answered(); finish(); }), choiceLp());
        root.addView(choice("Zona azul", R.color.sky1, R.color.skyInk, () -> zone("azul")), choiceLp());
        root.addView(choice("Zona naranja", R.color.peach, R.color.peachInk, () -> zone("naranja")), choiceLp());

        root.addView(new android.view.View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        Button no = new Button(this);
        no.setText("No he aparcado (borrar)");
        no.setAllCaps(false);
        no.setTextColor(mute);
        no.setBackgroundColor(Color.TRANSPARENT);
        no.setStateListAnimator(null);
        no.setOnClickListener(v -> {
            s.clearSpot();
            answered();
            finish();
        });
        root.addView(no, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(52)));
        setContentView(root);
    }

    /** El botón «atrás» no la cierra: hay que responder. */
    @Override
    public void onBackPressed() { }

    private void zone(String z) {
        answered();
        startActivity(new Intent(this, MainActivity.class)
                .setAction(MainActivity.ACTION_ZONE)
                .putExtra(MainActivity.EXTRA_ZONE, z)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }

    private void answered() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(Notif.ID_RESULT);
    }

    private android.view.View choice(String label, int bgRes, int fgRes, Runnable r) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(getColor(fgRes));
        b.setStateListAnimator(null);
        GradientDrawable d = new GradientDrawable();
        d.setColor(getColor(bgRes));
        d.setCornerRadius(dp(22));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000), d, null));
        b.setOnClickListener(v -> r.run());
        return b;
    }

    private LinearLayout.LayoutParams choiceLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(68));
        lp.bottomMargin = dp(12);
        return lp;
    }

    private LinearLayout.LayoutParams full() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private TextView text(String t, float sp, int color, boolean medium) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER);
        if (medium) v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return v;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
