package com.amingueza.mamaestabien;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Mi móvil: alarma a pantalla completa cuando mamá no responde. */
public class AlertActivity extends Activity {
    private final BroadcastReceiver stopped = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { finish(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(0xFFFF8A80);
        getWindow().setNavigationBarColor(0xFFD93A35);

        Cfg f = new Cfg(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFFFF8A80, 0xFFF0524A, 0xFFD93A35}));
        int pad = Ui.dp(this, 28);
        root.setPadding(pad, Ui.dp(this, 80), pad, Ui.dp(this, 40));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_phone);
        icon.setBackground(Ui.round(this, 0xFFFFFFFF, 999));
        int ip = Ui.dp(this, 30);
        icon.setPadding(ip, ip, ip, ip);
        root.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 120), Ui.dp(this, 120)));

        TextView title = Ui.text(this, "ATENCIÓN\nMAMÁ NO HA\nRESPONDIDO", 38, 0xFFFFFFFF, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(this, 32), 0, Ui.dp(this, 16));
        root.addView(title);

        long slot = f.showSlot();
        TextView msg = Ui.text(this, slot == 0 ? "Esto es una prueba de la alarma."
                : "No ha contestado al aviso de las " + Notif.hora(slot) + ".\nLlámala para ver si está bien.", 19, 0xFFFFFFFF, false);
        msg.setGravity(Gravity.CENTER);
        root.addView(msg);

        root.addView(new android.view.View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        Button call = Ui.button(this, "Llamar a mamá", 0xFFFFFFFF, 0xFFC62828, 22, 20, 0);
        call.setOnClickListener(v -> {
            stopAlarm();
            Intent i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + f.phone().replaceAll("[^0-9+]", "")));
            try { startActivity(i); } catch (Exception ignored) { }
            finish();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 64));
        lp.bottomMargin = Ui.dp(this, 14);
        root.addView(call, lp);

        Button done = Ui.button(this, "Ya he hablado con ella", 0x33FFFFFF, 0xFFFFFFFF, 22, 19, 0);
        done.setOnClickListener(v -> { stopAlarm(); finish(); });
        root.addView(done, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 64)));
        setContentView(root);

        IntentFilter fl = new IntentFilter(AlertService.ACTION_STOPPED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(stopped, fl, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(stopped, fl);
    }

    private void stopAlarm() {
        startService(new Intent(this, AlertService.class).setAction(AlertService.ACTION_STOP));
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(stopped); } catch (Exception ignored) { }
        super.onDestroy();
    }
}
