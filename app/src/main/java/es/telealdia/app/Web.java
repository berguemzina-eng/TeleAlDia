package es.telealdia.app;

import android.content.Context;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * Página local para usar el móvil con la tele, sin pasar por internet. Solo atiende a aparatos de la
 * misma red y solo a quien trae la clave secreta que va en el código QR.
 */
final class Web {
    static final class Peticion {
        String metodo, ruta;
        final Map<String, String> datos = new HashMap<>();
        InputStream cuerpo;
        int largo;

        /** Lee un formulario enviado en el cuerpo: lo delicado no va en la dirección. */
        void formulario() throws IOException {
            if (largo <= 0 || largo > 65536) return;
            byte[] b = new byte[largo];
            for (int n, hecho = 0; hecho < largo; hecho += n) if ((n = cuerpo.read(b, hecho, largo - hecho)) < 0) return;
            leer(new String(b, StandardCharsets.UTF_8));
        }

        void leer(String pares) throws IOException {
            for (String par : pares.split("&")) {
                int i = par.indexOf('=');
                if (i > 0) datos.put(par.substring(0, i), URLDecoder.decode(par.substring(i + 1), "UTF-8"));
            }
        }

        /** Guarda en un archivo lo que envía el móvil. */
        boolean guardar(File f, int maximo) throws IOException {
            if (largo <= 0 || largo > maximo) return false;
            try (FileOutputStream o = new FileOutputStream(f)) {
                byte[] b = new byte[32768];
                for (int falta = largo, n; falta > 0; falta -= n) {
                    if ((n = cuerpo.read(b, 0, Math.min(b.length, falta))) < 0) return false;
                    o.write(b, 0, n);
                }
            }
            return true;
        }
    }

    static final class Respuesta {
        String estado = "200 OK", tipo = "text/plain; charset=utf-8", descarga;
        byte[] cuerpo = new byte[0];
        File archivo;

        static Respuesta texto(String t) { Respuesta r = new Respuesta(); r.cuerpo = t.getBytes(StandardCharsets.UTF_8); return r; }

        static Respuesta error(String t) { Respuesta r = texto(t); r.estado = "400 Bad Request"; return r; }

        static Respuesta datos(String tipo, byte[] b) { Respuesta r = new Respuesta(); r.tipo = tipo; r.cuerpo = b; return r; }
    }

    interface Manejador { Respuesta atender(Peticion p) throws IOException; }

    private final String clave;
    private final boolean permanente;
    private final Manejador manejador;
    private final ServerSocket puerta;
    private final ExecutorService hilos = Executors.newFixedThreadPool(4);
    private int fallos;

    Web(int puerto, String clave, boolean permanente, Manejador m) throws IOException {
        this.clave = clave;
        this.permanente = permanente;
        manejador = m;
        ServerSocket s = new ServerSocket();
        s.setReuseAddress(true);
        try { s.bind(new InetSocketAddress(puerto)); }
        catch (IOException ocupado) { s.close(); s = new ServerSocket(0); }
        puerta = s;
        Thread t = new Thread(this::esperar, "web");
        t.setDaemon(true);
        t.start();
    }

