package es.telealdia.app;

import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.SSLException;

final class Red {
    private Red() {}

    interface Progreso { void avance(long hechos, long total); }

    static final class ErrorHttp extends IOException {
        final int codigo;
        ErrorHttp(int codigo) { super("HTTP " + codigo); this.codigo = codigo; }
    }

    private static HttpURLConnection abrir(String url) throws IOException {
        if (!url.startsWith("https://")) throw new IOException("Enlace no seguro");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "TeleAlDia");
        int codigo = c.getResponseCode();
        if (codigo != 200) { c.disconnect(); throw new ErrorHttp(codigo); }
        if (!"https".equals(c.getURL().getProtocol())) { c.disconnect(); throw new IOException("Enlace no seguro"); }
        return c;
    }

    /** Pide un texto; si la conexión falla (wifi recién encendido, corte breve), lo intenta tres veces. */
    static String texto(String url) throws IOException {
        for (int intento = 1; ; intento++) {
            try { return textoUnaVez(url); }
            catch (ErrorHttp e) { throw e; }
            catch (IOException e) {
                Log.w("TeleAlDia", "Intento " + intento + " de " + url, e);
                if (intento == 3) throw e;
                try { Thread.sleep(1500L * intento); }
                catch (InterruptedException i) { Thread.currentThread().interrupt(); throw e; }
            }
        }
    }

    /** Explicación corta de por qué no se pudo comprobar. */
    static String motivo(Exception e) {
        if (e instanceof UnknownHostException) return "La tele no tiene internet o le falla el DNS";
        if (e instanceof SocketTimeoutException) return "La conexión tardó demasiado";
        if (e instanceof SSLException) return "Conexión segura rechazada: mira si la fecha y la hora de la tele son correctas";
        if (e instanceof IOException) return "Falló la conexión a internet";
        return "La respuesta no se entendió (" + e.getClass().getSimpleName() + ")";
    }

    private static String textoUnaVez(String url) throws IOException {
        HttpURLConnection c = abrir(url);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            int n;
            while ((n = in.read(b)) > 0) {
                out.write(b, 0, n);
                if (out.size() > 8 << 20) throw new IOException("Respuesta demasiado grande");
            }
            return out.toString("UTF-8");
        } finally { c.disconnect(); }
    }

    static void descargar(String url, File destino, AtomicBoolean cancelar, Progreso p) throws IOException {
        HttpURLConnection c = abrir(url);
        long total = c.getContentLengthLong();
        try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(destino)) {
            // El APK ocupa sitio dos veces: la descarga y la app ya instalada.
            long libre = destino.getParentFile().getUsableSpace();
            if (total > 0 && libre < total * 2 + (100L << 20))
                throw new IOException("Falta espacio: hacen falta unos " + Logica.tamano(total * 2 + (100L << 20)) + " libres");
            byte[] b = new byte[65536];
            long hechos = 0, ultimo = 0;
            int n;
            while ((n = in.read(b)) > 0) {
                if (cancelar.get()) throw new IOException("Cancelado");
                out.write(b, 0, n);
                hechos += n;
                if (hechos - ultimo > 512 << 10) { ultimo = hechos; p.avance(hechos, total); }
            }
            if (total > 0 && hechos != total) throw new IOException("La descarga se cortó");
        } finally { c.disconnect(); }
    }
}
