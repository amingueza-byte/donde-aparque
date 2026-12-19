package com.amingueza.dondeaparque;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.provider.MediaStore;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import androidx.core.content.FileProvider;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    static final String ACTION_PARK = "com.amingueza.dondeaparque.PARK";
    static final String ACTION_ZONE = "com.amingueza.dondeaparque.ZONA";
    static final String ACTION_RENEW = "com.amingueza.dondeaparque.RENOVAR";
    static final String EXTRA_ZONE = "zona";

    private static final int RQ_PARK = 10;      // ubicación para guardar a mano
    private static final int RQ_DIST = 11;      // ubicación para la distancia
    private static final int RQ_SETUP = 12;     // permisos del guardado automático
    private static final int RQ_BG = 13;        // ubicación "todo el tiempo"
    private static final int RQ_BT_LIST = 14;   // permiso Bluetooth para elegir el coche
    private static final int RQ_NOTIF = 15;     // notificaciones para la alarma
    private static final int RQ_PHOTO = 20;     // cámara

    private static final Locale ES = new Locale("es", "ES");

    private Store store;
    private TextView btnPark;
    private View parkCard, zoneBox;
    private ImageView ivArrow, ivAutoIcon;
    private Button btnCar, btnPerms, btnBattery, btnAutostart, btnClear;
    private TextView tvMsg, tvWhen, tvMeta, tvDist, tvNone, tvCar, tvPerms;
    private View cardSaved;
    private EditText etNote;
    private Switch swAuto, swClear;
    private ImageView ivPhoto;
    private Button btnPhoto, btnZone, btnZoneOff;
    private TextView tvZone;
    private long photoStamp = -1;
    private String pendingZone = null;
    private View autoBody;
    private TextView tvAutoSummary;
    /** null = decide la app (plegado si todo está configurado); true/false = lo ha elegido la usuaria. */
    private Boolean autoOpen = null;
    private TextView tvAddr, tvCity;
    private long geoFor = -1;   // aparcamiento para el que ya se está buscando la calle
    private boolean busy = false;
    private boolean ignoreSwitch = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        store = new Store(this);
        Notif.channels(this);

        btnPark = findViewById(R.id.btnPark);
        parkCard = findViewById(R.id.parkCard);
        zoneBox = findViewById(R.id.zoneBox);
        ivArrow = findViewById(R.id.ivArrow);
        ivAutoIcon = findViewById(R.id.ivAutoIcon);
        btnCar = findViewById(R.id.btnCar);
        btnPerms = findViewById(R.id.btnPerms);
        btnBattery = findViewById(R.id.btnBattery);
        btnAutostart = findViewById(R.id.btnAutostart);
        btnClear = findViewById(R.id.btnClear);
        tvMsg = findViewById(R.id.tvMsg);
        tvWhen = findViewById(R.id.tvWhen);
        tvMeta = findViewById(R.id.tvMeta);
        tvDist = findViewById(R.id.tvDist);
        tvNone = findViewById(R.id.tvNone);
        tvCar = findViewById(R.id.tvCar);
        tvPerms = findViewById(R.id.tvPerms);
        cardSaved = findViewById(R.id.cardSaved);
        etNote = findViewById(R.id.etNote);
        swAuto = findViewById(R.id.swAuto);
        swClear = findViewById(R.id.swClear);
        ivPhoto = findViewById(R.id.ivPhoto);
        btnPhoto = findViewById(R.id.btnPhoto);
        btnZone = findViewById(R.id.btnZone);
        btnZoneOff = findViewById(R.id.btnZoneOff);
        tvZone = findViewById(R.id.tvZone);
        tvAddr = findViewById(R.id.tvAddr);
        tvCity = findViewById(R.id.tvCity);
        autoBody = findViewById(R.id.autoBody);
        tvAutoSummary = findViewById(R.id.tvAutoSummary);
        findViewById(R.id.autoHeader).setOnClickListener(v -> {
            autoOpen = autoBody.getVisibility() != View.VISIBLE;
            render();
        });

        btnPhoto.setOnClickListener(v -> takePhoto());
        ivPhoto.setOnClickListener(v -> viewPhoto());
        btnZone.setOnClickListener(v -> {
            if (store.zone() != null) pickTime(store.zone());
            else askZone(false);
        });
        btnZoneOff.setOnClickListener(v -> confirm("¿Quitar el aviso de la zona azul o naranja?", "Quitar", () -> {
            Zona.cancel(this);
            msg("Aviso quitado.", false);
            render();
        }));
        swClear.setOnCheckedChangeListener((b, on) -> {
            if (!ignoreSwitch) store.setAutoClear(on);
        });

        parkCard.setOnClickListener(v -> onParkPressed());
        findViewById(R.id.btnGo).setOnClickListener(v -> showMap());
        btnClear.setOnClickListener(v -> confirm("¿Borrar el aparcamiento guardado?", "Borrar", () -> {
            store.clearSpot();
            msg("Aparcamiento borrado.", false);
            render();
        }));
        btnCar.setOnClickListener(v -> chooseCar());
        btnPerms.setOnClickListener(v -> nextSetupStep(true));
        btnBattery.setOnClickListener(v -> askBattery());
        btnAutostart.setOnClickListener(v -> openAutostart());
        findViewById(R.id.btnTestAuto).setOnClickListener(v -> {
            store.addLog("Prueba manual del guardado automático");
            try {
                startForegroundService(new Intent(this, ParkService.class));
                msg("Prueba en marcha: en unos segundos te llegará la notificación «Coche aparcado».", false);
            } catch (Exception e) {
                msg("No se pudo iniciar la prueba: " + e.getClass().getSimpleName(), true);
            }
        });
        swAuto.setOnCheckedChangeListener((b, on) -> {
            if (ignoreSwitch) return;
            store.setAuto(on);
            if (on) {
                if (store.carAddr() == null) chooseCar();
                else nextSetupStep(true);
            }
            render();
        });
        etNote.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (store.hasSpot()) store.setNote(s.toString());
            }
        });

        render();
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void handleIntent(Intent i) {
        if (i == null || i.getAction() == null) return;
        String a = i.getAction();
        if (ACTION_PARK.equals(a)) {
            i.setAction(null);
            startPark();
        } else if (ACTION_ZONE.equals(a)) {
            String z = i.getStringExtra(EXTRA_ZONE);
            i.setAction(null);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.cancel(Notif.ID_RESULT);
            if (store.hasSpot()) pickTime(z == null ? "azul" : z);
        } else if (ACTION_RENEW.equals(a)) {
            i.setAction(null);
            String z = store.zone();
            pickTime(z == null ? "azul" : z);
        }
    }

    // ---------- Guardar a mano ----------

    private void onParkPressed() {
        if (busy) return;
        if (store.hasSpot()) {
            confirm("¿Sustituir el aparcamiento guardado por tu ubicación actual?", "Sí, guardar", this::startPark);
        } else {
            startPark();
        }
    }

    private void startPark() {
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, RQ_PARK);
            return;
        }
        busy = true;
        parkCard.setEnabled(false);
        btnPark.setText("Buscando GPS…");
        msg("", false);
        Fixer.get(this, 40_000,
                acc -> btnPark.setText("Afinando… " + Math.round(acc) + " m"),
                loc -> {
            busy = false;
            parkCard.setEnabled(true);
            btnPark.setText("He aparcado aquí");
            if (loc == null) {
                msg("No he podido obtener la ubicación. Comprueba que la ubicación del móvil está activada e inténtalo otra vez.", true);
                return;
            }
            store.newSpot(loc, false);
            etNote.setText("");
            if (loc.getAccuracy() > 20) {
                msg("Guardado, pero con poca precisión (" + Math.round(loc.getAccuracy()) + " m). Si estás a cubierto, sal a cielo abierto y vuelve a pulsar.", true);
            } else {
                msg("¡Guardado con " + Math.round(loc.getAccuracy()) + " m de precisión! Ya puedes irte tranquila.", false);
            }
            vibrate();
            tvDist.setVisibility(View.GONE);
            render();
            askZone(true);
        });
    }

    // ---------- Dirección ----------

    private void showAddress() {
        String street = store.street();
        if (street != null) {
            tvAddr.setText(street);
            tvAddr.setVisibility(View.VISIBLE);
            tvCity.setVisibility(View.GONE);
            return;
        }
        tvCity.setVisibility(View.GONE);
        final long t = store.time();
        if (geoFor == t) return;            // ya se está buscando
        geoFor = t;
        tvAddr.setText("Buscando la calle…");
        tvAddr.setVisibility(View.VISIBLE);
        Geo.lookup(this, store.lat(), store.lng(), (st, city) -> {
            if (st == null) {
                tvAddr.setVisibility(View.GONE);   // sin internet: se reintenta al volver a abrir la app
                geoFor = -1;
                return;
            }
            store.setAddress(t, st, city);
            render();
        });
    }

    // ---------- Foto del sitio ----------

    private Uri uriFor(File f) {
        return FileProvider.getUriForFile(this, getPackageName() + ".files", f);
    }

    private void takePhoto() {
        File tmp = store.photoTmp();
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        i.putExtra(MediaStore.EXTRA_OUTPUT, uriFor(tmp));
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(i, RQ_PHOTO);
        } catch (ActivityNotFoundException e) {
            msg("No encuentro la app de la cámara.", true);
        }
    }

    @Override
    protected void onActivityResult(int rq, int result, Intent data) {
        super.onActivityResult(rq, result, data);
        if (rq != RQ_PHOTO) return;
        File tmp = store.photoTmp();
        if (result == RESULT_OK && tmp.exists() && tmp.length() > 0) {
            File dst = store.photo();
            //noinspection ResultOfMethodCallIgnored
            dst.delete();
            if (tmp.renameTo(dst)) msg("Foto guardada.", false);
            photoStamp = -1;
        } else {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
        render();
    }

    private void viewPhoto() {
        File f = store.photo();
        if (!f.exists()) return;
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uriFor(f), "image/jpeg");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            msg("No encuentro ninguna app para ver fotos.", true);
        }
    }

    private void loadPhoto() {
        File f = store.photo();
        if (!f.exists()) {
            ivPhoto.setVisibility(View.GONE);
            ivPhoto.setImageDrawable(null);
            photoStamp = -1;
            btnPhoto.setText("Hacer foto");
            return;
        }
        btnPhoto.setText("Repetir foto");
        ivPhoto.setVisibility(View.VISIBLE);
        if (f.lastModified() == photoStamp) return;
        photoStamp = f.lastModified();
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            int sample = 1;
            while (o.outWidth / (sample * 2) >= 900) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap bm = BitmapFactory.decodeFile(f.getPath(), o);
            if (bm == null) return;
            int rot = 0;
            switch (new ExifInterface(f.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                case ExifInterface.ORIENTATION_ROTATE_90: rot = 90; break;
                case ExifInterface.ORIENTATION_ROTATE_180: rot = 180; break;
                case ExifInterface.ORIENTATION_ROTATE_270: rot = 270; break;
            }
            if (rot != 0) {
                Matrix m = new Matrix();
                m.postRotate(rot);
                bm = Bitmap.createBitmap(bm, 0, 0, bm.getWidth(), bm.getHeight(), m, true);
            }
            ivPhoto.setImageBitmap(bm);
        } catch (Exception e) {
            ivPhoto.setVisibility(View.GONE);
        }
    }

    // ---------- Zona azul / naranja ----------

    private void askZone(boolean afterParking) {
        new AlertDialog.Builder(this)
                .setTitle(afterParking ? "¿Has aparcado en zona azul o naranja?" : "¿En qué zona has aparcado?")
                .setItems(new String[]{"Zona azul", "Zona naranja", "No, en zona libre"}, (d, which) -> {
                    if (which == 0) pickTime("azul");
                    else if (which == 1) pickTime("naranja");
                })
                .show();
    }

    /** Pide primero el día y después la hora hasta la que has pagado. */
    private void pickTime(String zone) {
        Calendar init = Calendar.getInstance();
        if (store.zone() != null && store.paidUntil() > System.currentTimeMillis()) init.setTimeInMillis(store.paidUntil());
        else init.add(Calendar.HOUR_OF_DAY, 1);
        DatePickerDialog dd = new DatePickerDialog(this, (v, y, mo, d) -> {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(init.getTimeInMillis());
            c.set(y, mo, d);
            pickHour(zone, c);
        }, init.get(Calendar.YEAR), init.get(Calendar.MONTH), init.get(Calendar.DAY_OF_MONTH));
        dd.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        dd.setTitle("¿Qué día caduca el tique de la " + Zona.nombre(zone) + "?");
        dd.show();
    }

    private void pickHour(String zone, Calendar day) {
        TimePickerDialog dlg = new TimePickerDialog(this, (v, hh, mm) -> {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(day.getTimeInMillis());
            c.set(Calendar.HOUR_OF_DAY, hh);
            c.set(Calendar.MINUTE, mm);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            if (c.getTimeInMillis() <= System.currentTimeMillis()) {
                msg("Esa hora ya ha pasado. Elige una hora posterior.", true);
                pickHour(zone, day);
                return;
            }
            long at = Zona.schedule(this, zone, c.getTimeInMillis());
            msg("Te avisaré con la alarma «Atención coche» " + Zona.cuando(at) + ".", false);
            render();
            ensureAlarmPermissions();
        }, day.get(Calendar.HOUR_OF_DAY), day.get(Calendar.MINUTE), true);
        dlg.setTitle("¿Hasta qué hora has pagado?");
        dlg.show();
    }

    /** La alarma necesita notificaciones y, en Android 14, permiso de pantalla completa. */
    private void ensureAlarmPermissions() {
        if (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, RQ_NOTIF);
            return;
        }
        if (!fullScreenOk()) {
            new AlertDialog.Builder(this)
                    .setTitle("Alarma a pantalla completa")
                    .setMessage("Para que la alarma «Atención coche» salga en grande aunque el móvil esté bloqueado, activa «Permitir notificaciones a pantalla completa» en la pantalla siguiente.")
                    .setPositiveButton("Continuar", (d, w) -> openFullScreenSettings())
                    .setNegativeButton("Ahora no", null)
                    .show();
            return;
        }
        if (!Zona.canExact(this)) {
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) { }
        }
    }

    private boolean fullScreenOk() {
        if (Build.VERSION.SDK_INT < 34) return true;
        NotificationManager nm = getSystemService(NotificationManager.class);
        return nm != null && nm.canUseFullScreenIntent();
    }

    private void openFullScreenSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            openAppSettings();
        }
    }

    // ---------- Ir al coche ----------

    private String ll() { return store.lat() + "," + store.lng(); }

    private void showMap() {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + ll() + "?q=" + ll() + "(Mi coche)"));
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            openUrl("https://www.google.com/maps/search/?api=1&query=" + ll());
        }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            msg("No encuentro ninguna app de mapas.", true);
        }
    }

    // ---------- Guardado automático ----------

    private void chooseCar() {
        if (Build.VERSION.SDK_INT >= 31 && !has(Manifest.permission.BLUETOOTH_CONNECT)) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, RQ_BT_LIST);
            return;
        }
        BluetoothManager bm = getSystemService(BluetoothManager.class);
        BluetoothAdapter ad = bm == null ? null : bm.getAdapter();
        if (ad == null) {
            msg("Este móvil no tiene Bluetooth.", true);
            return;
        }
        final List<String> names = new ArrayList<>();
        final List<String> addrs = new ArrayList<>();
        try {
            @SuppressLint("MissingPermission") Set<BluetoothDevice> bonded = ad.getBondedDevices();
            if (bonded != null) for (BluetoothDevice d : bonded) {
                @SuppressLint("MissingPermission") String n = d.getName();
                names.add(n == null || n.isEmpty() ? d.getAddress() : n);
                addrs.add(d.getAddress());
            }
        } catch (SecurityException e) {
            msg("Falta el permiso de Bluetooth.", true);
            return;
        }
        if (names.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("No hay dispositivos")
                    .setMessage("No veo ningún Bluetooth emparejado. Enciende el Bluetooth, empareja el móvil con el coche y vuelve a intentarlo.")
                    .setPositiveButton("Vale", null)
                    .show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("¿Cuál es el Bluetooth de tu coche?")
                .setItems(names.toArray(new String[0]), (dlg, which) -> {
                    store.setCar(addrs.get(which), names.get(which));
                    store.setAuto(true);
                    render();
                    nextSetupStep(true);
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    /** Pide, uno a uno, los permisos que faltan para el guardado automático. */
    private void nextSetupStep(boolean explain) {
        if (Build.VERSION.SDK_INT >= 31 && !has(Manifest.permission.BLUETOOTH_CONNECT)) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, RQ_SETUP);
            return;
        }
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, RQ_SETUP);
            return;
        }
        if (Build.VERSION.SDK_INT >= 29 && !has(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
            Runnable ask = () -> requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, RQ_BG);
            if (explain) {
                new AlertDialog.Builder(this)
                        .setTitle("Ubicación «todo el tiempo»")
                        .setMessage("Para guardar el sitio con el móvil en el bolsillo, la app necesita la ubicación también en segundo plano.\n\nEn la pantalla siguiente elige «Permitir todo el tiempo».")
                        .setPositiveButton("Continuar", (d, w) -> ask.run())
                        .setNegativeButton("Ahora no", null)
                        .show();
            } else {
                ask.run();
            }
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, RQ_SETUP);
            return;
        }
        if (!ignoringBattery()) {
            askBattery();
            return;
        }
        if (!fullScreenOk()) {
            openFullScreenSettings();
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Mostrar sobre otras apps")
                    .setMessage("Para que al aparcar te salga la pantalla de respuesta aunque estés usando otra app, activa «Mostrar sobre otras apps» para Dónde aparqué.\n\nEn Xiaomi activa también, en Otros permisos, «Mostrar ventanas emergentes mientras se ejecuta en segundo plano».")
                    .setPositiveButton("Continuar", (d, w) -> {
                        try {
                            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
                        } catch (Exception e) { openAppSettings(); }
                    })
                    .setNegativeButton("Ahora no", null)
                    .show();
            return;
        }
        render();
    }

    private void askBattery() {
        if (ignoringBattery()) {
            msg("El ahorro de batería ya está quitado.", false);
            return;
        }
        try {
            @SuppressLint("BatteryLife") Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception e) {
            openAppSettings();
        }
    }

    private void openAutostart() {
        String[][] candidates = {
                {"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                {"com.miui.securitycenter", "com.miui.powercenter.PowerSettings"},
        };
        for (String[] c : candidates) {
            try {
                Intent i = new Intent();
                i.setComponent(new ComponentName(c[0], c[1]));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                msg("Busca «Dónde aparqué» en la lista y actívala.", false);
                return;
            } catch (Exception ignored) { }
        }
        openAppSettings();
        msg("Activa «Inicio automático» en los ajustes de la app.", false);
    }

    private void openAppSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception ignored) { }
    }

    @Override
    public void onRequestPermissionsResult(int rq, String[] perms, int[] res) {
        super.onRequestPermissionsResult(rq, perms, res);
        boolean ok = res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED;
        switch (rq) {
            case RQ_PARK:
                if (ok) startPark();
                else msg("Sin permiso de ubicación no puedo guardar dónde has aparcado.", true);
                break;
            case RQ_BT_LIST:
                if (ok) chooseCar();
                else msg("Sin permiso de Bluetooth no puedo ver los dispositivos.", true);
                break;
            case RQ_SETUP:
                if (ok) nextSetupStep(true);
                break;
            case RQ_NOTIF:
                if (ok) ensureAlarmPermissions();
                else msg("Sin notificaciones, la alarma no podrá avisarte.", true);
                break;
            case RQ_BG:
                if (ok) nextSetupStep(false);
                else msg("Sin «Permitir todo el tiempo», el guardado automático puede fallar con la pantalla apagada.", true);
                break;
        }
        render();
    }

    // ---------- Pantalla ----------

    private void render() {
        boolean saved = store.hasSpot();
        cardSaved.setVisibility(saved ? View.VISIBLE : View.GONE);
        tvNone.setVisibility(saved ? View.GONE : View.VISIBLE);
        btnClear.setVisibility(saved ? View.VISIBLE : View.GONE);
        if (saved) {
            long t = store.time();
            String hora = new SimpleDateFormat("HH:mm", ES).format(new Date(t));
            String dia = DateUtils.isToday(t) ? "Hoy" : new SimpleDateFormat("EEEE d 'de' MMMM", ES).format(new Date(t));
            dia = dia.substring(0, 1).toUpperCase(ES) + dia.substring(1);
            tvWhen.setText(dia + ", " + hora);
            tvMeta.setText((store.wasAuto() ? "Automático" : "Manual") + " · " + Math.round(store.acc()) + " m");
            if (!etNote.hasFocus() && !etNote.getText().toString().equals(store.note())) {
                etNote.setText(store.note());
            }
            loadPhoto();
            showAddress();
            String z = store.zone();
            if (z != null) {
                long paid = store.paidUntil(), al = store.alarmAt();
                boolean expired = paid <= System.currentTimeMillis();
                String head = (z.equals("naranja") ? "Zona naranja" : "Zona azul") + " · hasta " + Zona.cuando(paid);
                String sub = expired ? "El tique ha caducado" : al > 0 ? "Alarma «Atención coche» " + Zona.cuando(al) : "";
                android.text.SpannableString zt = new android.text.SpannableString(head + (sub.isEmpty() ? "" : "\n" + sub));
                zt.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, head.length(), 0);
                tvZone.setText(zt);
                zoneBox.setVisibility(View.VISIBLE);
                btnZone.setText("Cambiar hora");
                btnZoneOff.setVisibility(View.VISIBLE);
            } else {
                zoneBox.setVisibility(View.GONE);
                btnZone.setText("Zona azul o naranja");
                btnZoneOff.setVisibility(View.GONE);
            }
        }

        ignoreSwitch = true;
        swAuto.setChecked(store.auto());
        swClear.setChecked(store.autoClear());
        ignoreSwitch = false;
        String car = store.carName();
        tvCar.setText(car == null ? "Coche: sin elegir" : "Coche: " + car);
        btnCar.setText(car == null ? "Elegir el Bluetooth del coche" : "Cambiar de coche");

        StringBuilder sb = new StringBuilder();
        boolean allOk = true;
        allOk &= line(sb, "Ubicación", has(Manifest.permission.ACCESS_FINE_LOCATION));
        if (Build.VERSION.SDK_INT >= 29)
            allOk &= line(sb, "Ubicación «todo el tiempo»", has(Manifest.permission.ACCESS_BACKGROUND_LOCATION));
        if (Build.VERSION.SDK_INT >= 31)
            allOk &= line(sb, "Bluetooth", has(Manifest.permission.BLUETOOTH_CONNECT));
        if (Build.VERSION.SDK_INT >= 33)
            allOk &= line(sb, "Notificaciones", has(Manifest.permission.POST_NOTIFICATIONS));
        if (Build.VERSION.SDK_INT >= 34)
            allOk &= line(sb, "Alarma a pantalla completa", fullScreenOk());
        allOk &= line(sb, "Mostrar sobre otras apps", Settings.canDrawOverlays(this));
        boolean bat = ignoringBattery();
        line(sb, "Sin ahorro de batería", bat);
        tvPerms.setText(sb.toString().trim());
        String log = store.log();
        ((TextView) findViewById(R.id.tvLog)).setText(log.isEmpty()
                ? "Todavía no ha llegado ningún aviso del Bluetooth. Si has desconectado el coche y aquí no sale nada, el móvil está bloqueando la app: activa el inicio automático."
                : log);
        btnPerms.setVisibility(allOk ? View.GONE : View.VISIBLE);
        btnBattery.setVisibility(bat ? View.GONE : View.VISIBLE);

        boolean ready = store.auto() && car != null && allOk && bat;
        boolean open = autoOpen != null ? autoOpen : !ready;
        autoBody.setVisibility(open ? View.VISIBLE : View.GONE);
        ivArrow.setRotation(open ? 180f : 0f);
        ivAutoIcon.setImageResource(ready ? R.drawable.ic_check : R.drawable.ic_warn);
        ivAutoIcon.setBackgroundResource(ready ? R.drawable.bg_circle_mint : R.drawable.bg_circle_peach);
        String summary;
        if (!store.auto()) summary = "Desactivado. Toca para configurarlo.";
        else if (car == null) summary = "Falta elegir el coche. Toca para configurarlo.";
        else if (!ready) summary = "Activado con " + car + ", pero falta algún permiso. Toca para revisarlo.";
        else summary = "Activado con «" + car + "» · Todo listo";
        tvAutoSummary.setText(summary);
        tvAutoSummary.setTextColor(getColor(R.color.mute));

    }

    private boolean line(StringBuilder sb, String what, boolean ok) {
        sb.append(ok ? "✓  " : "✗  ").append(what).append(ok ? "" : " (falta)").append('\n');
        return ok;
    }

    private boolean has(String perm) {
        return checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean ignoringBattery() {
        PowerManager pm = getSystemService(PowerManager.class);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    private void msg(String text, boolean error) {
        tvMsg.setText(text);
        tvMsg.setVisibility(text == null || text.isEmpty() ? View.GONE : View.VISIBLE);
        tvMsg.setTextColor(getColor(error ? R.color.red : R.color.green));
    }

    private void confirm(String question, String yes, Runnable onYes) {
        new AlertDialog.Builder(this)
                .setMessage(question)
                .setPositiveButton(yes, (d, w) -> onYes.run())
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void vibrate() {
        try {
            Vibrator v = getSystemService(Vibrator.class);
            if (v != null) v.vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) { }
    }
}
