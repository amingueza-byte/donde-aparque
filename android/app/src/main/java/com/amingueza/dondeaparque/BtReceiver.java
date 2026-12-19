package com.amingueza.dondeaparque;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Se entera de las conexiones y desconexiones de Bluetooth.
 * Desconexión del coche → guarda la ubicación. Conexión del coche → has vuelto: borra el aparcamiento.
 */
public class BtReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        String action = intent.getAction();
        boolean disconnected = BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action);
        boolean connected = BluetoothDevice.ACTION_ACL_CONNECTED.equals(action);
        if (!disconnected && !connected) return;

        Store s = new Store(ctx);
        String car = s.carAddr();
        BluetoothDevice d = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        String addr = null, name = null;
        try { if (d != null) { addr = d.getAddress(); name = d.getName(); } } catch (SecurityException ignored) { }
        String who = name != null ? name : addr != null ? addr : "dispositivo desconocido";
        boolean isCar = addr != null && car != null && car.equalsIgnoreCase(addr);
        if (!s.auto() || car == null) {
            s.addLog((connected ? "Conectado " : "Desconectado ") + who + " (guardado automático desactivado)");
            return;
        }
        if (!isCar) {
            if (disconnected) s.addLog("Desconectado " + who + " (no es el coche elegido)");
            return;
        }
        s.addLog((connected ? "Coche conectado" : "Coche desconectado") + ": " + who);

        if (connected) {
            // Vuelves al coche. Si el aparcamiento tiene más de 2 minutos (no es un corte breve), se borra.
            if (s.autoClear() && s.hasSpot() && System.currentTimeMillis() - s.time() > 2 * 60_000L) {
                s.clearSpot();
            }
            return;
        }

        try {
            ctx.startForegroundService(new Intent(ctx, ParkService.class));
        } catch (Exception e) {
            // Android no deja arrancar el servicio ahora: al menos avisamos
            s.addLog("Android no dejó buscar la ubicación: " + e.getClass().getSimpleName());
            Notif.askToPark(ctx);
        }
    }
}
