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
    private static final Locale ESPANOL = "es".equals(SISTEMA.getLanguage()) ? SISTEMA : new Locale("es", "ES");
    // Con cifras 0-9, las que usa el resto de la tele.
    private static final Locale ARABE = Locale.forLanguageTag("ar-u-nu-latn");
    private static Traductor arabe;
    private static boolean activo;
    private static Locale usado;

    static String elegido(Context c) {
        return Estilo.prefs(c).getString("idioma", "ar".equals(SISTEMA.getLanguage()) ? "ar" : "es");
    }

    /** Se llama al crear cada pantalla: carga el idioma y devuelve un contexto con su dirección y sus fechas. */
    static Context envolver(Context c) {
        activo = "ar".equals(elegido(c));
        Locale l = activo ? ARABE : ESPANOL;
        usado = l;
        asegurar();
        float letra = Estilo.letraGrande(c) ? 1.18f : 1f;
        if (!activo && letra == 1f) return c;
        if (activo && arabe == null) {
            try (InputStreamReader r = new InputStreamReader(c.getAssets().open("ar.tsv"), StandardCharsets.UTF_8)) {
                arabe = new Traductor(r);
            } catch (IOException e) { activo = false; return c; }
        }
        Configuration k = new Configuration(c.getResources().getConfiguration());
        k.fontScale *= letra;
        k.setLocale(l);
        k.setLayoutDirection(l);
        return c.createConfigurationContext(k);
    }

    /** Android vuelve a poner el idioma de la tele cuando cambia algo del sistema; la fecha debe seguir en el elegido. */
    static void asegurar() {
        if (usado != null && !Locale.getDefault().equals(usado)) Locale.setDefault(usado);
    }

    /** Aplica a una pantalla la dirección del idioma. */
    static void orientar(View raiz) {
        raiz.setLayoutDirection(direccion());
        raiz.setTextDirection(activo ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);
    }

    /** Cifras con signos, que en árabe deben leerse igual, de izquierda a derecha. */
    static String cifras(String s) { return activo ? "\u2066" + s + "\u2069" : s; }

    static boolean derechaAIzquierda() { return activo; }

    static int direccion() { return activo ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR; }

    /** Un nombre que no hay que traducir, aunque vaya dentro de una frase. */
    static String literal(String s) { return Traductor.ABRE + String.valueOf(s) + Traductor.CIERRA; }

    static String t(String s) {
        if (s == null) return null;
        if (!activo || arabe == null) return s.replaceAll("[\u0001\u0002]", "");
        String r = arabe.traducir(s);
        if (BuildConfig.DEMO && r.equals(s) && s.matches("(?s).*[a-záéíóúñ]{3}.*")) Log.i("SinTraducir", s);
        return r;
    }

    static void aviso(Context c, String s, int cuanto) { Toast.makeText(c, t(s), cuanto).show(); }
}
