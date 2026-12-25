package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Guarda y recupera los ajustes y las fotos en un ZIP. El PIN no se guarda: así la copia sirve
 * también para empezar de nuevo si se olvida, y nadie puede sacarlo del archivo.
 */
final class Copia {
    private Copia() {}

    private static final int MAX_FOTO = 15 << 20;
    /** Lo único que entra y sale: archivo de ajustes, clave y tipo (t texto, n número, b sí o no, l lista). */
    private static final String[][] CLAVES = {
            {"escritorio", "orden", "t"}, {"escritorio", "favoritas", "t"}, {"escritorio", "ocultas", "l"},
            {"escritorio", "alEncender", "b"}, {"escritorio", "fabrica", "t"},
            {"diseno", "tema", "n"}, {"diseno", "fondo", "n"}, {"diseno", "noche", "b"}, {"diseno", "idioma", "t"}, {"diseno", "letra", "n"}, {"diseno", "album", "n"}, {"diseno", "iconos", "n"}, {"escritorio", "secciones", "t"},
            {"cumples", "lista", "t"},
            {"diseno", "hijri", "b"}, {"diseno", "hijriDias", "n"}, {"diseno", "fiestas", "b"},
            {"enlaces", "lista", "t"}, {"recordatorios", "lista", "t"}, {"citas", "lista", "t"}, {"escritorio", "nota", "t"},
            {"aperturas", "lista", "t"}, {"aperturas", "alEncender", "t"}, {"ninos", "apps", "l"}, {"ninos", "limite", "n"},
            {"escritorio", "verRecientes", "b"}, {"diseno", "reloj", "n"}, {"silencio", "activo", "b"}, {"silencio", "desde", "n"}, {"silencio", "hasta", "n"},
            {"tiempo", "ciudad", "t"}, {"tiempo", "lat", "t"}, {"tiempo", "lon", "t"}, {"fuentes", "repos", "l"}};

    private static final int AUTOMATICAS = 3;
    private static final long SEMANA = 7L * 24 * 3600000;

    /** Las que hace la tele sola, primero la más nueva. */
    static File[] automaticas(Context c) {
        File[] f = new File(c.getFilesDir(), "copias").listFiles((d, n) -> n.matches("\\d+\\.zip"));
        if (f == null) return new File[0];
        java.util.Arrays.sort(f, (a, b) -> Long.compare(cuando(b), cuando(a)));
        return f;
    }

    static long cuando(File f) { return Long.parseLong(f.getName().replace(".zip", "")); }

    /** Una por semana. Se quedan las tres últimas. */
    static synchronized void automatica(Context c) {
        File[] hay = automaticas(c);
        long ahora = System.currentTimeMillis();
        if (hay.length > 0 && Math.abs(ahora - cuando(hay[0])) < SEMANA) return;
        File carpeta = new File(c.getFilesDir(), "copias"), t = new File(c.getCacheDir(), "semanal.tmp");
        carpeta.mkdirs();
        if (carpeta.getUsableSpace() < 300L << 20) return;
        try {
            guardar(c, t);
            if (!t.renameTo(new File(carpeta, ahora + ".zip"))) return;
            for (int i = AUTOMATICAS - 1; i < hay.length; i++) hay[i].delete();
        } catch (IOException | RuntimeException e) { /* se prueba otra vez al volver a encender */ }
        finally { t.delete(); }
    }

