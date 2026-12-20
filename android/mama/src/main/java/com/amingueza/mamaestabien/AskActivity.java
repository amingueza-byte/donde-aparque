package com.amingueza.mamaestabien;

import android.app.Activity;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Móvil de mamá: pantalla grande y clara con el botón «Estoy bien». */
public class AskActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(getColor(R.color.bg));
        int pad = Ui.dp(this, 28);
        root.setPadding(pad, Ui.dp(this, 56), pad, Ui.dp(this, 32));

        ImageView heart = new ImageView(this);
        heart.setImageResource(R.drawable.ic_heart);
        heart.setBackground(Ui.round(this, getColor(R.color.lav), 999));
        int ip = Ui.dp(this, 26);
        heart.setPadding(ip, ip, ip, ip);
        root.addView(heart, new LinearLayout.LayoutParams(Ui.dp(this, 120), Ui.dp(this, 120)));

        TextView hi = Ui.text(this, "Hola,\n¿qué tal estás?", 36, getColor(R.color.ink), false);
        hi.setGravity(Gravity.CENTER);
        hi.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 10));
        root.addView(hi);

        TextView sub = Ui.text(this, "Pulsa el botón verde para que sepan que estás bien.", 20, getColor(R.color.mute), false);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub);

        // Botones justo debajo del texto, no al fondo de la pantalla
        android.view.View gap = new android.view.View(this);
        root.addView(gap, new LinearLayout.LayoutParams(1, Ui.dp(this, 28)));

        Button ok = Ui.button(this, "Estoy bien", getColor(R.color.mint), getColor(R.color.mintInk), 36, 34, 0);
        root.addView(ok, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 170)));

        Button help = Ui.button(this, "Necesito ayuda", getColor(R.color.coral), getColor(R.color.coralInk), 32, 26, 0);
        help.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_phone, 0, 0, 0);
        help.setCompoundDrawablePadding(Ui.dp(this, 12));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 100));
        hp.topMargin = Ui.dp(this, 14);
        root.addView(help, hp);
        help.setOnClickListener(v -> { Help.call(this); finish(); });

        Button later = Ui.button(this, "Cerrar", Color.TRANSPARENT, getColor(R.color.mute), 18, 16, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 48));
        lp.topMargin = Ui.dp(this, 6);
        root.addView(later, lp);

        ok.setOnClickListener(v -> {
            OkSender.send(this, null);
            ok.setEnabled(false);
            later.setVisibility(android.view.View.INVISIBLE);
            help.setVisibility(android.view.View.INVISIBLE);
            ok.setText("¡Gracias!\nYa está avisado");
            ok.setTextSize(26);
            new Handler(Looper.getMainLooper()).postDelayed(this::finish, 2500);
        });
        later.setOnClickListener(v -> finish());
        setContentView(root);
    }
}
