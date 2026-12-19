package com.amingueza.dondeaparque;

import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** Hace sonar la alarma «Atención coche»: sonido de alarma en bucle y vibración, hasta que la paras (máx. 3 min). */
public class AlarmService extends Service {
    static final String ACTION_STOP = "com.amingueza.dondeaparque.PARAR";
    static final String ACTION_STOPPED = "com.amingueza.dondeaparque.PARADA";

    private MediaPlayer player;
    private Vibrator vibrator;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean ringing = false;

    static String text(Store s) {
        return "Tu tique de " + Zona.nombre(s.zone()) + " caduca a las " + Zona.hora(s.paidUntil())
                + ". Ve a pagar o a mover el coche.";
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopAll();
            return START_NOT_STICKY;
        }
        Store s = new Store(this);
        if (s.zone() == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(Notif.ID_ALARM, Notif.alarm(this, text(s)), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(Notif.ID_ALARM, Notif.alarm(this, text(s)));
            }
        } catch (Exception e) {
            Notif.show(this, "Atención coche", text(s), false);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!ringing) {
            ringing = true;
            startSound();
            startVibration();
            h.postDelayed(this::stopAll, 3 * 60_000L);
        }
        return START_NOT_STICKY;
    }

    private void startSound() {
        Uri uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM);
        if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        if (uri == null) return;
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            player.setDataSource(this, uri);
            player.setLooping(true);
            player.prepare();
            player.start();
        } catch (Exception e) {
            if (player != null) { player.release(); player = null; }
        }
    }

    private void startVibration() {
        try {
            vibrator = getSystemService(Vibrator.class);
            if (vibrator == null) return;
            long[] pattern = {0, 900, 400, 900, 400};
            AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build();
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0), aa);
        } catch (Exception ignored) { }
    }

    private void stopAll() {
        h.removeCallbacksAndMessages(null);
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) { }
            player.release();
            player = null;
        }
        if (vibrator != null) vibrator.cancel();
        ringing = false;
        sendBroadcast(new Intent(ACTION_STOPPED).setPackage(getPackageName()));
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        if (player != null) { player.release(); player = null; }
        if (vibrator != null) vibrator.cancel();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
