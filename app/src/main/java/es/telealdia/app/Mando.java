package es.telealdia.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
        if (leer && p.ruta.equals("/icono.png")) return icono(c);
        if (leer && p.ruta.equals("/app.json")) return Web.Respuesta.datos("application/manifest+json", ("{\"name\":\"Tele al Día\",\"short_name\":\"Tele\","
                + "\"start_url\":\"./\",\"display\":\"standalone\",\"background_color\":\"#0d191e\",\"theme_color\":\"#0d191e\","
                + "\"icons\":[{\"src\":\"icono.png\",\"sizes\":\"192x192\",\"type\":\"image/png\"}]}").getBytes(java.nio.charset.StandardCharsets.UTF_8));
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
        if (leer && p.ruta.equals("/datos")) return datos(c);
        if (hacer && p.ruta.equals("/escribir")) {
            p.formulario();
            return Teclado.escribir(p.datos.get("t"), p.datos.get("a")) ? Web.Respuesta.texto("bien") : Web.Respuesta.error("campo");
        }
        if (hacer && p.ruta.equals("/invitados")) {
            p.formulario();
            if (!Invitados.guardar(c, p.datos.get("r"), p.datos.get("p"))) return Web.Respuesta.error("wifi");
            Escritorio.refrescar();
            return Web.Respuesta.texto("bien");
        }
        if (hacer && p.ruta.equals("/cumple")) {
            File f = p.largo > 0 ? File.createTempFile("cumple", ".tmp", c.getCacheDir()) : null;
            try {
                if (f != null && !p.guardar(f, 10 << 20)) return Web.Respuesta.error("no");
                if (!Cumples.anadir(c, p.datos.get("n"), numero(p.datos.get("d")), numero(p.datos.get("m")), f)) return Web.Respuesta.error("no");
            } finally { if (f != null) f.delete(); }
            Escritorio.refrescar();
            return Web.Respuesta.texto("bien");
        }
        if (hacer && p.ruta.equals("/cuenta")) {
            Cuenta.poner(c, Cuenta.DORMIR.equals(p.datos.get("q")) ? Cuenta.DORMIR : Cuenta.COCINA, numero(p.datos.get("m")));
            Escritorio.refrescar();
            return Web.Respuesta.texto("bien");
        }
        if (hacer && p.ruta.equals("/enlace")) {
            String u = Enlaces.limpiar(p.datos.get("u"));
            if (u == null) return Web.Respuesta.error("enlace");
            if (p.datos.containsKey("g")) {
                if (!Enlaces.anadir(c, p.datos.get("n"), u)) return Web.Respuesta.error("lleno");
                Escritorio.refrescar();
                return Web.Respuesta.texto("bien");
            }
            Web.Respuesta no = Enlaces.protegido(c, u) ? pedirPin(c, p.datos.get("pin")) : null;
            return no != null ? no : lanzar(c, Enlaces.abrir(c, u));
        }
        if (hacer && p.ruta.equals("/mensaje")) {
            String t = p.datos.get("t");
            if (t == null || t.trim().isEmpty()) return Web.Respuesta.error("no");
            return Aviso.mostrar(c, "Mensaje", t.trim().substring(0, Math.min(200, t.trim().length()))) ? Web.Respuesta.texto("bien") : Web.Respuesta.error("permiso");
        }
        if (hacer && p.ruta.equals("/foto")) {
            File f = File.createTempFile("vistazo", ".tmp", c.getCacheDir());
            boolean puesta = false;
            try {
                if (!p.guardar(f, 15 << 20) || !Fotos.esImagen(f)) return Web.Respuesta.error("no");
                Web.Respuesta r = lanzar(c, Vistazo.abrir(c, f));
                puesta = r.estado.startsWith("200");
                return r;
            } finally { if (!puesta) f.delete(); }
        }
        if (hacer && p.ruta.equals("/movimiento")) return movimiento(c, p);
        if (hacer && p.ruta.equals("/nota")) {
            p.formulario();
            Escritorio.nota(c, p.datos.get("t"));
            Escritorio.refrescar();
            return Web.Respuesta.texto("bien");
        }
        if (hacer && p.ruta.equals("/cita")) {
            p.formulario();
            if (!Citas.anadir(c, p.datos.get("f"), p.datos.get("h"), p.datos.get("t"))) return Web.Respuesta.error("cita");
            Escritorio.refrescar();
            return Web.Respuesta.texto("bien");
        }
        if (hacer && p.ruta.equals("/apertura")) {
            Apps.Ficha f = Apps.buscar(c, p.datos.get("p"));
            if (f == null || Apps.cerrada(c, f)) return Web.Respuesta.error("no");
            return Aperturas.anadir(c, f.paquete, numero(p.datos.get("h")), numero(p.datos.get("m")), "1".equals(p.datos.get("d")))
                    ? Web.Respuesta.texto("bien") : Web.Respuesta.error("no");
        }
        if (hacer && p.ruta.equals("/recordatorio"))
            return Recordatorios.anadir(c, numero(p.datos.get("h")), numero(p.datos.get("m")), p.datos.get("t"), "1".equals(p.datos.get("d")))
                    ? Web.Respuesta.texto("bien") : Web.Respuesta.error("no");
        if (hacer && p.ruta.equals("/quitar")) {
            if (p.datos.containsKey("u")) Enlaces.quitar(c, p.datos.get("u"));
            else if (p.datos.containsKey("cumple")) Cumples.quitar(c, numero(p.datos.get("cumple")));
            else if (p.datos.containsKey("cita")) Citas.quitar(c, numero(p.datos.get("cita")));
            else if (p.datos.containsKey("apertura")) Aperturas.quitar(c, numero(p.datos.get("apertura")));
            else if (p.datos.containsKey("invitados")) Invitados.quitar(c);
            else Recordatorios.quitar(c, numero(p.datos.get("id")));
            Escritorio.refrescar();
            return Web.Respuesta.texto("bien");
        }
        return Web.Respuesta.error("no");
    }

    /** Lo envía la app Mi Cámara del móvil: la foto del movimiento, o nada para probar el enlace. */
    private static Web.Respuesta movimiento(Context c, Web.Peticion p) throws IOException {
        String n = p.datos.get("n");
        n = n == null ? "" : n.trim().substring(0, Math.min(40, n.trim().length()));
        if (p.datos.containsKey("prueba")) {
            Camara.enlazar(c);
            return Web.Respuesta.texto(!Camara.avisa(c) ? "apagados" : Camara.mostrar(c, "La cámara ya puede avisar aquí", null) ? "bien" : "permiso");
        }
        File f = File.createTempFile("movimiento", ".tmp", c.getFilesDir());
        try {
            if (!p.guardar(f, 5 << 20) || !Fotos.esImagen(f)) return Web.Respuesta.error("no");
            Camara.guardar(c, f);
        } finally { f.delete(); }
        Escritorio.refrescar();
        boolean sale = Camara.avisa(c) && Camara.encendida(c)
                && Camara.mostrar(c, n.isEmpty() ? "Movimiento en la cámara" : "Movimiento en " + Idioma.literal(n), Camara.foto(c));
        return Web.Respuesta.texto(sale ? "bien" : "guardado");
    }

    private static int numero(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return -1; }
    }

    private static Web.Respuesta datos(Context c) throws IOException {
        JSONArray e = new JSONArray(), r = new JSONArray(), k = new JSONArray(), t = new JSONArray(), a = new JSONArray();
        try {
            for (Enlaces.Enlace x : Enlaces.lista(c)) e.put(new JSONObject().put("n", x.nombre).put("u", x.url));
            for (Recordatorios.Nota x : Recordatorios.lista(c))
                r.put(new JSONObject().put("id", x.id).put("h", x.hhmm()).put("t", x.texto).put("d", x.diario));
            for (Cumples.Cumple x : Cumples.lista(c))
                k.put(new JSONObject().put("id", x.id).put("d", x.dia).put("m", x.mes).put("n", x.nombre));
            for (Citas.Cita x : Citas.lista(c))
                t.put(new JSONObject().put("id", x.id).put("c", Citas.cuando(x).replaceAll("[\u2066\u2069]", "")).put("t", x.texto));
            for (Aperturas.Apertura x : Aperturas.lista(c)) {
                Apps.Ficha f = Apps.buscar(c, x.paquete);
                a.put(new JSONObject().put("id", x.id).put("h", x.hhmm()).put("n", f == null ? x.paquete : f.nombre).put("d", x.diaria));
            }
            return Web.Respuesta.datos("application/json; charset=utf-8",
                    new JSONObject().put("camara", Camara.enlazada(c)).put("movimiento", Camara.ultima(c) == null ? "" : Camara.ultima(c)).put("citas", t).put("aperturas", a).put("nota", Escritorio.nota(c)).put("enlaces", e).put("recordatorios", r).put("cumples", k).put("invitados", Invitados.red(c))
                            .put("cocina", Cuenta.queda(c, Cuenta.COCINA)).put("dormir", Cuenta.queda(c, Cuenta.DORMIR)).toString().getBytes(StandardCharsets.UTF_8));
        } catch (JSONException x) { throw new IOException(x); }
    }

    /** Null si el PIN es bueno; si no, lo que hay que decirle al móvil. */
    private static Web.Respuesta pedirPin(Context c, String pin) {
        if (pin == null || pin.isEmpty()) return Web.Respuesta.error("pin");
        int r = Pin.probar(c, pin);
        return r == Pin.BIEN ? null : Web.Respuesta.error(r == Pin.ESPERA ? "espera" : "mal");
    }

    private static Web.Respuesta apps(Context c) throws IOException {
        JSONArray a = new JSONArray();
        try {
            for (Apps.Ficha f : Apps.listar(c))
                a.put(new JSONObject().put("p", f.paquete).put("n", f.nombre).put("pin", Apps.cerrada(c, f)).put("f", f.favorita));
        } catch (JSONException e) { throw new IOException(e); }
        return Web.Respuesta.datos("application/json; charset=utf-8", a.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static Web.Respuesta cartel(Context c, String paquete) {
        if (paquete == null) return Web.Respuesta.error("no");
        byte[] b = CARTELES.get(paquete);
        if (b == null) {
            Apps.Ficha f = Apps.buscar(c, paquete);
            if (f == null) return Web.Respuesta.error("no");
            b = Apps.png(c, f);
            if (CARTELES.size() > 60) CARTELES.clear();
            CARTELES.put(paquete, b);
        }
        return Web.Respuesta.datos("image/png", b);
    }

    /** El icono de la app, para el acceso en la pantalla de inicio del móvil. */
    private static Web.Respuesta icono(Context c) {
        android.graphics.drawable.Drawable d = c.getDrawable(R.mipmap.ic_launcher);
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(192, 192, android.graphics.Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, 192, 192);
        d.draw(new android.graphics.Canvas(b));
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o);
        return Web.Respuesta.datos("image/png", o.toByteArray());
    }

    private static Web.Respuesta abrir(Context c, String paquete, String pin) {
        Apps.Ficha f = Apps.buscar(c, paquete);
        if (f == null) return Web.Respuesta.error("no");
        Web.Respuesta no = Apps.cerrada(c, f) ? pedirPin(c, pin) : null;
        if (no != null) return no;
        Web.Respuesta r = lanzar(c, f.abrir);
        if (r.estado.startsWith("200")) Apps.abierta(c, f.paquete);
        return r;
    }

    /** Android 10 solo deja abrir algo si Mi pantalla está a la vista o con el permiso de «Salir siempre al encender». */
    static boolean sePuede(Context c) { return Encendido.visible || MainActivity.visible || Encendido.permitido(c); }

    private static Web.Respuesta lanzar(Context c, Intent i) {
        if (!sePuede(c)) return Web.Respuesta.error("permiso");
        try {
            Encendido.elegido = true;
            c.startActivity(i);
            return Web.Respuesta.texto("bien");
        } catch (RuntimeException e) { return Web.Respuesta.error("no"); }
    }
}
