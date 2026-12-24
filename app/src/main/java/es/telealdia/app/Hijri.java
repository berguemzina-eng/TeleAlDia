package es.telealdia.app;

import android.content.Context;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;

/** Fecha hijri del calendario Umm al-Qura, con un ajuste de uno o dos días para quien siga la luna de su país. */
final class Hijri {
    private Hijri() {}

    static final int NADA = 0, RAMADAN = 1, FITR = 2, ADHA = 3;
    private static final String[] ES = {"muharram", "safar", "rabi al-awwal", "rabi az-zani", "yumada al-ula", "yumada az-zania",
            "rayab", "shaaban", "ramadán", "shawwal", "du al-qaada", "du al-hiyya"};
    private static final String[] AR = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};

    static boolean visible(Context c) { return Estilo.prefs(c).getBoolean("hijri", true); }

    /** Días de más o de menos, entre -2 y 2. Se guarda sumando 2. */
    static int ajuste(Context c) { return Math.max(0, Math.min(4, Estilo.prefs(c).getInt("hijriDias", 2))) - 2; }

    static void ajustar(Context c, int dias) {
        Estilo.prefs(c).edit().putInt("hijriDias", Math.max(-2, Math.min(2, dias)) + 2).putBoolean("hijri", true).apply();
    }

    static int[] hoy(int ajuste) {
        HijrahDate d = HijrahDate.now().plus(ajuste, ChronoUnit.DAYS);
        return new int[] {d.get(ChronoField.DAY_OF_MONTH), d.get(ChronoField.MONTH_OF_YEAR), d.get(ChronoField.YEAR)};
    }

    static String texto(Context c) {
        int[] f = hoy(ajuste(c));
        return Idioma.derechaAIzquierda() ? f[0] + " " + AR[f[1] - 1] + " " + f[2] + " هـ"
                : f[0] + " de " + ES[f[1] - 1] + " de " + f[2];
    }

    static int ocasion(int dia, int mes) {
        if (mes == 9) return RAMADAN;
        if (mes == 10 && dia <= 3) return FITR;
        return mes == 12 && dia >= 10 && dia <= 13 ? ADHA : NADA;
    }

    /** La fiesta de hoy, o la que se está viendo de muestra durante unos minutos. */
    static int ocasion(Context c) {
        if (Estilo.prefs(c).getLong("muestraHasta", 0) > System.currentTimeMillis())
            return Estilo.prefs(c).getInt("muestra", NADA);
        if (!Estilo.prefs(c).getBoolean("fiestas", true)) return NADA;
        int[] f = hoy(ajuste(c));
        return ocasion(f[0], f[1]);
    }

    static String saludo(int ocasion) { return ocasion == RAMADAN ? "Ramadán karim" : "Feliz Eid"; }
}
