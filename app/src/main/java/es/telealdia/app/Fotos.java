package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import java.io.File;
import java.util.Arrays;

/** El álbum del fondo: hasta 30 fotos que se van turnando. */
final class Fotos {
    private Fotos() {}

    static final int MAXIMO = 30;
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

    static boolean hay(Context c) { return lista(c).length > 0; }

    /** La que toca ahora, o null si el álbum está vacío. */
    static File actual(Context c) {
        File[] f = lista(c);
        return f.length == 0 ? null : f[(int) (System.currentTimeMillis() / TURNO % f.length)];
    }

    static synchronized boolean anadir(Context c, File temporal, String nombre) {
        File[] f = lista(c);
        if (f.length >= MAXIMO || !esImagen(temporal)) { temporal.delete(); return false; }
        int n = f.length == 0 ? 0 : Integer.parseInt(f[f.length - 1].getName().replaceAll("\\D", "")) + 1;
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

    static void quitar(Context c, File f) { f.delete(); nombrar(c, f, null); }

    static String nombre(int n) { return String.format(java.util.Locale.ROOT, "%08d.jpg", n); }

    static boolean esImagen(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        return o.outWidth > 0 && o.outHeight > 0;
    }
}
