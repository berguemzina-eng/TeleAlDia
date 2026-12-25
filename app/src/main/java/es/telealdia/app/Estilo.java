package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import java.io.File;
import java.util.Calendar;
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
    static final int VERDE = 0xFF7FD6A0, ROJO = 0xFFFF9A8A;

    static int FONDO, PANEL, FILA, FOCO, ACENTO, TEXTO, SUAVE;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("diseno", Context.MODE_PRIVATE); }

    /** Ramadán, Eid al-Fitr y Eid al-Adha. */
    private static final int[][] FIESTAS = {
            {0xFF120E2A, 0xFF1C1740, 0xFF292257, 0xFF463B8C, 0xFFF4C95D},
            {0xFF08211F, 0xFF0F302D, 0xFF17423E, 0xFF276B64, 0xFFFFD98A},
            {0xFF1F1410, 0xFF2F1F18, 0xFF412C21, 0xFF6B4833, 0xFFF3CF8E},
    };

    /** Tamaño de los iconos de Mi pantalla: 0 pequeño, 1 normal, 2 grande. */
    static int iconos(Context c) { return Math.max(0, Math.min(2, prefs(c).getInt("iconos", 1))); }

    static boolean letraGrande(Context c) { return prefs(c).getInt("letra", 0) == 1; }

    static int tema(Context c) { return Math.min(prefs(c).getInt("tema", 0), TEMAS.length - 1); }

    /** De 21:00 a 7:00 todo se oscurece, si no se ha quitado en Diseño. */
    static boolean noche(Context c) {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return prefs(c).getBoolean("noche", true) && (h >= 21 || h < 7);
    }

    /** Los colores del tema elegido; de noche, más oscuros. */
    static int[] colores(Context c) {
        int fiesta = Hijri.ocasion(c);
        int[] t = (fiesta != Hijri.NADA ? FIESTAS[fiesta - 1] : COLORES[tema(c)]).clone();
        if (noche(c)) {
            for (int i = 0; i < 4; i++) t[i] = atenuar(t[i], i == 3 ? .72f : i == 2 && fiesta != Hijri.NADA ? .8f : .52f);
            t[4] = atenuar(t[4], .82f);
        }
        return t;
    }

    private static int atenuar(int color, float k) {
        return Color.rgb(Math.round(Color.red(color) * k), Math.round(Color.green(color) * k), Math.round(Color.blue(color) * k));
    }

    /** Lo que se ve: en las fiestas, su dibujo, salvo que tengas puestas tus fotos. */
    static int fondoElegido(Context c) {
        int n = fondoGuardado(c), fiesta = Hijri.ocasion(c);
        return fiesta != Hijri.NADA && n != Fondos.FOTO ? Fondos.FOTO + fiesta : n;
    }

    static int fondoGuardado(Context c) {
        int n = Math.min(prefs(c).getInt("fondo", 1), Fondos.NOMBRES.length - 1);
        return n == Fondos.FOTO && !Fotos.hay(c) ? 1 : n;
    }

    /** Un fondo con los colores del tema, o la foto. El velo oscurece la foto (0 a 255). */
    static Bitmap imagen(Context c, int tipo, int w, int h, int velo) {
        return imagen(c, tipo, tipo == Fondos.FOTO ? Fotos.actual(c) : null, w, h, velo);
    }

    static Bitmap imagen(Context c, int tipo, File foto, int w, int h, int velo) {
        int[] t = colores(c);
        Bitmap b = tipo == Fondos.FOTO && foto != null ? Fondos.foto(foto, t, w, h, velo + (noche(c) ? 60 : 0)) : null;
        return b != null ? b : Fondos.crear(tipo, t, w, h);
    }

    /** Resume el diseño elegido, para saber si cambió mientras una pantalla estaba detrás. */
    static int marca(Context c) {
        return Objects.hash(tema(c), fondoElegido(c), noche(c), Idioma.elegido(c),
            letraGrande(c), Hijri.ocasion(c), Hijri.visible(c), Hijri.ajuste(c), Ninos.activo(c));
    }

    static void cargar(Context c) {
        int[] t = colores(c);
        boolean noche = noche(c);
        TEXTO = noche ? 0xFFCDD3D5 : 0xFFEFF3F4;
        SUAVE = noche ? 0xFF8C999E : 0xFFA6B5BB;
        FONDO = t[0];
        PANEL = t[1];
        FILA = t[2];
        FOCO = t[3];
        ACENTO = t[4];
    }

    private static Typeface normal, fuerte;

    /** La letra de la app. Si no se puede leer, la de Android. */
    static Typeface letra(Context c, boolean negrita) {
        if (normal == null) try {
            Typeface t = c.getResources().getFont(R.font.letra);
            fuerte = Typeface.create(t, Typeface.BOLD);
            normal = t;
        } catch (RuntimeException e) { normal = Typeface.DEFAULT; fuerte = Typeface.DEFAULT_BOLD; }
        return negrita ? fuerte : normal;
    }

    static Button boton(Context c, String texto) {
        Button v = new Button(c);
        v.setText(Idioma.t(texto));
        v.setAllCaps(false);
        v.setTextSize(18);
        v.setTextColor(TEXTO);
        v.setTypeface(letra(c, false));
        v.setStateListAnimator(null);
        v.setPadding(dp(c, 28), dp(c, 7), dp(c, 28), dp(c, 7));
        v.setBackground(fondo(c, FILA, FOCO, ACENTO));
        return v;
    }

    /** Lo elegido crece un poco y se levanta, sin tirones. */
    static void crecer(View v, boolean si, float cuanto) {
        float t = si ? cuanto : 1f;
        v.animate().scaleX(t).scaleY(t).translationZ(si ? dp(v.getContext(), 10) : 0).setDuration(si ? 170 : 130)
                .setInterpolator(new DecelerateInterpolator(1.8f)).start();
    }

    static int dp(Context c, int n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable caja(Context c, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(c, 11));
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
