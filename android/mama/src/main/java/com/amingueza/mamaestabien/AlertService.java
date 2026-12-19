package com.amingueza.mamaestabien;

import android.app.Service;
import android.content.Context;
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

/** Mi móvil: suena como un despertador hasta que la paras (máx. 3 min). */
public class AlertService extends Service {
    static final String ACTION_STOP = "com.amingueza.mamaestabien.STOP";
    static final String ACTION_STOPPED = "com.amingueza.mamaestabien.STOPPED";
    static final String EXTRA_SLOT = "slot";

    private MediaPlayer player;
    private Vibrator vibrator;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean ringing = false;

    static void start(Context c, long slot) {
        new Cfg(c).setShowSlot(slot);
        Intent i = new Intent(c, AlertService.class).putExtra(EXTRA_SLOT, slot);
        try {
            c.startForegroundService(i);
        } catch (Exception e) {
            Notif.channels(c);
            c.getSystemService(android.app.NotificationManager.class).notify(Notif.ID_ALERT, Notif.alert(c, text(slot)));
        }
    }

    static String text(long slot) {
        return slot == 0 ? "Esto es una prueba de la alarma."
                : "No ha contestado al aviso de las " + Notif.hora(slot) + ". Llámala para ver si está bien.";
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopAll();
            return START_NOT_STICKY;
        }
        long slot = intent == null ? 0 : intent.getLongExtra(EXTRA_SLOT, 0);
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(Notif.ID_ALERT, Notif.alert(this, text(slot)), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(Notif.ID_ALERT, Notif.alert(this, text(slot)));
            }
        } catch (Exception e) {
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
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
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
            vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 900, 400, 900, 400}, 0),
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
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