    static void guardar(Context c, File destino) throws IOException {
        JSONObject todo = new JSONObject();
        try {
            for (String[] k : CLAVES) {
                Object v = c.getSharedPreferences(k[0], Context.MODE_PRIVATE).getAll().get(k[1]);
                if (v == null) continue;
                if (v instanceof Set) {
                    JSONArray a = new JSONArray();
                    for (Object x : (Set<?>) v) a.put(x);
                    v = a;
                }
                todo.put(k[0] + "." + k[1], v);
            }
            JSONArray nombres = new JSONArray();
            for (File f : Fotos.lista(c)) nombres.put(Fotos.nombreDe(c, f));
            todo.put("fotos.nombres", nombres);
        } catch (JSONException e) { throw new IOException(e); }
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(destino))) {
            z.putNextEntry(new ZipEntry("ajustes.json"));
            z.write(todo.toString().getBytes(StandardCharsets.UTF_8));
            for (File f : Fotos.lista(c)) {
                z.putNextEntry(new ZipEntry("fotos/" + f.getName()));
                try (InputStream in = new FileInputStream(f)) { pasar(in, z, Integer.MAX_VALUE); }
            }
            for (Cumples.Cumple x : Cumples.lista(c)) {
                if (!Cumples.foto(c, x.id).exists()) continue;
                z.putNextEntry(new ZipEntry("cumples/" + x.id + ".jpg"));
                try (InputStream in = new FileInputStream(Cumples.foto(c, x.id))) { pasar(in, z, Integer.MAX_VALUE); }
            }
        }
    }

    /** Comprueba primero toda la copia y solo entonces cambia algo. */
    static boolean recuperar(Context c, File origen) {
        File sala = new File(c.getCacheDir(), "copia");
        vaciar(sala);
        sala.mkdirs();
        File salaCumples = new File(c.getCacheDir(), "copia-cumples");
        vaciar(salaCumples);
        salaCumples.mkdirs();
        try {
            JSONObject todo = null;
            int fotos = 0, leidas = 0, caras = 0;
            List<Integer> cuales = new ArrayList<>();
            try (ZipInputStream z = new ZipInputStream(new FileInputStream(origen))) {
                for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                    if (e.getName().equals("ajustes.json")) {
                        ByteArrayOutputStream b = new ByteArrayOutputStream();
                        pasar(z, b, 1 << 20);
                        todo = new JSONObject(b.toString("UTF-8"));
                    } else if (e.getName().matches("fotos/\\d{8}\\.jpg") && fotos < Fotos.MAXIMO) {
                        // El nombre lo pone la app, no el archivo.
                        File f = new File(sala, Fotos.nombre(fotos));
                        try (OutputStream o = new FileOutputStream(f)) { pasar(z, o, MAX_FOTO); }
                        if (Fotos.esImagen(f)) { fotos++; cuales.add(leidas); } else f.delete();
                        leidas++;
                    } else if (e.getName().matches("cumples/\\d{1,4}\\.jpg") && caras++ < Cumples.MAXIMO) {
                        try (OutputStream o = new FileOutputStream(new File(salaCumples, e.getName().substring(8)))) { pasar(z, o, MAX_FOTO); }
                    }
                }
            }
            if (todo == null) return false;
            Map<String, SharedPreferences.Editor> cambios = new java.util.HashMap<>();
            for (String[] k : CLAVES) {
                SharedPreferences.Editor ed = cambios.get(k[0]);
                if (ed == null) cambios.put(k[0], ed = c.getSharedPreferences(k[0], Context.MODE_PRIVATE).edit());
                String nombre = k[0] + "." + k[1];
                ed.remove(k[1]);
                if (!todo.has(nombre)) continue;
                switch (k[2]) {
                    case "t": ed.putString(k[1], todo.getString(nombre)); break;
                    case "n": ed.putInt(k[1], Math.max(0, todo.getInt(nombre))); break;
                    case "b": ed.putBoolean(k[1], todo.getBoolean(nombre)); break;
                    default: {
                        Set<String> s = new TreeSet<>();
                        JSONArray a = todo.getJSONArray(nombre);
                        for (int i = 0; i < a.length(); i++) {
                            String x = k[1].equals("repos") ? Logica.normalizarRepo(a.getString(i)) : a.getString(i);
                            if (x != null) s.add(x);
                        }
                        ed.putStringSet(k[1], s);
                    }
                }
            }
            if (todo.has("tiempo.ciudad")) {
                Double.parseDouble(todo.getString("tiempo.lat"));
                Double.parseDouble(todo.getString("tiempo.lon"));
            }
            cambios.get("tiempo").remove("fecha").remove("dias");
            for (SharedPreferences.Editor ed : cambios.values()) ed.commit();
            for (File f : Fotos.lista(c)) Fotos.quitar(c, f);
            File[] nuevas = sala.listFiles();
            if (nuevas != null) for (File f : nuevas) f.renameTo(new File(Fotos.carpeta(c), f.getName()));
            JSONArray nombres = todo.optJSONArray("fotos.nombres");
            for (int i = 0; nombres != null && i < fotos; i++)
                if (cuales.get(i) < nombres.length()) Fotos.nombrar(c, new File(Fotos.carpeta(c), Fotos.nombre(i)), nombres.getString(cuales.get(i)));
            File[] viejas = Cumples.carpeta(c).listFiles(), retratos = salaCumples.listFiles();
            if (viejas != null) for (File f : viejas) f.delete();
            if (retratos != null) for (File f : retratos) if (Fotos.esImagen(f)) f.renameTo(new File(Cumples.carpeta(c), f.getName()));
            Timbre.programar(c);
            return true;
        } catch (IOException | JSONException | RuntimeException e) {
            return false;
        } finally { vaciar(sala); vaciar(salaCumples); }
    }

    private static void pasar(InputStream in, OutputStream out, int maximo) throws IOException {
        byte[] b = new byte[32768];
        int total = 0;
        for (int n; (n = in.read(b)) > 0; ) {
            if ((total += n) > maximo) throw new IOException("Demasiado grande");
            out.write(b, 0, n);
        }
    }

    private static void vaciar(File d) {
        File[] f = d.listFiles();
        if (f != null) for (File x : f) x.delete();
        d.delete();
    }
}
