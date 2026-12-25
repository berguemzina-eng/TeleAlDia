package es.telealdia.app;

import android.content.Context;
import android.content.Intent;

/** La app Mi Cámara: dónde se descarga y cómo se abre. De los avisos de movimiento se encarga ella. */
final class Camara {
    static final String PAQUETE = "com.berguemzina.micamara", NOMBRE = "Mi Cámara";
    static final String VERSION = "https://raw.githubusercontent.com/berguemzina-eng/MiCamara-App/main/";

    private Camara() {}

    /** También si su icono está oculto: el botón lo sustituye. Null si no está en la tele. */
    static Apps.Ficha app(Context c) {
        Apps.Ficha f = Apps.buscar(c, PAQUETE);
        if (f != null) return f;
        Intent i = c.getPackageManager().getLeanbackLaunchIntentForPackage(PAQUETE);
        if (i == null) return null;
        f = new Apps.Ficha();
        f.paquete = PAQUETE;
        f.nombre = NOMBRE;
        f.abrir = i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        f.protegida = Pin.protegidas(c).contains(PAQUETE);
        return f;
    }
}
