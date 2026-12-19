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
        getWindow().setStatusBarColor(0xFFFF8A80);
        getWindow().setNavigationBarColor(0xFFD93A35);

        Store s = new Store(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFFFF8A80, 0xFFF0524A, 0xFFD93A35});
        root.setBackground(bg);
        int pad = dp(28);
        root.setPadding(pad, dp(72), pad, dp(40));

        // Icono del coche con ondas
        android.widget.FrameLayout pulse = new android.widget.FrameLayout(this);
        int[] sizes = {220, 180, 140};
        int[] alphas = {0x0F, 0x1A, 0x2E};
        for (int k = 0; k < sizes.length; k++) {
            android.view.View ring = new android.view.View(this);
            GradientDrawable rd = new GradientDrawable();
            rd.setShape(GradientDrawable.OVAL);
            rd.setColor((alphas[k] << 24) | 0xFFFFFF);
            ring.setBackground(rd);
            android.widget.FrameLayout.LayoutParams rp = new android.widget.FrameLayout.LayoutParams(dp(sizes[k]), dp(sizes[k]), Gravity.CENTER);
            pulse.addView(ring, rp);
        }
        android.widget.ImageView car = new android.widget.ImageView(this);
        GradientDrawable cd = new GradientDrawable();
        cd.setShape(GradientDrawable.OVAL);
        cd.setColor(0xFFFFFFFF);
        car.setBackground(cd);
        car.setImageResource(R.drawable.ic_car_alarm);
        car.setPadding(dp(26), dp(26), dp(26), dp(26));
        pulse.addView(car, new android.widget.FrameLayout.LayoutParams(dp(112), dp(112), Gravity.CENTER));
        root.addView(pulse, new LinearLayout.LayoutParams(dp(220), dp(220)));

        // La animación de las ondas (respira)
        android.animation.ObjectAnimator sx = android.animation.ObjectAnimator.ofFloat(pulse, "scaleX", 1f, 1.08f);
        android.animation.ObjectAnimator sy = android.animation.ObjectAnimator.ofFloat(pulse, "scaleY", 1f, 1.08f);
        for (android.animation.ObjectAnimator a : new android.animation.ObjectAnimator[]{sx, sy}) {
            a.setDuration(700);
            a.setRepeatMode(android.animation.ValueAnimator.REVERSE);
            a.setRepeatCount(android.animation.ValueAnimator.INFINITE);
            a.start();
        }

        TextView title = text("ATENCIÓN\nCOCHE", 44, true);
        title.setPadding(0, dp(36), 0, 0);
        title.setLetterSpacing(0.02f);
        String body = s.zone() == null ? "Revisa el tique del aparcamiento."
                : "Tu tique de " + Zona.nombre(s.zone()) + " caduca\na las " + Zona.hora(s.paidUntil());
        TextView msg = text(body, 19, false);
        msg.setPadding(0, dp(16), 0, 0);
        long left = s.paidUntil() - System.currentTimeMillis();
        String quedan = s.zone() == null ? "" : left <= 0 ? "Ya ha caducado"
                : "Quedan " + Math.max(1, Math.round(left / 60_000.0)) + " minutos";
        TextView pill = text(quedan, 17, true);
        GradientDrawable pd = new GradientDrawable();
        pd.setColor(0x2EFFFFFF);
        pd.setCornerRadius(dp(16));
        pill.setBackground(pd);
        pill.setPadding(dp(16), dp(10), dp(16), dp(10));
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pillLp.topMargin = dp(20);

        android.view.View spacer = new android.view.View(this);

        Button stop = button("Parar alarma", 0xFFFFFFFF, 0xFFC62828);
        stop.setOnClickListener(v -> stopAlarm());
        Button renew = button("He pagado más tiempo", 0x33FFFFFF, 0xFFFFFFFF);
        renew.setOnClickListener(v -> {
            stopAlarm();
            Intent i = new Intent(this, MainActivity.class)
                    .setAction(MainActivity.ACTION_RENEW)
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        });

        root.addView(title);
        root.addView(msg);
        if (!quedan.isEmpty()) root.addView(pill, pillLp);
        root.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));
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
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.setTextColor(fg);
        btn.setStateListAnimator(null);
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setCornerRadius(dp(22));
        btn.setBackground(d);
        return btn;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
