package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;

/** El álbum: hasta 30 fotos y vídeos. Las fotos se turnan también de fondo. */
final class Fotos {
    private Fotos() {}

    static final int MAXIMO = 30, MAX_VIDEOS = 10;
    static final long TURNO = 10L * 60 * 1000;

    static File carpeta(Context c) {
        File d = new File(c.getFilesDir(), "fotos");
        if (!d.exists() && d.mkdirs()) {
            // La foto única de las versiones anteriores pasa a ser la primera del álbum.
            File vieja = new File(c.getFilesDir(), "foto.jpg");
            if (vieja.exists()) vieja.renameTo(new File(d, nombre(0)));
        }
        return d;
    }

    static File[] lista(Context c) {
        File[] f = carpeta(c).listFiles((d, n) -> n.endsWith(".jpg"));
        if (f == null) return new File[0];
        Arrays.sort(f);
        return f;
    }

    /** Fotos y vídeos, en el orden en que llegaron. */
    static File[] todo(Context c) {
        File[] f = carpeta(c).listFiles((d, n) -> n.endsWith(".jpg") || n.endsWith(".mp4"));
        if (f == null) return new File[0];
        Arrays.sort(f);
        return f;
    }

    static boolean esVideo(File f) { return f.getName().endsWith(".mp4"); }

    static int videos(Context c) {
        int n = 0;
        for (File f : todo(c)) if (esVideo(f)) n++;
        return n;
    }

    static int numero(File f) { return Integer.parseInt(f.getName().substring(0, 8)); }

    /** Imagen fija de un vídeo, para la lista y para el fondo mientras se carga. */
    static File mini(File video) { return new File(video.getPath().replace(".mp4", ".mini")); }

    static synchronized boolean anadirVideo(Context c, File temporal, String nombre) {
        File[] f = todo(c);
        if (f.length >= MAXIMO || videos(c) >= MAX_VIDEOS) return false;
        MediaMetadataRetriever m = new MediaMetadataRetriever();
        Bitmap b;
        try {
            m.setDataSource(temporal.getPath());
            b = m.getFrameAtTime(500000);
        } catch (RuntimeException e) { return false; }
        finally { try { m.release(); } catch (Exception e) { /* nada que soltar */ } }
        if (b == null) return false;
        File nuevo = new File(carpeta(c), nombre(f.length == 0 ? 0 : numero(f[f.length - 1]) + 1).replace(".jpg", ".mp4"));
        float k = Math.min(1f, 640f / Math.max(b.getWidth(), b.getHeight()));
        try (FileOutputStream o = new FileOutputStream(mini(nuevo))) {
            Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true)
                    .compress(Bitmap.CompressFormat.JPEG, 85, o);
        } catch (IOException e) { return false; }
        if (!temporal.renameTo(nuevo)) { mini(nuevo).delete(); return false; }
        nombrar(c, nuevo, nombre);
        return true;
    }

    static boolean hay(Context c) { return lista(c).length > 0; }

    /** La que toca ahora, o null si el álbum está vacío. */
    static File actual(Context c) {
        File[] f = lista(c);
        return f.length == 0 ? null : f[(int) (System.currentTimeMillis() / TURNO % f.length)];
    }

    static synchronized boolean anadir(Context c, File temporal, String nombre) {
        File[] f = todo(c);
        if (f.length >= MAXIMO || !esImagen(temporal)) { temporal.delete(); return false; }
        int n = f.length == 0 ? 0 : numero(f[f.length - 1]) + 1;
        File nueva = new File(carpeta(c), nombre(n));
        if (!temporal.renameTo(nueva)) return false;
        nombrar(c, nueva, nombre);
        return true;
    }

    private static SharedPreferences nombres(Context c) { return c.getSharedPreferences("nombres", Context.MODE_PRIVATE); }

    static String nombreDe(Context c, File f) { return nombres(c).getString(f.getName(), ""); }

    static void nombrar(Context c, File f, String nombre) {
        nombre = nombre == null ? "" : nombre.trim();
        if (nombre.isEmpty()) nombres(c).edit().remove(f.getName()).apply();
        else nombres(c).edit().putString(f.getName(), nombre.substring(0, Math.min(60, nombre.length()))).apply();
    }

    static void quitar(Context c, File f) {
        f.delete();
        if (esVideo(f)) mini(f).delete();
        nombrar(c, f, null);
    }

    static String nombre(int n) { return String.format(java.util.Locale.ROOT, "%08d.jpg", n); }

    static boolean esImagen(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        return o.outWidth > 0 && o.outHeight > 0;
    }
}
