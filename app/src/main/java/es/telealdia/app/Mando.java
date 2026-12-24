package es.telealdia.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Abre las apps de la tele desde el navegador del móvil. Apagado hasta que el usuario lo activa. */
final class Mando {
    private Mando() {}

    private static final Map<String, byte[]> CARTELES = new ConcurrentHashMap<>();
    private static Web web;

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("mando", Context.MODE_PRIVATE); }

    static boolean activo(Context c) { return prefs(c).getBoolean("activo", false); }

    static synchronized void activar(Context c, boolean si) {
        SharedPreferences.Editor e = prefs(c).edit().putBoolean("activo", si);
        // Al apagarlo se tira la clave: los enlaces guardados en otros móviles dejan de valer.
        if (!si) e.remove("clave");
        e.apply();
        if (si) arrancar(c);
        else if (web != null) { web.cerrar(); web = null; }
    }

    static synchronized void arrancar(Context c) {
        final Context app = c.getApplicationContext();
        if (web != null || !activo(app)) return;
        String clave = prefs(app).getString("clave", null);
        if (clave == null) prefs(app).edit().putString("clave", clave = Web.clave(12)).apply();
        try { web = new Web(8098, clave, true, p -> atender(app, p)); }
        catch (IOException e) { web = null; }
    }

    /** El enlace para el móvil, o null si no hay red. */
    static synchronized String direccion(Context c) {
        arrancar(c);
        return web == null || Web.ip() == null ? null : web.direccion();
    }

    private static Web.Respuesta atender(Context c, Web.Peticion p) throws IOException {
        boolean leer = p.metodo.equals("GET"), hacer = p.metodo.equals("POST");
        if (leer && (p.ruta.isEmpty() || p.ruta.equals("/"))) return Web.pagina(c, "mando.html");
        if (leer && p.ruta.equals("/apps")) return apps(c);
        if (leer && p.ruta.equals("/cartel")) return cartel(c, p.datos.get("p"));
        if (hacer && p.ruta.equals("/abrir")) return abrir(c, p.datos.get("p"), p.datos.get("pin"));
        if (hacer && p.ruta.equals("/inicio"))
            return lanzar(c, new Intent(c, Escritorio.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        if (hacer && p.ruta.equals("/volumen")) {
            String d = p.datos.get("d");
            c.getSystemService(AudioManager.class).adjustStreamVolume(AudioManager.STREAM_MUSIC,
                    "1".equals(d) ? AudioManager.ADJUST_RAISE : "-1".equals(d) ? AudioManager.ADJUST_LOWER : AudioManager.ADJUST_TOGGLE_MUTE,
                    AudioManager.FLAG_SHOW_UI);
            return Web.Respuesta.texto("bien");
        }
        return Web.Respuesta.error("no");
    }

    private static Web.Respuesta apps(Context c) throws IOException {
        JSONArray a = new JSONArray();
        try {
            for (Apps.Ficha f : Apps.listar(c))
                a.put(new JSONObject().put("p", f.paquete).put("n", f.nombre).put("pin", f.protegida).put("f", f.favorita));
        } catch (JSONException e) { throw new IOException(e); }
        return Web.Respuesta.datos("application/json; charset=utf-8", a.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static Apps.Ficha buscar(Context c, String paquete) {
        List<Apps.Ficha> l = Apps.listar(c);
        for (Apps.Ficha f : l) if (f.paquete.equals(paquete)) return f;
        return null;
    }

    private static Web.Respuesta cartel(Context c, String paquete) {
        if (paquete == null) return Web.Respuesta.error("no");
        byte[] b = CARTELES.get(paquete);
        if (b == null) {
            Apps.Ficha f = buscar(c, paquete);
            if (f == null) return Web.Respuesta.error("no");
            b = Apps.png(c, f);
            if (CARTELES.size() > 60) CARTELES.clear();
            CARTELES.put(paquete, b);
        }
        return Web.Respuesta.datos("image/png", b);
    }

    private static Web.Respuesta abrir(Context c, String paquete, String pin) {
        Apps.Ficha f = buscar(c, paquete);
        if (f == null) return Web.Respuesta.error("no");
        if (f.protegida) {
            if (pin == null || pin.isEmpty()) return Web.Respuesta.error("pin");
            int r = Pin.probar(c, pin);
            if (r != Pin.BIEN) return Web.Respuesta.error(r == Pin.ESPERA ? "espera" : "mal");
        }
        return lanzar(c, f.abrir);
    }

    private static Web.Respuesta lanzar(Context c, Intent i) {
        // Android 10 solo deja abrir algo si Mi pantalla está a la vista o con el permiso de «Salir siempre al encender».
        if (!Encendido.visible && !MainActivity.visible && !Encendido.permitido(c)) return Web.Respuesta.error("permiso");
        try {
            Encendido.elegido = true;
            c.startActivity(i);
            return Web.Respuesta.texto("bien");
        } catch (RuntimeException e) { return Web.Respuesta.error("no"); }
    }
}
