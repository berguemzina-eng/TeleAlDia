package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** El tiempo de la ciudad elegida, de open-meteo.com. No usa la ubicación de la tele. */
final class Tiempo {
    static final class Ciudad {
        String nombre, detalle;
        double lat, lon;
    }

    static final class Dato {
        int grados, codigo, max, min;
        boolean dia;
    }

    private static final long FRESCO = 30L * 60 * 1000, VALIDO = 4L * 3600 * 1000;
    private final SharedPreferences prefs;

    Tiempo(Context c) { prefs = c.getSharedPreferences("tiempo", Context.MODE_PRIVATE); }

    String ciudad() { return prefs.getString("ciudad", null); }

    void elegir(Ciudad c) {
        // Dos decimales (alrededor de 1 km) bastan para el tiempo.
        prefs.edit().clear().putString("ciudad", c.nombre)
                .putString("lat", String.format(Locale.ROOT, "%.2f", c.lat))
                .putString("lon", String.format(Locale.ROOT, "%.2f", c.lon)).apply();
    }

    void quitar() { prefs.edit().clear().apply(); }

    static List<Ciudad> buscar(String nombre) throws IOException, JSONException {
        List<Ciudad> lista = new ArrayList<>();
        JSONArray r = new JSONObject(Red.texto("https://geocoding-api.open-meteo.com/v1/search?count=8&language=es&format=json&name="
                + URLEncoder.encode(nombre.trim(), "UTF-8"))).optJSONArray("results");
        for (int i = 0; r != null && i < r.length(); i++) {
            JSONObject o = r.getJSONObject(i);
            Ciudad c = new Ciudad();
            c.nombre = o.getString("name");
            String zona = o.optString("admin1"), pais = o.optString("country");
            c.detalle = zona.isEmpty() || zona.equals(c.nombre) ? pais : zona + ", " + pais;
            c.lat = o.getDouble("latitude");
            c.lon = o.getDouble("longitude");
            lista.add(c);
        }
        return lista;
    }

    /** Lo último que se sabe, o null si no hay ciudad o el dato es viejo. */
    Dato guardado() {
        long pasado = System.currentTimeMillis() - prefs.getLong("fecha", 0);
        if (ciudad() == null || pasado < 0 || pasado > VALIDO) return null;
        Dato d = new Dato();
        d.grados = prefs.getInt("grados", 0);
        d.codigo = prefs.getInt("codigo", 0);
        d.max = prefs.getInt("max", 0);
        d.min = prefs.getInt("min", 0);
        d.dia = prefs.getBoolean("dia", true);
        return d;
    }

    /** Pregunta si hace falta. Devuelve true si hay un dato nuevo. Usa la red. */
    boolean actualizar() {
        long pasado = System.currentTimeMillis() - prefs.getLong("fecha", 0);
        String ciudad = ciudad();
        if (ciudad == null || (pasado >= 0 && pasado < FRESCO)) return false;
        try {
            JSONObject o = new JSONObject(Red.texto("https://api.open-meteo.com/v1/forecast?latitude=" + prefs.getString("lat", "0")
                    + "&longitude=" + prefs.getString("lon", "0")
                    + "&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1"));
            JSONObject a = o.getJSONObject("current"), d = o.getJSONObject("daily");
            if (!ciudad.equals(ciudad())) return false;   // se cambió de ciudad mientras llegaba
            prefs.edit().putInt("grados", (int) Math.round(a.getDouble("temperature_2m")))
                    .putInt("codigo", a.getInt("weather_code")).putBoolean("dia", a.getInt("is_day") == 1)
                    .putInt("max", (int) Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)))
                    .putInt("min", (int) Math.round(d.getJSONArray("temperature_2m_min").getDouble(0)))
                    .putLong("fecha", System.currentTimeMillis()).apply();
            return true;
        } catch (IOException | JSONException | RuntimeException e) { return false; }
    }

    static String nombre(int codigo) {
        if (codigo == 0) return "Despejado";
        if (codigo == 1) return "Casi despejado";
        if (codigo == 2) return "Nubes y claros";
        if (codigo == 3) return "Nublado";
        if (codigo == 45 || codigo == 48) return "Niebla";
        if (codigo >= 51 && codigo <= 57) return "Llovizna";
        if (codigo >= 61 && codigo <= 67) return "Lluvia";
        if (codigo >= 80 && codigo <= 82) return "Chubascos";
        if ((codigo >= 71 && codigo <= 77) || codigo == 85 || codigo == 86) return "Nieve";
        if (codigo >= 95) return "Tormenta";
        return "";
    }

    static int icono(Dato d) {
        int c = d.codigo;
        if (c <= 1) return d.dia ? R.drawable.ic_sol : R.drawable.ic_luna;
        if (c <= 3) return R.drawable.ic_nube;
        if (c == 45 || c == 48) return R.drawable.ic_niebla;
        if (c >= 95) return R.drawable.ic_tormenta;
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return R.drawable.ic_nieve;
        return R.drawable.ic_lluvia;
    }

    static String linea(Dato d) {
        return d.grados + "°  " + nombre(d.codigo) + "  ·  " + d.min + "° / " + d.max + "°";
    }
}
