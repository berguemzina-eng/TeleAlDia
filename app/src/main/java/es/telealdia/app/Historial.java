package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Guarda la última búsqueda, para enseñarla al abrir la app. */
final class Historial {
    static final long SEMANA = 7L * 24 * 3600 * 1000;
    private final Context c;
    private final SharedPreferences prefs;

    Historial(Context c) {
        this.c = c;
        prefs = c.getSharedPreferences("historial", Context.MODE_PRIVATE);
    }

    long fecha() { return prefs.getLong("fecha", 0); }

    /** Nunca se ha buscado, hace más de una semana, o el reloj de la tele cambió. */
    boolean caducado() {
        long pasado = System.currentTimeMillis() - fecha();
        return pasado > SEMANA || pasado < 0;
    }

    void guardar(List<Hallazgo> lista, long fecha) {
        JSONArray a = new JSONArray();
        try {
            for (Hallazgo h : lista) {
                JSONArray enlaces = new JSONArray();
                for (String e : h.enlaces) enlaces.put(e);
                a.put(new JSONObject().put("nombre", h.nombre).put("paquete", h.paquete)
                        .put("actual", h.versionActual).put("codigo", h.codigoActual).put("nueva", h.versionNueva)
                        .put("repo", h.repo).put("porFecha", h.porFecha).put("enlaces", enlaces)
                        .put("marca", h.marca).put("estado", h.estado.name()).put("nota", h.nota));
            }
        } catch (JSONException e) { return; }
        prefs.edit().putString("lista", a.toString()).putLong("fecha", fecha).apply();
    }

    /** La última búsqueda, corregida con lo que haya cambiado desde entonces. Null si no hay. */
    List<Hallazgo> cargar() {
        String t = prefs.getString("lista", null);
        if (t == null) return null;
        List<Hallazgo> lista = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(t);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Hallazgo h = new Hallazgo();
                h.nombre = o.getString("nombre");
                h.paquete = o.has("paquete") ? o.getString("paquete") : null;
                h.versionActual = o.has("actual") ? o.getString("actual") : null;
                h.codigoActual = o.getLong("codigo");
                h.versionNueva = o.has("nueva") ? o.getString("nueva") : null;
                h.repo = o.has("repo") ? o.getString("repo") : null;
                h.porFecha = o.getBoolean("porFecha");
                JSONArray enlaces = o.getJSONArray("enlaces");
                for (int k = 0; k < enlaces.length(); k++) h.enlaces.add(enlaces.getString(k));
                h.marca = o.has("marca") ? o.getString("marca") : null;
                h.estado = Hallazgo.Estado.valueOf(o.getString("estado"));
                h.nota = o.getString("nota");
                if (vigente(h)) lista.add(h);
            }
        } catch (JSONException | IllegalArgumentException e) { return null; }
        return lista;
    }

    private boolean vigente(Hallazgo h) {
        if (h.paquete == null) return true;
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(h.paquete, 0);
            if (h.versionActual == null || p.lastUpdateTime > fecha()) {
                // Se instaló o actualizó por otro lado después de buscar.
                h.versionActual = p.versionName == null ? "?" : p.versionName;
                h.codigoActual = Buscador.codigo(p);
                if (h.instalable()) { h.estado = Hallazgo.Estado.AL_DIA; h.nota = ""; }
            }
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return h.versionActual == null;   // desinstalada: ya no se enseña
        }
    }

    static int porActualizar(List<Hallazgo> lista) {
        int n = 0;
        if (lista != null) for (Hallazgo h : lista) if (h.estado == Hallazgo.Estado.ACTUALIZAR) n++;
        return n;
    }

    /** Si no se pudo comprobar nada (sin internet), no se tira la búsqueda anterior. */
    static boolean util(List<Hallazgo> lista) {
        for (Hallazgo h : lista)
            if (h.estado != Hallazgo.Estado.ERROR && h.estado != Hallazgo.Estado.PLAY) return true;
        return false;
    }
}
