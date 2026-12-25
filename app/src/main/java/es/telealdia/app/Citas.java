package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.PowerManager;
import android.widget.Toast;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Citas de la familia con su fecha. Se ven en Mi pantalla desde una semana antes, y la tele avisa
 * la víspera por la tarde, esa mañana y una hora antes. Pasado el día se borran solas.
 */
final class Citas {
    private Citas() {}

    static final int MAXIMO = 40;
    private static final int A_LA_VISTA = 7, VISPERA = 0, MANANA = 1, UNA_HORA = 2;

    static final class Cita {
        int id, avisado;
        LocalDate dia;
        LocalTime hora;   // null: todo el día
        String texto;
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("citas", Context.MODE_PRIVATE); }

    static synchronized List<Cita> lista(Context c) {
        List<Cita> l = new ArrayList<>();
        LocalDate hoy = LocalDate.now();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("lista", "[]"));
            for (int i = 0; i < a.length() && i < MAXIMO; i++) {
                JSONObject o = a.getJSONObject(i);
                Cita x = new Cita();
                x.id = o.getInt("id");
                x.dia = LocalDate.parse(o.getString("f"));
                x.hora = o.has("h") ? LocalTime.parse(o.getString("h")) : null;
                x.texto = o.getString("t");
                x.avisado = o.optInt("a");
                if (!x.dia.isBefore(hoy)) l.add(x);
            }
        } catch (JSONException | DateTimeException e) { /* se queda lo leído */ }
        return l;
    }

    private static void guardar(Context c, List<Cita> l) {
        JSONArray a = new JSONArray();
        try {
            for (Cita x : l) {
                JSONObject o = new JSONObject().put("id", x.id).put("f", x.dia.toString()).put("t", x.texto).put("a", x.avisado);
                if (x.hora != null) o.put("h", x.hora.toString());
                a.put(o);
            }
        } catch (JSONException e) { return; }
        prefs(c).edit().putString("lista", a.toString()).apply();
    }

    /** Desde y hasta cuándo tiene sentido cada aviso, o null si esa cita no lo lleva. */
    static long[] ventana(LocalDate dia, LocalTime hora, int cual, ZoneId z) {
        long fin = dia.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli(), de, a;
        long cita = hora == null ? fin : dia.atTime(hora).atZone(z).toInstant().toEpochMilli();
        if (cual == VISPERA) {
            de = dia.minusDays(1).atTime(19, 0).atZone(z).toInstant().toEpochMilli();
            a = dia.atStartOfDay(z).toInstant().toEpochMilli();
        } else if (cual == MANANA) {
            de = dia.atTime(9, 0).atZone(z).toInstant().toEpochMilli();
            a = hora == null ? fin : cita - 3600000;
        } else {
            if (hora == null) return null;
            de = cita - 3600000;
            a = cita;
        }
        return de < a ? new long[] {de, a} : null;
    }

    static synchronized boolean anadir(Context c, String dia, String hora, String texto) {
        List<Cita> l = lista(c);
        texto = texto == null ? "" : texto.trim();
        Cita x = new Cita();
        try {
            x.dia = LocalDate.parse(dia == null ? "" : dia);
            x.hora = hora == null || hora.isEmpty() ? null : LocalTime.parse(hora);
        } catch (DateTimeException e) { return false; }
        LocalDate hoy = LocalDate.now();
        if (texto.isEmpty() || l.size() >= MAXIMO || x.dia.isBefore(hoy) || x.dia.isAfter(hoy.plusYears(5))) return false;
        for (Cita y : l) x.id = Math.max(x.id, y.id + 1);
        x.texto = texto.substring(0, Math.min(80, texto.length()));
        // Lo que ya tocaría avisar no hace falta: se acaba de escribir.
        long ahora = System.currentTimeMillis();
        for (int k = 0; k < 3; k++) {
            long[] v = ventana(x.dia, x.hora, k, ZoneId.systemDefault());
            if (v != null && v[0] <= ahora) x.avisado |= 1 << k;
        }
        l.add(x);
        l.sort((p, q) -> !p.dia.equals(q.dia) ? p.dia.compareTo(q.dia) : minutos(p) - minutos(q));
        guardar(c, l);
        programar(c);
        return true;
    }

    private static int minutos(Cita x) { return x.hora == null ? -1 : x.hora.toSecondOfDay() / 60; }

    static synchronized void quitar(Context c, int id) {
        List<Cita> l = lista(c);
        l.removeIf(x -> x.id == id);
        guardar(c, l);
        programar(c);
    }

    static synchronized void programar(Context c) {
        long ahora = System.currentTimeMillis(), primera = Long.MAX_VALUE;
        for (Cita x : lista(c)) for (int k = 0; k < 3; k++) {
            long[] v = ventana(x.dia, x.hora, k, ZoneId.systemDefault());
            if (v != null && (x.avisado & 1 << k) == 0 && v[0] > ahora) primera = Math.min(primera, v[0]);
        }
        Timbre.poner(c, 12, primera);
    }

    /** Enseña los avisos que tocan. Con la pantalla apagada se espera a que la enciendan. */
    static synchronized void revisar(Context c) {
        if (!c.getSystemService(PowerManager.class).isInteractive()) return;
        Idioma.envolver(c);
        long ahora = System.currentTimeMillis();
        List<Cita> l = lista(c);
        StringBuilder s = new StringBuilder();
        for (Cita x : l) {
            boolean toca = false;
            for (int k = 0; k < 3; k++) {
                long[] v = ventana(x.dia, x.hora, k, ZoneId.systemDefault());
                if (v == null || (x.avisado & 1 << k) != 0 || ahora < v[0] || ahora >= v[1]) continue;
                x.avisado |= 1 << k;
                toca = true;
            }
            if (toca) s.append(s.length() > 0 ? "\n" : "").append(linea(x));
        }
        if (s.length() > 0) guardar(c, l);
        programar(c);
        if (s.length() > 0 && !Aviso.mostrar(c, "Citas de la familia", s.toString())) Toast.makeText(c, s, Toast.LENGTH_LONG).show();
    }

    /** «Mañana 10:30 · Médico», ya en el idioma elegido. */
    static String linea(Cita x) { return cuando(x) + "  ·  " + x.texto; }

    static String cuando(Cita x) {
        long faltan = ChronoUnit.DAYS.between(LocalDate.now(), x.dia);
        String d = faltan == 0 ? Idioma.t("Hoy") : faltan == 1 ? Idioma.t("Mañana")
                : x.dia.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()));
        if (faltan > 1) d = d.substring(0, 1).toUpperCase(Locale.getDefault()) + d.substring(1) + " "
                + Idioma.cifras(x.dia.getDayOfMonth() + "/" + x.dia.getMonthValue());
        return x.hora == null ? d : d + " " + Idioma.cifras(x.hora.format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)));
    }

    /** Las dos próximas de esta semana, para Mi pantalla. Las de hoy se van cuando pasa su hora. */
    static String resumen(Context c) {
        StringBuilder s = new StringBuilder();
        int n = 0;
        for (Cita x : lista(c)) {
            if (x.dia.isAfter(LocalDate.now().plusDays(A_LA_VISTA)) || n == 2) break;
            if (x.hora != null && x.dia.equals(LocalDate.now()) && x.hora.isBefore(LocalTime.now())) continue;
            s.append(n++ > 0 ? "\n" : "").append(linea(x));
        }
        return s.toString();
    }
}
