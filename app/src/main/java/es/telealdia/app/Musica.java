package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;

/** Las canciones que suenan mientras se ve el álbum, una tras otra. */
final class Musica {
    static final int MAXIMO = 10;
    private final File[] canciones;
    private MediaPlayer mp;
    private int n, fallos;
    private boolean lista, callada;

    Musica(Context c) { canciones = lista(c); }

    static File carpeta(Context c) {
        File d = new File(c.getFilesDir(), "musica");
        d.mkdirs();
        return d;
    }

    static File[] lista(Context c) {
        File[] f = carpeta(c).listFiles();
        if (f == null) return new File[0];
        Arrays.sort(f);
        return f;
    }

    private static SharedPreferences nombres(Context c) { return c.getSharedPreferences("canciones", Context.MODE_PRIVATE); }

    static String nombreDe(Context c, File f) { return nombres(c).getString(f.getName(), f.getName()); }

    static synchronized boolean anadir(Context c, File temporal, String nombre) {
        File[] l = lista(c);
        if (l.length >= MAXIMO || !"yes".equals(dato(temporal, MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))) return false;
        File f = new File(carpeta(c), Fotos.nombre(l.length == 0 ? 0 : Fotos.numero(l[l.length - 1]) + 1).replace(".jpg", ".audio"));
        if (!temporal.renameTo(f)) return false;
        nombre = nombre == null ? "" : nombre.trim();
        if (!nombre.isEmpty()) nombres(c).edit().putString(f.getName(), nombre.substring(0, Math.min(60, nombre.length()))).apply();
        return true;
    }

    static void quitar(Context c, File f) { f.delete(); nombres(c).edit().remove(f.getName()).apply(); }

    static String dato(File f, int clave) {
        MediaMetadataRetriever m = new MediaMetadataRetriever();
        try { m.setDataSource(f.getPath()); return m.extractMetadata(clave); }
        catch (RuntimeException e) { return null; }
        finally { try { m.release(); } catch (Exception e) { /* nada que soltar */ } }
    }

    void empezar() {
        callada = false;
        if (canciones.length == 0 || fallos >= canciones.length) return;
        if (mp != null) { if (lista) mp.start(); return; }
        mp = new MediaPlayer();
        lista = false;
        mp.setOnPreparedListener(m -> { lista = true; fallos = 0; if (!callada) m.start(); });
        mp.setOnCompletionListener(m -> otra());
        mp.setOnErrorListener((m, a, b) -> { fallos++; otra(); return true; });
        mp.setVolume(.55f, .55f);
        try {
            mp.setDataSource(canciones[n % canciones.length].getPath());
            mp.prepareAsync();
        } catch (IOException | RuntimeException e) { fallos++; otra(); }
    }

    private void otra() {
        boolean seguir = !callada;
        soltar();
        n++;
        if (seguir) empezar();
    }

    void callar() {
        callada = true;
        if (mp != null && lista && mp.isPlaying()) mp.pause();
    }

    void soltar() {
        if (mp != null) mp.release();
        mp = null;
        lista = false;
    }
}
