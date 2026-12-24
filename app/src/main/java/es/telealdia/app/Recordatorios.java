package es.telealdia.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PowerManager;
import android.widget.Toast;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Avisos a una hora. Si la tele está apagada, el aviso sale al encenderla, con la hora que tenía. */
final class Recordatorios {
    private Recordatorios() {}

    static final int MAXIMO = 20;
    /** Pasado este tiempo ya no se enseña: sería confuso. */
    private static final long VALE = 12L * 3600 * 1000;

    static final class Nota {
        int id, hora, minuto;
        String texto;
        boolean diario;
        long cuando;

        String hhmm() { return String.format(Locale.ROOT, "%02d:%02d", hora, minuto); }
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("recordatorios", Context.MODE_PRIVATE); }

    static synchronized List<Nota> lista(Context c) {
        List<Nota> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("lista", "[]"));
            for (int i = 0; i < a.length() && i < MAXIMO; i++) {
                JSONObject o = a.getJSONObject(i);
                Nota n = new Nota();
                n.id = o.getInt("id");
                n.hora = Math.max(0, Math.min(23, o.getInt("h")));
                n.minuto = Math.max(0, Math.min(59, o.getInt("m")));
                n.texto = o.getString("t");
                n.diario = o.getBoolean("d");
                n.cuando = o.getLong("c");
                l.add(n);
            }
        } catch (JSONException e) { /* se empieza de cero */ }
        return l;
    }

    private static void guardar(Context c, List<Nota> l) {
        JSONArray a = new JSONArray();
        try {
            for (Nota n : l) a.put(new JSONObject().put("id", n.id).put("h", n.hora).put("m", n.minuto)
                    .put("t", n.texto).put("d", n.diario).put("c", n.cuando));
        } catch (JSONException e) { return; }
        prefs(c).edit().putString("lista", a.toString()).apply();
    }

    /** La próxima vez que sean las h:m después de un momento. */
    static long proxima(int h, int m, long despues, ZoneId zona) {
        ZonedDateTime ahora = Instant.ofEpochMilli(despues).atZone(zona);
        ZonedDateTime z = ahora.with(LocalTime.of(h, m));
        if (z.toInstant().toEpochMilli() <= despues) z = ahora.toLocalDate().plusDays(1).atTime(h, m).atZone(zona);
        return z.toInstant().toEpochMilli();
    }

    static synchronized boolean anadir(Context c, int h, int m, String texto, boolean diario) {
        List<Nota> l = lista(c);
        texto = texto == null ? "" : texto.trim();
        if (l.size() >= MAXIMO || texto.isEmpty() || h < 0 || h > 23 || m < 0 || m > 59) return false;
        Nota n = new Nota();
        for (Nota x : l) n.id = Math.max(n.id, x.id + 1);
        n.hora = h;
        n.minuto = m;
        n.texto = texto.substring(0, Math.min(200, texto.length()));
        n.diario = diario;
        n.cuando = proxima(h, m, System.currentTimeMillis(), ZoneId.systemDefault());
        l.add(n);
        l.sort((x, y) -> x.hora * 60 + x.minuto - y.hora * 60 - y.minuto);
        guardar(c, l);
        programar(c);
        return true;
    }

    static synchronized void quitar(Context c, int id) {
        List<Nota> l = lista(c);
        l.removeIf(n -> n.id == id);
        guardar(c, l);
        programar(c);
    }

    /** Pone la alarma del más cercano. */
    static synchronized void programar(Context c) {
        long primero = Long.MAX_VALUE;
        for (Nota n : lista(c)) primero = Math.min(primero, n.cuando);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 9, new Intent(c, Timbre.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (primero == Long.MAX_VALUE) { am.cancel(p); return; }
        // RTC no despierta la tele: con la pantalla apagada se espera a que la enciendan.
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExact(AlarmManager.RTC, primero, p);
        else am.set(AlarmManager.RTC, primero, p);
    }

    /** Enseña los que ya tocan. Con la pantalla apagada no hace nada: se vuelve a mirar al encenderla. */
    static synchronized void revisar(Context c) {
        if (!c.getSystemService(PowerManager.class).isInteractive()) return;
        long ahora = System.currentTimeMillis();
        List<Nota> l = lista(c), quedan = new ArrayList<>();
        StringBuilder s = new StringBuilder();
        boolean cambia = false;
        for (Nota n : l) {
            if (n.cuando > ahora) { quedan.add(n); continue; }
            cambia = true;
            if (ahora - n.cuando < VALE) s.append(s.length() > 0 ? "\n" : "").append(Idioma.cifras(n.hhmm())).append("  ").append(n.texto);
            if (n.diario) { n.cuando = proxima(n.hora, n.minuto, ahora, ZoneId.systemDefault()); quedan.add(n); }
        }
        if (cambia) guardar(c, quedan);
        programar(c);
        if (s.length() > 0 && !Aviso.mostrar(c, "Recordatorio", s.toString())) Toast.makeText(c, s, Toast.LENGTH_LONG).show();
    }
}
