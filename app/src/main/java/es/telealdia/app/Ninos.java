package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.PowerManager;
import android.widget.Toast;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.TreeSet;

/**
 * Modo niños: Mi pantalla enseña solo las apps elegidas y para salir hace falta el PIN.
 * Con un tiempo al día, al acabarse se tapa la tele hasta que alguien escriba el PIN.
 */
final class Ninos {
    private Ninos() {}

    static final int[] TIEMPOS = {0, 30, 60, 90, 120, 180};
    private static final long MINUTO = 60000, CASI = 5 * MINUTO;

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("ninos", Context.MODE_PRIVATE); }

    /** Sin PIN no hay modo niños: no habría forma segura de salir. */
    static boolean activo(Context c) { return prefs(c).getBoolean("activo", false) && Pin.activo(c); }

    static void poner(Context c, boolean si) {
        prefs(c).edit().putBoolean("activo", si).apply();
        latir(c);
    }

    static Set<String> apps(Context c) { return new TreeSet<>(prefs(c).getStringSet("apps", new TreeSet<>())); }

    static void elegir(Context c, Set<String> apps) { prefs(c).edit().putStringSet("apps", new TreeSet<>(apps)).apply(); }

    // ---------- Tiempo al día ----------

    /** Minutos al día; 0, sin límite. */
    static int limite(Context c) { return Math.max(0, prefs(c).getInt("limite", 0)); }

    /** Cambiarlo empieza a contar de nuevo. */
    static void limitar(Context c, int minutos) {
        prefs(c).edit().putInt("limite", minutos).remove("usado").remove("extra").remove("avisado").remove("latido").apply();
        latir(c);
    }

    static void masTiempo(Context c, int minutos) {
        long u = usado(c), x = extra(c);
        long base = Math.max(u, limite(c) * MINUTO + x);
        prefs(c).edit().putString("dia", diaQueVale(c)).putLong("usado", u).putLong("extra", base + minutos * MINUTO - limite(c) * MINUTO).remove("avisado").apply();
        latir(c);
    }

    /** El día de los niños empieza a las 5: trasnochar no regala tiempo. */
    private static String dia() { return LocalDateTime.now().minusHours(5).toLocalDate().toString(); }

    /** Recién enchufada, la tele puede creer que es otro año: un día anterior al apuntado no empieza de cero. */
    private static boolean esHoy(Context c) { return dia().compareTo(prefs(c).getString("dia", "")) <= 0; }

    private static String diaQueVale(Context c) { return esHoy(c) ? prefs(c).getString("dia", "") : dia(); }

    private static long usado(Context c) { return esHoy(c) ? prefs(c).getLong("usado", 0) : 0; }

    private static long extra(Context c) { return esHoy(c) ? prefs(c).getLong("extra", 0) : 0; }

    private static boolean cuenta(Context c) { return limite(c) > 0 && activo(c); }

    /** Lo que queda hoy, o -1 si no hay límite. */
    static long queda(Context c) { return cuenta(c) ? Math.max(0, limite(c) * MINUTO + extra(c) - usado(c)) : -1; }

    static boolean agotado(Context c) { return queda(c) == 0; }

    /** Lo gastado entre dos latidos. Un hueco largo es tiempo apagada o un cambio de hora: no cuenta. */
    static long gastado(long antes, long ahora) {
        long d = ahora - antes;
        return antes > 0 && d > 0 && d <= MINUTO + MINUTO / 2 ? d : 0;
    }

    /** Una vez por minuto con la pantalla encendida: suma, avisa cuando queda poco y tapa al acabar. */
    static synchronized void latir(Context c) {
        if (!cuenta(c)) {
            if (prefs(c).contains("latido")) prefs(c).edit().remove("latido").apply();
            Timbre.poner(c, 13, Long.MAX_VALUE);
            return;
        }
        boolean encendida = c.getSystemService(PowerManager.class).isInteractive();
        long ahora = System.currentTimeMillis(), u = usado(c), x = extra(c);
        if (u < limite(c) * MINUTO + x) u += gastado(prefs(c).getLong("latido", 0), ahora);
        SharedPreferences.Editor e = prefs(c).edit();
        if (!esHoy(c)) e.remove("avisado");
        e.putString("dia", diaQueVale(c)).putLong("usado", u).putLong("extra", x).putLong("latido", encendida ? ahora : 0).commit();
        long queda = queda(c);
        if (encendida && queda == 0) Fin.mostrar(c);
        else if (encendida && queda <= CASI && limite(c) * MINUTO + x > CASI && !prefs(c).getBoolean("avisado", false)) {
            prefs(c).edit().putBoolean("avisado", true).apply();
            Idioma.envolver(c);
            Idioma.aviso(c, "Quedan 5 minutos.", Toast.LENGTH_LONG);
        }
        // Al acabarse se mira más a menudo, por si abren otra app con un botón del mando.
        Timbre.poner(c, 13, ahora + (queda == 0 ? 15000 : Math.min(MINUTO, queda + 500)));
    }
}
