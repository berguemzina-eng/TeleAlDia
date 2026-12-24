package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;

/** El wifi que se enseña a los invitados en un código QR. La clave la escribe el dueño y no sale de la tele. */
final class Invitados {
    private Invitados() {}

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("invitados", Context.MODE_PRIVATE); }

    static boolean hay(Context c) { return prefs(c).contains("red"); }

    static String red(Context c) { return prefs(c).getString("red", ""); }

    static String clave(Context c) { return prefs(c).getString("clave", ""); }

    static void quitar(Context c) { prefs(c).edit().clear().apply(); }

    /** Falso si no cabe en el código o la clave no puede ser de un wifi. */
    static boolean guardar(Context c, String red, String clave) {
        if (!vale(red, clave)) return false;
        prefs(c).edit().putString("red", red).putString("clave", clave).apply();
        return true;
    }

    static boolean vale(String red, String clave) {
        if (red == null || red.isEmpty() || clave == null || (!clave.isEmpty() && (clave.length() < 8 || clave.length() > 63))) return false;
        try { return Qr.crear(texto(red, clave)).length > 0; } catch (IllegalArgumentException e) { return false; }
    }

    /** El formato que entienden las cámaras de los móviles. */
    static String texto(String red, String clave) {
        return clave.isEmpty() ? "WIFI:T:nopass;S:" + escapar(red) + ";;"
                : "WIFI:T:WPA;S:" + escapar(red) + ";P:" + escapar(clave) + ";;";
    }

    private static String escapar(String s) { return s.replaceAll("([\\\\;,:\"])", "\\\\$1"); }
}
