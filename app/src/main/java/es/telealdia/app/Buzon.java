package es.telealdia.app;

import android.graphics.BitmapFactory;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * Página local para mandar una foto desde el móvil. Solo existe mientras su ventana está abierta,
 * solo acepta una imagen y hace falta el número secreto que sale en la pantalla.
 */
final class Buzon {
    private static final int MAXIMO = 15 << 20;

    private final byte[] pagina;
    private final File temporal, destino;
    private final Runnable recibida;
    private final String clave;
    private final ServerSocket puerta;
    private int fallos;

    Buzon(byte[] pagina, File temporal, File destino, Runnable recibida) throws IOException {
        this.pagina = pagina;
        this.temporal = temporal;
        this.destino = destino;
        this.recibida = recibida;
        clave = String.format(Locale.ROOT, "%06d", new SecureRandom().nextInt(1000000));
        ServerSocket s = new ServerSocket();
        s.setReuseAddress(true);
        try { s.bind(new InetSocketAddress(8099)); }
        catch (IOException ocupado) { s.close(); s = new ServerSocket(0); }
        puerta = s;
        Thread t = new Thread(this::atender, "buzon");
        t.setDaemon(true);
        t.start();
    }

    String direccion(String ip) { return "http://" + ip + ":" + puerta.getLocalPort() + "/" + clave; }

    void cerrar() {
        try { puerta.close(); } catch (IOException e) { /* ya estaba cerrada */ }
    }

    private void atender() {
        while (!puerta.isClosed() && fallos < 20) {
            try (Socket s = puerta.accept()) {
                s.setSoTimeout(15000);
                responder(s.getInputStream(), s.getOutputStream());
            } catch (IOException | RuntimeException e) { /* se espera al siguiente */ }
        }
        cerrar();
    }

    private void responder(InputStream in, OutputStream out) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        for (int fin = 0, c; fin < 4; ) {
            if ((c = in.read()) < 0 || b.size() > 16384) return;
            b.write(c);
            fin = c == (fin % 2 == 0 ? '\r' : '\n') ? fin + 1 : c == '\r' ? 1 : 0;
        }
        String[] lineas = b.toString("ISO-8859-1").split("\r\n");
        String[] pide = lineas[0].split(" ");
        if (pide.length < 2 || !pide[1].equals("/" + clave)) {
            if (!"/favicon.ico".equals(pide.length < 2 ? "" : pide[1])) fallos++;
            enviar(out, "404 Not Found", "text/plain", "No encontrado".getBytes(StandardCharsets.UTF_8));
        } else if (pide[0].equals("GET")) {
            enviar(out, "200 OK", "text/html; charset=utf-8", pagina);
        } else if (pide[0].equals("POST")) {
            int largo = -1;
            for (String l : lineas) if (l.toLowerCase(Locale.ROOT).startsWith("content-length:"))
                try { largo = Integer.parseInt(l.substring(15).trim()); } catch (NumberFormatException e) { largo = -1; }
            boolean bien = largo > 0 && largo <= MAXIMO && guardar(in, largo);
            enviar(out, bien ? "200 OK" : "400 Bad Request", "text/plain", (bien ? "bien" : "mal").getBytes(StandardCharsets.UTF_8));
            if (bien) recibida.run();
        }
    }

    private boolean guardar(InputStream in, int largo) throws IOException {
        try (FileOutputStream f = new FileOutputStream(temporal)) {
            byte[] b = new byte[32768];
            for (int falta = largo, n; falta > 0; falta -= n) {
                if ((n = in.read(b, 0, Math.min(b.length, falta))) < 0) return false;
                f.write(b, 0, n);
            }
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(temporal.getPath(), o);
        if (o.outWidth > 0 && o.outHeight > 0) return temporal.renameTo(destino);
        temporal.delete();
        return false;
    }

    private static void enviar(OutputStream out, String estado, String tipo, byte[] cuerpo) throws IOException {
        out.write(("HTTP/1.1 " + estado + "\r\nContent-Type: " + tipo + "\r\nContent-Length: " + cuerpo.length
                + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
        out.write(cuerpo);
        out.flush();
    }
}
