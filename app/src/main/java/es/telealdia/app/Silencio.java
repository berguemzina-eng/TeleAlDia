package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Calendar;
import java.util.Locale;

/** Horas en las que los avisos salen sin pitido. El temporizador de cocina sí suena: se acaba de poner a propósito. */
final class Silencio {
    private Silencio() {}

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("silencio", Context.MODE_PRIVATE); }

    static boolean activo(Context c) { return prefs(c).getBoolean("activo", true); }

    static int desde(Context c) { return Math.min(23, prefs(c).getInt("desde", 22)); }

    static int hasta(Context c) { return Math.min(23, prefs(c).getInt("hasta", 7)); }

    static void poner(Context c, boolean si, int desde, int hasta) {
        prefs(c).edit().putBoolean("activo", si).putInt("desde", desde).putInt("hasta", hasta).apply();
    }

    static boolean ahora(Context c) { return activo(c) && en(Calendar.getInstance().get(Calendar.HOUR_OF_DAY), desde(c), hasta(c)); }

    /** ¿Está la hora entre las dos, aunque pasen por medianoche? */
    static boolean en(int hora, int desde, int hasta) {
        return desde <= hasta ? hora >= desde && hora < hasta : hora >= desde || hora < hasta;
    }

    static String texto(Context c) { return String.format(Locale.ROOT, "%02d:00 – %02d:00", desde(c), hasta(c)); }
}
