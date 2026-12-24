package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Set;
import java.util.TreeSet;

/** Modo niños: Mi pantalla enseña solo las apps elegidas y para salir hace falta el PIN. */
final class Ninos {
    private Ninos() {}

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("ninos", Context.MODE_PRIVATE); }

    /** Sin PIN no hay modo niños: no habría forma segura de salir. */
    static boolean activo(Context c) { return prefs(c).getBoolean("activo", false) && Pin.activo(c); }

    static void poner(Context c, boolean si) { prefs(c).edit().putBoolean("activo", si).apply(); }

    static Set<String> apps(Context c) { return new TreeSet<>(prefs(c).getStringSet("apps", new TreeSet<>())); }

    static void elegir(Context c, Set<String> apps) { prefs(c).edit().putStringSet("apps", new TreeSet<>(apps)).apply(); }
}
