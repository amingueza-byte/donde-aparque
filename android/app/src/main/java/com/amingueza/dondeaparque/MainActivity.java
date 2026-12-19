package com.amingueza.dondeaparque;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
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
import android.widget.Switch;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    static final String ACTION_PARK = "com.amingueza.dondeaparque.PARK";

    private static final int RQ_PARK = 10;      // ubicación para guardar a mano
    private static final int RQ_DIST = 11;      // ubicación para la distancia
    private static final int RQ_SETUP = 12;     // permisos del guardado automático
    private static final int RQ_BG = 13;        // ubicación "todo el tiempo"
    private static final int RQ_BT_LIST = 14;   // permiso Bluetooth para elegir el coche

    private static final Locale ES = new Locale("es", "ES");

    private Store store;
    private Button btnPark, btnCar, btnPerms, btnBattery, btnAutostart, btnClear;
    private TextView tvMsg, tvWhen, tvMeta, tvDist, tvNone, tvCar, tvPerms;
    private View cardSaved;
    private EditText etNote;
    private Switch swAuto;
    private boolean busy = false;
    private boolean ignoreSwitch = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        store = new Store(this);
        Notif.channels(this);

        btnPark = findViewById(R.id.btnPark);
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

        btnPark.setOnClickListener(v -> onParkPressed());
        findViewById(R.id.btnGo).setOnClickListener(v -> navigate());
        findViewById(R.id.btnMap).setOnClickListener(v -> showMap());
        findViewById(R.id.btnDist).setOnClickListener(v -> distance());
        btnClear.setOnClickListener(v -> confirm("¿Borrar el aparcamiento guardado?", "Borrar", () -> {
            store.clearSpot();
            msg("Aparcamiento borrado.", false);
            render();
        }));
        btnCar.setOnClickListener(v -> chooseCar());
        btnPerms.setOnClickListener(v -> nextSetupStep(true));
        btnBattery.setOnClickListener(v -> askBattery());
        btnAutostart.setOnClickListener(v -> openAutostart());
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
        if (i != null && ACTION_PARK.equals(i.getAction())) {
            i.setAction(null);
            startPark();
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
        btnPark.setEnabled(false);
        btnPark.setText("Buscando GPS…");
        msg("", false);
        Fixer.get(this, 40_000,
                acc -> btnPark.setText("Afinando… " + Math.round(acc) + " m"),
                loc -> {
            busy = false;
            btnPark.setEnabled(true);
            btnPark.setText("He aparcado aquí");
            if (loc == null) {
                msg("No he podido obtener la ubicación. Comprueba que la ubicación del móvil está activada e inténtalo otra vez.", true);
                return;
            }
            store.saveSpot(loc, false);
            etNote.setText("");
            if (loc.getAccuracy() > 20) {
                msg("Guardado, pero con poca precisión (" + Math.round(loc.getAccuracy()) + " m). Si estás a cubierto, sal a cielo abierto y vuelve a pulsar.", true);
            } else {
                msg("¡Guardado con " + Math.round(loc.getAccuracy()) + " m de precisión! Ya puedes irte tranquila.", false);
            }
            vibrate();
            tvDist.setVisibility(View.GONE);
            render();
        });
    }

    // ---------- Ir al coche ----------

    private String ll() { return store.lat() + "," + store.lng(); }

    private void navigate() {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + ll() + "&mode=w"));
        i.setPackage("com.google.android.apps.maps");
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            openUrl("https://www.google.com/maps/dir/?api=1&destination=" + ll() + "&travelmode=walking");
        }
    }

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

    private void distance() {
        if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, RQ_DIST);
            return;
        }
        tvDist.setVisibility(View.VISIBLE);
        tvDist.setText("Calculando…");
        Fixer.get(this, 20_000, loc -> {
            if (loc == null) {
                tvDist.setVisibility(View.GONE);
                msg("No he podido obtener tu ubicación.", true);
                return;
            }
            float[] r = new float[1];
            Location.distanceBetween(loc.getLatitude(), loc.getLongitude(), store.lat(), store.lng(), r);
            float m = r[0];
            String d = m < 1000 ? Math.round(m) + " m"
                    : String.format(ES, m < 10000 ? "%.1f km" : "%.0f km", m / 1000f);
            tvDist.setText("Estás a " + d);
        });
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
            case RQ_DIST:
                if (ok) distance();
                break;
            case RQ_BT_LIST:
                if (ok) chooseCar();
                else msg("Sin permiso de Bluetooth no puedo ver los dispositivos.", true);
                break;
            case RQ_SETUP:
                if (ok) nextSetupStep(true);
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
            tvWhen.setText(dia + " a las " + hora);
            tvMeta.setText((store.wasAuto() ? "Guardado automáticamente · " : "")
                    + "precisión aprox. " + Math.round(store.acc()) + " m");
            if (!etNote.hasFocus() && !etNote.getText().toString().equals(store.note())) {
                etNote.setText(store.note());
            }
        }

        ignoreSwitch = true;
        swAuto.setChecked(store.auto());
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
        boolean bat = ignoringBattery();
        line(sb, "Sin ahorro de batería", bat);
        tvPerms.setText(sb.toString().trim());
        btnPerms.setVisibility(allOk ? View.GONE : View.VISIBLE);
        btnBattery.setVisibility(bat ? View.GONE : View.VISIBLE);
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
