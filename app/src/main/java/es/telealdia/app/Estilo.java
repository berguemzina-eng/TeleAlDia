package es.telealdia.app;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;

/** Colores y formas comunes a las dos pantallas. */
final class Estilo {
    private Estilo() {}

    static final int FONDO = 0xFF0D191E, PANEL = 0xFF15262D, FILA = 0xFF1B313A, FOCO = 0xFF2B4D5A;
    static final int TEXTO = 0xFFEAF2F3, SUAVE = 0xFF9DB3BA, ACENTO = 0xFFF2B544;
    static final int VERDE = 0xFF7FD6A0, ROJO = 0xFFFF9A8A;

    static int dp(Context c, int n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

    static StateListDrawable fondo(Context c, int normal, int foco, int borde) {
        StateListDrawable s = new StateListDrawable();
        int[][] estados = {{android.R.attr.state_focused}, {android.R.attr.state_pressed}, {}};
        for (int i = 0; i < 3; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(c, 8));
            g.setColor(i < 2 ? foco : normal);
            if (i < 2) g.setStroke(dp(c, 3), borde);
            s.addState(estados[i], g);
        }
        return s;
    }
}
