package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** De dónde se actualiza cada app, y lo que la app recuerda entre usos. */
final class Fuentes {
    private final SharedPreferences prefs;

    Fuentes(Context c) { prefs = c.getSharedPreferences("fuentes", Context.MODE_PRIVATE); }

    /** Tus apps: se ofrecen aunque todavía no estén en la tele. */
    static Map<String, String> propias() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("com.ninas.alifba", "berguemzina-eng/Alf");
        m.put("com.cheikhiyya.tariqa", "berguemzina-eng/Cheikhiyya");
        return m;
    }

    /** Apps cuyo autor publica el APK en GitHub: paquete y repositorio. */
    static Map<String, String> catalogo() {
        Map<String, String> m = new LinkedHashMap<>();
        m.putAll(propias());
        m.put("com.spocky.projengmenu", "spocky/miproja1");
        m.put("org.jellyfin.androidtv", "jellyfin/jellyfin-androidtv");
        m.put("com.limelight", "moonlight-stream/moonlight-android");
        if (!BuildConfig.REPO.isEmpty()) m.put(BuildConfig.APPLICATION_ID, BuildConfig.REPO);
        return m;
    }

    Set<String> repos() { return new TreeSet<>(prefs.getStringSet("repos", new TreeSet<>())); }

    void anadir(String repo) { Set<String> s = repos(); s.add(repo); prefs.edit().putStringSet("repos", s).apply(); }

    void quitar(String repo) {
        Set<String> s = repos();
        s.remove(repo);
        prefs.edit().putStringSet("repos", s).remove("paquete:" + repo).apply();
    }

    String paqueteDe(String repo) { return prefs.getString("paquete:" + repo, null); }

    void recordarPaquete(String repo, String paquete) { prefs.edit().putString("paquete:" + repo, paquete).apply(); }

    /** Descargas que ya se comprobaron y no sirven en esta tele: no se bajan dos veces. */
    String descarte(String marca) { return prefs.getString(clave(marca), null); }

    void descartar(String marca, String motivo) { prefs.edit().putString(clave(marca), motivo).apply(); }

    // Con otro Android lo descartado podría servir, por eso la clave incluye la versión.
    private static String clave(String marca) { return "descarte:" + android.os.Build.VERSION.SDK_INT + ":" + marca; }
}
