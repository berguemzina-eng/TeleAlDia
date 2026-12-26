package es.telealdia.app;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import javax.crypto.Cipher;

/**
 * Lo justo del protocolo de depuración de Android para que la tele se dé órdenes a sí misma.
 * Solo se conecta a esta misma tele, y hace falta que alguien lo acepte en la pantalla.
 */
final class Adb implements Closeable {
    static final int CNXN = 0x4e584e43, AUTH = 0x48545541, OPEN = 0x4e45504f, OKAY = 0x59414b4f, CLSE = 0x45534c43, WRTE = 0x45545257;
    private static final int VERSION = 0x01000000, MAXIMO = 256 * 1024;
    /** Lo que va delante de un resumen SHA-1 al firmarlo. */
    private static final byte[] SHA1 = {0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14};

    /** La depuración está encendida, pero nadie ha aceptado todavía a esta app. */
    static final class SinPermiso extends IOException { SinPermiso() { super("Sin permiso"); } }

    static final class Mensaje {
        int orden, uno, dos;
        byte[] datos;
    }

    private final Socket s;
    private final DataInputStream in;
    private final OutputStream out;
    private int canal;

    private Adb(Socket s) throws IOException {
        this.s = s;
        in = new DataInputStream(new java.io.BufferedInputStream(s.getInputStream()));
        out = s.getOutputStream();
    }

    /** Con «pedir», si no la conocen, la tele pregunta en pantalla y aquí se espera la respuesta. */
    static Adb abrir(String host, int puerto, KeyPair llave, boolean pedir, int esperaMs) throws IOException {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(host, puerto), 2000);
            s.setTcpNoDelay(true);
            s.setSoTimeout(5000);
            Adb a = new Adb(s);
            a.mandar(CNXN, VERSION, MAXIMO, "host::telealdia\0".getBytes(StandardCharsets.UTF_8));
            int veces = 0;
            while (true) {
                Mensaje m = a.leer();
                if (m.orden == CNXN) return a;
                if (m.orden != AUTH || m.uno != 1) throw new IOException("Respuesta desconocida");
                if (veces == 0) a.mandar(AUTH, 2, 0, firmar(llave, m.datos));
                else if (veces == 1 && pedir) {
                    s.setSoTimeout(esperaMs);
                    a.mandar(AUTH, 3, 0, (publica((RSAPublicKey) llave.getPublic()) + " telealdia@tele\0").getBytes(StandardCharsets.US_ASCII));
                } else throw new SinPermiso();
                veces++;
            }
        } catch (SocketTimeoutException e) {
            s.close();
            throw pedir ? new SinPermiso() : e;
        } catch (IOException | GeneralSecurityException e) {
            s.close();
            throw e instanceof IOException ? (IOException) e : new IOException(e);
        }
    }

    static byte[] firmar(KeyPair llave, byte[] reto) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        c.init(Cipher.ENCRYPT_MODE, llave.getPrivate());
        c.update(SHA1);
        return c.doFinal(reto);
    }

    /** La clave pública como la guarda Android: número de palabras, -1/n, n, R² y exponente, todo del revés. */
    static String publica(RSAPublicKey k) {
        BigInteger n = k.getModulus(), palabra = BigInteger.ONE.shiftLeft(32);
        ByteBuffer b = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(64);
        b.putInt(palabra.subtract(n.modInverse(palabra)).intValue());
        for (BigInteger x : new BigInteger[] {n, BigInteger.ONE.shiftLeft(4096).mod(n)})
            for (int i = 0; i < 64; i++) b.putInt(x.shiftRight(32 * i).intValue());
        b.putInt(k.getPublicExponent().intValue());
        return Base64.getEncoder().encodeToString(b.array());
    }

    /** Hace una orden y devuelve todo lo que escribe. */
    String orden(String que, int segundos) throws IOException {
        s.setSoTimeout(segundos * 1000);
        int mio = ++canal, suyo = 0;
        mandar(OPEN, mio, 0, ("shell:" + que + "\0").getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream r = new ByteArrayOutputStream();
        while (true) {
            Mensaje m = leer();
            // Puede quedar en camino algo de una orden anterior.
            if (m.dos != mio) continue;
            if (m.orden == OKAY) suyo = m.uno;
            else if (m.orden == WRTE) {
                r.write(m.datos);
                if (r.size() > 8 << 20) throw new IOException("Demasiado largo");
                mandar(OKAY, mio, m.uno, new byte[0]);
            } else if (m.orden == CLSE) {
                if (suyo == 0) throw new IOException("La tele no acepta la orden");
                mandar(CLSE, mio, suyo, new byte[0]);
                return r.toString("UTF-8").replace("\r", "");
            }
        }
    }

    private void mandar(int orden, int uno, int dos, byte[] datos) throws IOException { mandar(out, orden, uno, dos, datos); }

    static void mandar(OutputStream out, int orden, int uno, int dos, byte[] datos) throws IOException {
        int suma = 0;
        for (byte x : datos) suma += x & 0xff;
        ByteBuffer b = ByteBuffer.allocate(24 + datos.length).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(orden).putInt(uno).putInt(dos).putInt(datos.length).putInt(suma).putInt(~orden).put(datos);
        out.write(b.array());
        out.flush();
    }

    private Mensaje leer() throws IOException { return leer(in); }

    static Mensaje leer(DataInputStream in) throws IOException {
        byte[] c = new byte[24];
        in.readFully(c);
        ByteBuffer b = ByteBuffer.wrap(c).order(ByteOrder.LITTLE_ENDIAN);
        Mensaje m = new Mensaje();
        m.orden = b.getInt();
        m.uno = b.getInt();
        m.dos = b.getInt();
        int largo = b.getInt();
        b.getInt();
        if (b.getInt() != ~m.orden || largo < 0 || largo > 1 << 20) throw new IOException("Respuesta desconocida");
        m.datos = new byte[largo];
        in.readFully(m.datos);
        return m;
    }

    @Override public void close() {
        try { s.close(); } catch (IOException e) { /* ya estaba cerrada */ }
    }
}
