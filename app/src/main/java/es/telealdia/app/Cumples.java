package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Los cumpleaños de la casa: nombre, día y, si se quiere, una foto. */
final class Cumples {
    private Cumples() {}

    static final int MAXIMO = 60;

    static final class Cumple {
        int id, dia, mes;
        String nombre;
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("cumples", Context.MODE_PRIVATE); }

    static File carpeta(Context c) {
        File d = new File(c.getFilesDir(), "cumples");
        d.mkdirs();
        return d;
    }

    static File foto(Context c, int id) { return new File(carpeta(c), id + ".jpg"); }

    static synchronized List<Cumple> lista(Context c) {
        List<Cumple> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("lista", "[]"));
            for (int i = 0; i < a.length() && i < MAXIMO; i++) {
                JSONObject o = a.getJSONObject(i);
                Cumple x = new Cumple();
                x.id = o.getInt("id");
                x.dia = o.getInt("d");
                x.mes = o.getInt("m");
                x.nombre = o.getString("n");
                if (existe(x.dia, x.mes)) l.add(x);
            }
        } catch (JSONException e) { /* se empieza de cero */ }
        return l;
    }

    private static void guardar(Context c, List<Cumple> l) {
        JSONArray a = new JSONArray();
        try { for (Cumple x : l) a.put(new JSONObject().put("id", x.id).put("d", x.dia).put("m", x.mes).put("n", x.nombre)); }
        catch (JSONException e) { return; }
        prefs(c).edit().putString("lista", a.toString()).apply();
    }

    static boolean existe(int dia, int mes) {
        return mes >= 1 && mes <= 12 && dia >= 1 && dia <= java.time.Month.of(mes).maxLength();
    }

    /** foto: archivo recibido, o null. */
    static synchronized boolean anadir(Context c, String nombre, int dia, int mes, File foto) {
        List<Cumple> l = lista(c);
        nombre = nombre == null ? "" : nombre.trim();
        if (nombre.isEmpty() || !existe(dia, mes) || l.size() >= MAXIMO) return false;
        Cumple x = new Cumple();
        for (Cumple y : l) x.id = Math.max(x.id, y.id + 1);
        x.nombre = nombre.substring(0, Math.min(40, nombre.length()));
        x.dia = dia;
        x.mes = mes;
        foto(c, x.id).delete();
        if (foto != null && Fotos.esImagen(foto)) foto.renameTo(foto(c, x.id));
        l.add(x);
        l.sort((p, q) -> p.mes * 40 + p.dia - q.mes * 40 - q.dia);
        guardar(c, l);
        return true;
    }

    static synchronized void quitar(Context c, int id) {
        List<Cumple> l = lista(c);
        l.removeIf(x -> x.id == id);
        guardar(c, l);
        foto(c, id).delete();
    }

    /** Quien nació el 29 de febrero lo celebra el 28 los años que no lo hay. */
    static boolean toca(int dia, int mes, LocalDate hoy) {
        if (dia == 29 && mes == 2 && !hoy.isLeapYear()) dia = 28;
        return hoy.getDayOfMonth() == dia && hoy.getMonthValue() == mes;
    }

    static List<Cumple> deHoy(Context c) {
        List<Cumple> l = lista(c);
        l.removeIf(x -> !toca(x.dia, x.mes, LocalDate.now()));
        return l;
    }

    /** ¿Falta felicitar hoy? Solo contesta que sí una vez al día. */
    static boolean porFelicitar(Context c) {
        String hoy = LocalDate.now().toString();
        if (hoy.equals(prefs(c).getString("felicitado", "")) || deHoy(c).isEmpty()) return false;
        prefs(c).edit().putString("felicitado", hoy).apply();
        return true;
    }
}