    /** Seis cifras para ventanas que duran un momento; una larga para el enlace que se guarda. */
    static String clave(int letras) {
        String abc = letras <= 6 ? "0123456789" : "abcdefghijkmnpqrstuvwxyz23456789";
        SecureRandom r = new SecureRandom();
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < letras; i++) s.append(abc.charAt(r.nextInt(abc.length())));
        return s.toString();
    }

    /** La dirección de la tele en la red de casa, o null si no está conectada. */
    static String ip() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
                for (InetAddress a : Collections.list(n.getInetAddresses()))
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
        } catch (IOException | RuntimeException e) { /* sin red */ }
        return null;
    }

    String direccion() { return "http://" + ip() + ":" + puerta.getLocalPort() + "/" + clave; }

    void cerrar() {
        try { puerta.close(); } catch (IOException e) { /* ya estaba cerrada */ }
        hilos.shutdown();
    }

    /** Una página de assets, en el idioma elegido. */
    static Respuesta pagina(Context c, String nombre) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (InputStream in = c.getAssets().open(nombre)) {
            byte[] t = new byte[8192];
            for (int n; (n = in.read(t)) > 0; ) b.write(t, 0, n);
        }
        boolean ar = "ar".equals(Idioma.elegido(c));
        return Respuesta.datos("text/html; charset=utf-8", b.toString("UTF-8")
                .replace("__IDIOMA__", ar ? "ar" : "es").replace("__DIR__", ar ? "rtl" : "ltr").getBytes(StandardCharsets.UTF_8));
    }

    private void esperar() {
        while (!puerta.isClosed()) {
            try {
                final Socket s = puerta.accept();
                InetAddress quien = s.getInetAddress();
                if (!quien.isSiteLocalAddress() && !quien.isLoopbackAddress() && !quien.isLinkLocalAddress()) { s.close(); continue; }
                hilos.execute(() -> {
                    try (Socket x = s) {
                        x.setSoTimeout(15000);
                        responder(x.getInputStream(), x.getOutputStream());
                    } catch (IOException | RuntimeException e) { /* se fue o envió algo raro */ }
                });
            } catch (IOException | RejectedExecutionException e) { /* se espera al siguiente */ }
        }
    }

    private void responder(InputStream crudo, OutputStream out) throws IOException {
        InputStream in = new BufferedInputStream(crudo, 16384);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        for (int fin = 0, c; fin < 4; ) {
            if ((c = in.read()) < 0 || b.size() > 16384) return;
            b.write(c);
            fin = c == (fin % 2 == 0 ? '\r' : '\n') ? fin + 1 : c == '\r' ? 1 : 0;
        }
        String[] lineas = b.toString("ISO-8859-1").split("\r\n");
        String[] pide = lineas[0].split(" ");
        String camino = pide.length < 2 ? "" : pide[1], consulta = "";
        int q = camino.indexOf('?');
        if (q >= 0) { consulta = camino.substring(q + 1); camino = camino.substring(0, q); }
        if (!camino.equals("/" + clave) && !camino.startsWith("/" + clave + "/")) {
            if (!camino.equals("/favicon.ico")) fallo();
            Respuesta r = Respuesta.texto("");
            r.estado = "404 Not Found";
            enviar(out, r);
            return;
        }
        Peticion p = new Peticion();
        p.metodo = pide[0];
        p.ruta = camino.substring(clave.length() + 1);
        p.cuerpo = in;
        for (String l : lineas) if (l.toLowerCase(Locale.ROOT).startsWith("content-length:"))
            try { p.largo = Integer.parseInt(l.substring(15).trim()); } catch (NumberFormatException e) { p.largo = 0; }
        p.leer(consulta);
        enviar(out, manejador.atender(p));
    }

    private synchronized void fallo() {
        fallos++;
        if (!permanente && fallos >= 20) { cerrar(); return; }
        try { Thread.sleep(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private static void enviar(OutputStream out, Respuesta r) throws IOException {
        long largo = r.archivo != null ? r.archivo.length() : r.cuerpo.length;
        out.write(("HTTP/1.1 " + r.estado + "\r\nContent-Type: " + r.tipo + "\r\nContent-Length: " + largo
                + (r.descarga != null ? "\r\nContent-Disposition: attachment; filename=\"" + r.descarga + "\"" : "")
                + "\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n")
                .getBytes(StandardCharsets.ISO_8859_1));
        if (r.archivo == null) out.write(r.cuerpo);
        else try (InputStream f = new FileInputStream(r.archivo)) {
            byte[] b = new byte[32768];
            for (int n; (n = f.read(b)) > 0; ) out.write(b, 0, n);
        }
        out.flush();
    }
}
