package com.amingueza.dondeaparque;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Pantalla completa roja de la alarma «Atención coche». Se muestra incluso con el móvil bloqueado. */
public class AlarmActivity extends Activity {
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
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(0xFFB91C1C);

        Store s = new Store(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(0xFFDC2626);
        int pad = dp(28);
        root.setPadding(pad, pad, pad, pad);

        TextView icon = text("P", 96, true);
        TextView title = text("ATENCIÓN\nCOCHE", 46, true);
        title.setPadding(0, dp(8), 0, dp(16));
        String body = s.zone() == null ? "Revisa el tique del aparcamiento."
                : "Tu tique de " + Zona.nombre(s.zone()) + " caduca a las " + Zona.hora(s.paidUntil()) + ".";
        TextView msg = text(body, 22, false);
        TextView sub = text("Ve a pagar o a mover el coche.", 18, false);
        sub.setAlpha(0.9f);
        sub.setPadding(0, dp(8), 0, dp(40));

        Button stop = button("Parar alarma", 0xFFFFFFFF, 0xFFB91C1C);
        stop.setOnClickListener(v -> stopAlarm());
        Button renew = button("He pagado más tiempo", 0x33FFFFFF, 0xFFFFFFFF);
        renew.setOnClickListener(v -> {
            stopAlarm();
            Intent i = new Intent(this, MainActivity.class)
                    .setAction(MainActivity.ACTION_RENEW)
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        });

        root.addView(icon);
        root.addView(title);
        root.addView(msg);
        root.addView(sub);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(64));
        lp.bottomMargin = dp(14);
        root.addView(stop, lp);
        root.addView(renew, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(64)));
        setContentView(root);

        IntentFilter f = new IntentFilter(AlarmService.ACTION_STOPPED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(stopped, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(stopped, f);
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(stopped); } catch (Exception ignored) { }
        super.onDestroy();
    }

    private void stopAlarm() {
        startService(new Intent(this, AlarmService.class).setAction(AlarmService.ACTION_STOP));
        finish();
    }

    private TextView text(String t, int sp, boolean bold) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextColor(0xFFFFFFFF);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setGravity(Gravity.CENTER);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private Button button(String t, int bg, int fg) {
        Button btn = new Button(this);
        btn.setText(t);
        btn.setAllCaps(false);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextColor(fg);
        btn.setStateListAnimator(null);
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setCornerRadius(dp(18));
        btn.setBackground(d);
        return btn;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
