package com.amingueza.mamaestabien;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.Toast;

/** Botón rojo «Necesito ayuda»: llama directamente al número configurado. */
final class Help {
    static final int RQ_CALL = 50;

    static void call(Activity a) {
        String num = new Cfg(a).helpPhone().replaceAll("[^0-9+]", "");
        if (num.isEmpty()) {
            Toast.makeText(a, "Falta el teléfono para pedir ayuda (en los ajustes).", Toast.LENGTH_LONG).show();
            return;
        }
        Uri tel = Uri.parse("tel:" + num);
        if (a.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            try {
                a.startActivity(new Intent(Intent.ACTION_CALL, tel));
                return;
            } catch (Exception ignored) { }
        }
        // Sin permiso de llamadas: abre el teclado con el número ya puesto
        try { a.startActivity(new Intent(Intent.ACTION_DIAL, tel)); } catch (Exception ignored) { }
    }
}
