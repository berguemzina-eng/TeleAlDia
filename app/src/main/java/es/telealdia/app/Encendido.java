package es.telealdia.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;

/**
 * Vuelve a Mi pantalla cuando la tele se apaga o se enciende, si el usuario lo activó.
 * Desde Android 10 una app en segundo plano solo puede abrirse con el permiso «Mostrar sobre otras apps».
 * No se usa para dibujar nada encima de otras apps.
 */
final class Encendido {
    private Encendido() {}

    static boolean pedido(Context c) { return Escritorio.prefs(c).getBoolean("alEncender", false); }

    static void pedir(Context c, boolean si) { Escritorio.prefs(c).edit().putBoolean("alEncender", si).apply(); }

    static boolean permitido(Context c) { return Settings.canDrawOverlays(c); }

    static void vigilar(final Context c) {
        final Handler h = new Handler(Looper.getMainLooper());
        final Runnable ir = () -> ir(c);
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        c.registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) {
                h.removeCallbacks(ir);
                // Al apagar, para que ya esté lista. Al encender, por si la tele abre otra cosa.
                h.postDelayed(ir, Intent.ACTION_SCREEN_ON.equals(i.getAction()) ? 700 : 0);
            }
        }, f);
        // Arranque desde cero: la tele puede abrir la última entrada justo después de la pantalla de inicio.
        if (SystemClock.elapsedRealtime() < 2 * 60000) h.postDelayed(ir, 5000);
    }

    private static void ir(Context c) {
        if (!pedido(c) || !permitido(c)) return;
        try {
            c.startActivity(new Intent(c, Escritorio.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) { /* la tele no lo deja: se queda como estaba */ }
    }
}
