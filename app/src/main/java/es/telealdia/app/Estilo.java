package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import java.io.File;
import java.util.Objects;

/** Colores y formas comunes. El tema elegido se carga al abrir cada pantalla. */
final class Estilo {
    private Estilo() {}

    static final String[] TEMAS = {"Noche", "Océano", "Bosque", "Granate", "Grafito"};
    /** Fondo, panel, fila, foco y acento de cada tema. */
    static final int[][] COLORES = {
            {0xFF0D191E, 0xFF15262D, 0xFF1B313A, 0xFF2B4D5A, 0xFFF2B544},
            {0xFF0A1322, 0xFF121F36, 0xFF1A2C4B, 0xFF2C4A7C, 0xFF74C6FF},
            {0xFF0D1712, 0xFF15241C, 0xFF1D3227, 0xFF305442, 0xFFB9E27C},
            {0xFF1A0E14, 0xFF27151E, 0xFF361D2A, 0xFF5B3147, 0xFFFFA48C},
            {0xFF0B0B0C, 0xFF171719, 0xFF232326, 0xFF414147, 0xFFFF9457},
    };
    static final int TEXTO = 0xFFEFF3F4, SUAVE = 0xFFA6B5BB, VERDE = 0xFF7FD6A0, ROJO = 0xFFFF9A8A;

    static int FONDO, PANEL, FILA, FOCO, ACENTO;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("diseno", Context.MODE_PRIVATE); }

    static int tema(Context c) { return Math.min(prefs(c).getInt("tema", 0), TEMAS.length - 1); }

    static File foto(Context c) { return new File(c.getFilesDir(), "foto.jpg"); }

    static int fondoElegido(Context c) {
        int n = Math.min(prefs(c).getInt("fondo", 1), Fondos.NOMBRES.length - 1);
        return n == Fondos.FOTO && !foto(c).exists() ? 1 : n;
    }

    /** Un fondo con los colores del tema, o la foto. El velo oscurece la foto (0 a 255). */
    static Bitmap imagen(Context c, int tipo, int w, int h, int velo) {
        int[] t = COLORES[tema(c)];
        Bitmap b = tipo == Fondos.FOTO ? Fondos.foto(foto(c), t, w, h, velo) : null;
        return b != null ? b : Fondos.crear(tipo, t, w, h);
    }

    /** Resume el diseño elegido, para saber si cambió mientras una pantalla estaba detrás. */
    static int marca(Context c) { return Objects.hash(tema(c), fondoElegido(c), foto(c).lastModified()); }

    static void cargar(Context c) {
        int[] t = COLORES[tema(c)];
        FONDO = t[0];
        PANEL = t[1];
        FILA = t[2];
        FOCO = t[3];
        ACENTO = t[4];
    }

    static int dp(Context c, int n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable caja(Context c, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(c, 8));
        g.setColor(color);
        return g;
    }

    static StateListDrawable fondo(Context c, int normal, int foco, int borde) {
        StateListDrawable s = new StateListDrawable();
        int[][] estados = {{android.R.attr.state_focused}, {android.R.attr.state_pressed}, {}};
        for (int i = 0; i < 3; i++) {
            GradientDrawable g = caja(c, i < 2 ? foco : normal);
            if (i < 2) g.setStroke(dp(c, 3), borde);
            s.addState(estados[i], g);
        }
        return s;
    }
}
