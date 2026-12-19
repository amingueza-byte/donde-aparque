package com.amingueza.dondeaparque;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Se entera de que el móvil se ha desconectado de un Bluetooth. Si es el coche, guarda la ubicación. */
public class BtReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (!BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(intent.getAction())) return;
        Store s = new Store(ctx);
        String car = s.carAddr();
        if (!s.auto() || car == null) return;

        BluetoothDevice d = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        String addr = null;
        try { if (d != null) addr = d.getAddress(); } catch (SecurityException ignored) { }
        if (addr == null || !car.equalsIgnoreCase(addr)) return;

        try {
            ctx.startForegroundService(new Intent(ctx, ParkService.class));
        } catch (Exception e) {
            // Android no deja arrancar el servicio ahora: al menos avisamos
            Notif.askToPark(ctx);
        }
    }
}
