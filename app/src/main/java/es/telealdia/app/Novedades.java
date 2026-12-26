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
    private static final int EDICION = 4;
    /** Las últimas son de la edición de ahora; quien ya vio la anterior solo lee esas. */
    private static final int ULTIMAS = 1;
    private static final String[] LISTA = {
            "Limpiar: mira qué ocupa y gasta cada app, y bórrala, ciérrala o desactívala sin salir de aquí.",
            "La primera vez, pulsa «Activar la limpieza» y sigue los pasos.",
            "Elige en una sola lista lo que se ve en Mi pantalla: Mi pantalla, Lo que se ve.",
            "Ahora también puedes borrar las apps que vinieron con la tele, y recuperarlas si te hacen falta."};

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
        int desde = prefs(a).getInt("vista", 0) == EDICION - 1 ? LISTA.length - ULTIMAS : 0;
        vistas(a);
        StringBuilder s = new StringBuilder();
        for (int i = desde; i < LISTA.length; i++) s.append(s.length() > 0 ? "\n" : "").append("•  ").append(Idioma.t(LISTA[i]));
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
