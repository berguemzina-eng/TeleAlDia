package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.PowerManager;
import android.widget.Toast;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Abre una app a su hora o al encender la tele. Antes avisa con una cuenta atrás que se puede parar. */
final class Aperturas {
    private Aperturas() {}

    static final int MAXIMO = 10;
    /** Si la tele se enciende más tarde que esto, ya no se abre. */
    private static final long VALE = 10 * 60000;

    static final class Apertura {
        int id, hora, minuto;
        String paquete;
        boolean diaria;
        long cuando;

        String hhmm() { return String.format(Locale.ROOT, "%02d:%02d", hora, minuto); }
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("aperturas", Context.MODE_PRIVATE); }

    /** La app que se abre al encender, o null. */
    static String alEncender(Context c) { return prefs(c).getString("alEncender", null); }

    static void alEncender(Context c, String paquete) {
        if (paquete == null) prefs(c).edit().remove("alEncender").apply();
        else prefs(c).edit().putString("alEncender", paquete).apply();
    }

    static synchronized List<Apertura> lista(Context c) {
        List<Apertura> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("lista", "[]"));
            for (int i = 0; i < a.length() && i < MAXIMO; i++) {
                JSONObject o = a.getJSONObject(i);
                Apertura x = new Apertura();
                x.id = o.getInt("id");
                x.paquete = o.getString("p");
                x.hora = Math.max(0, Math.min(23, o.getInt("h")));
                x.minuto = Math.max(0, Math.min(59, o.getInt("m")));
                x.diaria = o.getBoolean("d");
                x.cuando = o.getLong("c");
                l.add(x);
            }
        } catch (JSONException e) { /* se empieza de cero */ }
        return l;
    }

    private static void guardar(Context c, List<Apertura> l) {
        JSONArray a = new JSONArray();
        try {
            for (Apertura x : l) a.put(new JSONObject().put("id", x.id).put("p", x.paquete).put("h", x.hora)
                    .put("m", x.minuto).put("d", x.diaria).put("c", x.cuando));
        } catch (JSONException e) { return; }
        prefs(c).edit().putString("lista", a.toString()).apply();
    }

    static synchronized boolean anadir(Context c, String paquete, int h, int m, boolean diaria) {
        List<Apertura> l = lista(c);
        if (l.size() >= MAXIMO || paquete == null || h < 0 || h > 23 || m < 0 || m > 59) return false;
        Apertura x = new Apertura();
        for (Apertura y : l) x.id = Math.max(x.id, y.id + 1);
        x.paquete = paquete;
        x.hora = h;
        x.minuto = m;
        x.diaria = diaria;
        x.cuando = Recordatorios.proxima(h, m, System.currentTimeMillis(), ZoneId.systemDefault());
        l.add(x);
        l.sort((p, q) -> p.hora * 60 + p.minuto - q.hora * 60 - q.minuto);
        guardar(c, l);
        programar(c);
        return true;
    }

    static synchronized void quitar(Context c, int id) {
        List<Apertura> l = lista(c);
        l.removeIf(x -> x.id == id);
        guardar(c, l);
        programar(c);
    }

    static synchronized void programar(Context c) {
        long primera = Long.MAX_VALUE;
        for (Apertura x : lista(c)) primera = Math.min(primera, x.cuando);
        Timbre.poner(c, 11, primera);
    }

    static synchronized void revisar(Context c) {
        if (!c.getSystemService(PowerManager.class).isInteractive()) return;
        long ahora = System.currentTimeMillis();
        List<Apertura> quedan = new ArrayList<>();
        Apertura toca = null;
        boolean cambia = false;
        for (Apertura x : lista(c)) {
            if (x.cuando > ahora) { quedan.add(x); continue; }
            cambia = true;
            if (ahora - x.cuando < VALE) toca = x;
            if (x.diaria) { x.cuando = Recordatorios.proxima(x.hora, x.minuto, ahora, ZoneId.systemDefault()); quedan.add(x); }
        }
        if (cambia) guardar(c, quedan);
        programar(c);
        if (toca == null) return;
        Apps.Ficha f = Apps.buscar(c, toca.paquete);
        if (f == null) return;
        Idioma.envolver(c);
        // Lo que pide PIN no se abre solo: no debe saltarse el candado.
        if (Apps.cerrada(c, f)) Idioma.aviso(c, "Es la hora de " + Idioma.literal(f.nombre) + ", pero pide PIN.", Toast.LENGTH_LONG);
        else if (!Aviso.contar(c, f, true)) Idioma.aviso(c, "Es la hora de " + Idioma.literal(f.nombre), Toast.LENGTH_LONG);
    }
}
