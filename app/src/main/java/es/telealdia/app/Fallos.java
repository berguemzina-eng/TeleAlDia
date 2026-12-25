package es.telealdia.app;

import android.content.Context;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Si la app se cierra por un error, guarda cuál fue. Se queda en la tele: no se envía a ningún sitio. */
final class Fallos {
    private Fallos() {}

    private static final int CUANTOS = 5, LARGO = 1800;
    private static final String CORTE = "\n\u0000\n";

    private static File archivo(Context c) { return new File(c.getFilesDir(), "fallos.txt"); }

    static void vigilar(final Context c) {
        final Thread.UncaughtExceptionHandler antes = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((hilo, e) -> {
            try { anotar(c, e); } catch (Throwable x) { /* sin sitio donde escribir: manda el error original */ }
            if (antes != null) antes.uncaughtException(hilo, e);
        });
    }

    private static void anotar(Context c, Throwable e) throws IOException {
        StringWriter s = new StringWriter();
        e.printStackTrace(new PrintWriter(s));
        String uno = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).format(new Date()) + "  v" + BuildConfig.VERSION_NAME + "\n" + s;
        Files.write(archivo(c).toPath(), juntar(uno, leer(c)).getBytes(StandardCharsets.UTF_8));
    }

    /** El nuevo delante, y de los viejos solo los últimos. */
    static String juntar(String nuevo, String[] viejos) {
        StringBuilder r = new StringBuilder(nuevo.length() > LARGO ? nuevo.substring(0, LARGO) : nuevo);
        for (int i = 0; i < viejos.length && i < CUANTOS - 1; i++) r.append(CORTE).append(viejos[i]);
        return r.toString();
    }

    static String[] leer(Context c) {
        try {
            String t = new String(Files.readAllBytes(archivo(c).toPath()), StandardCharsets.UTF_8);
            return t.isEmpty() ? new String[0] : t.split(CORTE);
        } catch (IOException e) { return new String[0]; }
    }

    static void borrar(Context c) { archivo(c).delete(); }
}
