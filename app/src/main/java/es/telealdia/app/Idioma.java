package es.telealdia.app;

import android.content.Context;
import android.content.res.Configuration;
import android.util.Log;
import android.view.View;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Español o árabe, elegido en Diseño. Los textos del código están en español. */
final class Idioma {
    private Idioma() {}

    static final String[] CODIGOS = {"es", "ar"}, NOMBRES = {"Español", "العربية"};
    private static final Locale SISTEMA = Locale.getDefault();
    // Con cifras 0-9, las que usa el resto de la tele.
    private static final Locale ARABE = Locale.forLanguageTag("ar-u-nu-latn");
    private static Traductor arabe;
    private static boolean activo;

    static String elegido(Context c) {
        return Estilo.prefs(c).getString("idioma", "ar".equals(SISTEMA.getLanguage()) ? "ar" : "es");
    }

    /** Se llama al crear cada pantalla: carga el idioma y devuelve un contexto con su dirección y sus fechas. */
    static Context envolver(Context c) {
        activo = "ar".equals(elegido(c));
        Locale l = activo ? ARABE : SISTEMA;
        if (!Locale.getDefault().equals(l)) Locale.setDefault(l);
        if (!activo) return c;
        if (arabe == null) {
            try (InputStreamReader r = new InputStreamReader(c.getAssets().open("ar.tsv"), StandardCharsets.UTF_8)) {
                arabe = new Traductor(r);
            } catch (IOException e) { activo = false; return c; }
        }
        Configuration k = new Configuration(c.getResources().getConfiguration());
        k.setLocale(l);
        k.setLayoutDirection(l);
        return c.createConfigurationContext(k);
    }

    static boolean derechaAIzquierda() { return activo; }

    static int direccion() { return activo ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR; }

    static String t(String s) {
        if (!activo || arabe == null || s == null) return s;
        String r = arabe.traducir(s);
        if (BuildConfig.DEMO && r.equals(s) && s.matches("(?s).*[a-záéíóúñ]{3}.*")) Log.i("SinTraducir", s);
        return r;
    }

    static void aviso(Context c, String s, int cuanto) { Toast.makeText(c, t(s), cuanto).show(); }
}
