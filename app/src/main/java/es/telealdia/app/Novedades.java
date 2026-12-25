package es.telealdia.app;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.widget.TextView;

/** Lo que trae la versión nueva, una sola vez después de actualizar. */
final class Novedades {
    private Novedades() {}

    /** Sube uno cada vez que se cambia la lista. */
    private static final int EDICION = 1;
    private static final String[] LISTA = {
            "Ventanas, letra y Mi pantalla renovadas.",
            "Nueva fila con lo último que abriste.",
            "Tiempo de uso para los niños: Mi pantalla, La familia, Modo niños.",
            "De 22:00 a 7:00 los avisos salen sin sonido.",
            "Cuatro relojes para el salvapantallas, en Diseño.",
            "Una copia de tus ajustes cada semana, dentro de la tele."};

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("novedades", Context.MODE_PRIVATE); }

    /** En una instalación nueva no hay nada que contar: todo es nuevo. */
    static boolean pendientes(Context c) {
        if (prefs(c).getInt("vista", 0) >= EDICION) return false;
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            if (p.firstInstallTime != p.lastUpdateTime) return true;
        } catch (PackageManager.NameNotFoundException e) { /* no puede pasar */ }
        vistas(c);
        return false;
    }

    private static void vistas(Context c) { prefs(c).edit().putInt("vista", EDICION).apply(); }

    static void mostrar(Activity a) {
        vistas(a);
        StringBuilder s = new StringBuilder();
        for (String t : LISTA) s.append(s.length() > 0 ? "\n" : "").append("•  ").append(Idioma.t(t));
        TextView v = new TextView(a);
        v.setText(s);
        v.setTextSize(17);
        v.setTextColor(Estilo.TEXTO);
        v.setLineSpacing(Estilo.dp(a, 6), 1);
        v.setPadding(Estilo.dp(a, 26), Estilo.dp(a, 10), Estilo.dp(a, 26), Estilo.dp(a, 10));
        android.app.AlertDialog d = new Dialogo(a).setTitle("Qué hay de nuevo").setView(v).setPositiveButton("Vale", null).create();
        d.getWindow().setLayout(Estilo.dp(a, 600), -2);
        d.show();
    }
}
