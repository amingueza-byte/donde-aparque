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
        if (!s.auto() || car == null) return;

        BluetoothDevice d = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        String addr = null;
        try { if (d != null) addr = d.getAddress(); } catch (SecurityException ignored) { }
        if (addr == null || !car.equalsIgnoreCase(addr)) return;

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
            Notif.askToPark(ctx);
        }
    }
}
