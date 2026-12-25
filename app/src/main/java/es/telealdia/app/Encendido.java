package es.telealdia.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Hace que Mi pantalla sea lo que se ve al encender la tele, si el usuario lo activó.
 * Algunas teles abren su app de canales unos segundos después de encenderse, encima de la pantalla de inicio:
 * durante el primer minuto y medio, si algo tapa Mi pantalla sin que el usuario lo haya abierto desde ella, se vuelve.
 * Desde Android 10 hace falta el permiso «Mostrar sobre otras apps». No se dibuja nada encima de otras apps.
 */
final class Encendido {
    private Encendido() {}

    private static final int VENTANA = 90000, VUELTAS = 4;
    private static final int[] INTENTOS = {300, 2000, 5000, 9000, 15000};
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static Context app;
    private static long ventanaHasta;
    private static int vueltas;
    /** Queda por abrir la app elegida para el encendido. */
    private static boolean porAbrir;
    private static final int CALMA = 5000;
    private static final Runnable ABRIR = Encendido::abrirElegida;

    /** Lo cuenta Escritorio: si está a la vista y si lo último que se abrió fue desde ella. */
    static boolean visible, elegido;

    static boolean pedido(Context c) { return Escritorio.prefs(c).getBoolean("alEncender", false); }

    static void pedir(Context c, boolean si) { Escritorio.prefs(c).edit().putBoolean("alEncender", si).apply(); }

    static boolean permitido(Context c) { return Settings.canDrawOverlays(c); }

    static void vigilar(Context c) {
        if (app != null) return;
        app = c;
        long arrancada = SystemClock.elapsedRealtime() / 1000;
        apuntar("La app arranca (tele encendida hace " + (arrancada < 600 ? arrancada + " s" : arrancada / 60 + " min") + ")");
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        c.registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) {
                if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) { apuntar("Pantalla encendida"); empezar(); Ninos.latir(app); recordar(); return; }
                apuntar("Pantalla apagada");
                Ninos.latir(app);
                parar();
                ir("al apagar");
            }
        }, f);
        if (arrancada < 300) empezar();
        Mando.arrancar(c);
        Timbre.programar(c);
        recordar();
    }

    /** Aviso de arranque de Android. */
    static void arranque(Context c) {
        vigilar(c);
        apuntar("Android avisa: arranque completo");
        if (SystemClock.elapsedRealtime() > ventanaHasta) empezar();
    }

    /** Lo que tocaba con la tele apagada sale al encenderla, cuando ya se ve la pantalla. */
    private static void recordar() {
        new Handler(Looper.getMainLooper()).postDelayed(() -> Timbre.revisar(app), 12000);
        // La copia semanal, cuando la tele ya está tranquila.
        new Handler(Looper.getMainLooper()).postDelayed(() -> new Thread(() -> Copia.automatica(app)).start(), 90000);
    }

    private static void parar() {
        H.removeCallbacksAndMessages(null);
        ventanaHasta = 0;
        elegido = porAbrir = false;
    }

    private static void empezar() {
        parar();
        vueltas = 0;
        ventanaHasta = SystemClock.elapsedRealtime() + VENTANA;
        for (int t : INTENTOS) H.postDelayed(() -> { if (!visible && !elegido) ir("intento"); }, t);
        porAbrir = Aperturas.alEncender(app) != null;
        planear();
    }

    /** Se espera a que Mi pantalla lleve un rato a la vista: si la app de canales la tapa, se empieza de nuevo. */
    private static void planear() {
        H.removeCallbacks(ABRIR);
        if (porAbrir && visible && !elegido) H.postDelayed(ABRIR, CALMA);
    }

    private static void abrirElegida() {
        if (!porAbrir || !visible || elegido) return;
        if (SystemClock.elapsedRealtime() >= ventanaHasta) { porAbrir = false; return; }
        // Con una felicitación, un recordatorio o una ventana delante, se espera.
        if (!Escritorio.despejada()) { H.postDelayed(ABRIR, 3000); return; }
        Apps.Ficha f = Apps.buscar(app, Aperturas.alEncender(app));
        if (f == null || Apps.cerrada(app, f)) { porAbrir = false; return; }
        apuntar("Se va a abrir la app elegida");
        Aviso.contar(app, f, false);
    }

    /** Alguien usa ya el mando, o la app ya se abrió o se rechazó: no hay nada más que abrir. */
    static void yaNoAbrir() {
        porAbrir = false;
        H.removeCallbacks(ABRIR);
    }

    static void seVe() {
        visible = true;
        if (elegido || SystemClock.elapsedRealtime() < ventanaHasta) apuntar("Mi pantalla a la vista");
        // Si el usuario volvió con Inicio después de abrir algo, ya manda él.
        if (elegido) parar();
        planear();
    }

    static void seTapa() {
        visible = false;
        H.removeCallbacks(ABRIR);
        if (SystemClock.elapsedRealtime() >= ventanaHasta) return;
        apuntar(elegido ? "Abres algo desde Mi pantalla" : "Algo tapa Mi pantalla");
        if (!elegido && vueltas++ < VUELTAS) H.postDelayed(() -> { if (!visible && !elegido) ir("vuelta"); }, 250);
    }

    private static void ir(String motivo) {
        if (app == null || !pedido(app)) return;
        if (!permitido(app)) { apuntar("Falta el permiso"); return; }
        try {
            app.startActivity(new Intent(app, Escritorio.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            apuntar("Se pide Mi pantalla (" + motivo + ")");
        } catch (RuntimeException e) { apuntar("No se pudo: " + e.getClass().getSimpleName()); }
    }

    // ---------- Registro ----------

    private static SharedPreferences diario() { return app.getSharedPreferences("encendido", Context.MODE_PRIVATE); }

    private static void apuntar(String t) {
        if (app == null) return;
        String todo = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date()) + "  " + t + "\n" + diario().getString("diario", "");
        int fin = -1;
        for (int i = 0; i < 40 && (fin = todo.indexOf('\n', fin + 1)) >= 0; i++) { /* se guardan las 40 últimas líneas */ }
        diario().edit().putString("diario", fin >= 0 ? todo.substring(0, fin + 1) : todo).apply();
    }

    static String registro() { return app == null ? "" : diario().getString("diario", ""); }
}
