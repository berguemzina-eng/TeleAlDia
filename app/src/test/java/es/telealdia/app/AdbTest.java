package es.telealdia.app;

import static org.junit.Assert.*;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Cipher;
import org.junit.BeforeClass;
import org.junit.Test;

public class AdbTest {
    static KeyPair llave;

    @BeforeClass public static void crear() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        llave = g.generateKeyPair();
    }

    private static BigInteger numero(ByteBuffer b, int en) {
        BigInteger r = BigInteger.ZERO;
        for (int i = 63; i >= 0; i--) r = r.shiftLeft(32).or(BigInteger.valueOf(b.getInt(en + 4 * i) & 0xffffffffL));
        return r;
    }

    @Test public void clavePublicaComoLaGuardaAndroid() {
        RSAPublicKey k = (RSAPublicKey) llave.getPublic();
        ByteBuffer b = ByteBuffer.wrap(Base64.getDecoder().decode(Adb.publica(k))).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(524, b.capacity());
        assertEquals(64, b.getInt(0));
        assertEquals(k.getModulus(), numero(b, 8));
        assertEquals(BigInteger.ONE.shiftLeft(4096).mod(k.getModulus()), numero(b, 264));
        assertEquals(-1, b.getInt(4) * b.getInt(8));
        assertEquals(65537, b.getInt(520));
    }

    /** Una tele de mentira que hace lo que Android: reta, rechaza la firma, pregunta y luego obedece. */
    private static Thread tele(ServerSocket ss, boolean conocida, boolean acepta) {
        Thread t = new Thread(() -> {
            try (Socket s = ss.accept()) {
                DataInputStream in = new DataInputStream(s.getInputStream());
                OutputStream out = s.getOutputStream();
                assertEquals(Adb.CNXN, Adb.leer(in).orden);
                byte[] reto = new byte[20];
                Arrays.fill(reto, (byte) 0x85);
                Adb.mandar(out, Adb.AUTH, 1, 0, reto);
                Adb.Mensaje m = Adb.leer(in);
                Cipher c = Cipher.getInstance("RSA/ECB/PKCS1Padding");
                c.init(Cipher.DECRYPT_MODE, llave.getPublic());
                byte[] f = c.doFinal(m.datos);
                if (m.uno != 2 || f.length != 35 || !Arrays.equals(reto, Arrays.copyOfRange(f, 15, 35))) return;
                if (!conocida) {
                    Adb.mandar(out, Adb.AUTH, 1, 0, reto);
                    m = Adb.leer(in);
                    if (m.uno != 3 || !new String(m.datos).endsWith(" telealdia@tele\0") || !acepta) { Thread.sleep(1500); return; }
                }
                Adb.mandar(out, Adb.CNXN, 0x01000000, 4096, "device::\0".getBytes());
                while (true) {
                    m = Adb.leer(in);
                    if (m.orden != Adb.OPEN) continue;
                    String que = new String(m.datos);
                    int mio = 70 + m.uno, suyo = m.uno;
                    if (que.equals("shell:nada\0")) { Adb.mandar(out, Adb.CLSE, 0, suyo, new byte[0]); continue; }
                    Adb.mandar(out, Adb.OKAY, mio, suyo, new byte[0]);
                    for (String x : new String[] {"Suc", "cess ñ\r\n"}) {
                        Adb.mandar(out, Adb.WRTE, mio, suyo, x.getBytes("UTF-8"));
                        m = Adb.leer(in);
                        if (m.orden != Adb.OKAY || m.uno != suyo || m.dos != mio) return;
                    }
                    Adb.mandar(out, Adb.CLSE, mio, suyo, new byte[0]);
                }
            } catch (Exception e) { /* se acabó la prueba */ }
        });
        t.start();
        return t;
    }

    @Test public void conocidaObedece() throws Exception {
        try (ServerSocket ss = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            tele(ss, true, true);
            try (Adb a = Adb.abrir("127.0.0.1", ss.getLocalPort(), llave, false, 1000)) {
                assertEquals("Success ñ\n", a.orden("pm clear x", 5));
                assertEquals("Success ñ\n", a.orden("pm clear y", 5));
                try { a.orden("nada", 5); fail(); } catch (IOException e) { /* bien */ }
            }
        }
    }

    @Test public void preguntaSoloSiSePide() throws Exception {
        try (ServerSocket ss = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            tele(ss, false, true);
            try { Adb.abrir("127.0.0.1", ss.getLocalPort(), llave, false, 1000); fail(); } catch (Adb.SinPermiso e) { /* bien */ }
            tele(ss, false, true);
            Adb.abrir("127.0.0.1", ss.getLocalPort(), llave, true, 1000).close();
            tele(ss, false, false);
            try { Adb.abrir("127.0.0.1", ss.getLocalPort(), llave, true, 700); fail(); } catch (Adb.SinPermiso e) { /* nadie aceptó */ }
        }
    }

    @Test public void memoriaDeCadaApp() {
        Map<String, Long> m = Limpieza.leerMemoria("time,1,2\nproc,fore,com.uno,12,2048,N/A,a\r\nproc,cached,com.uno:web,13,1024,0,e\nproc,native,surfaceflinger,3,x\noom,cached,9\n");
        assertEquals((Long) (3072L << 10), m.get("com.uno"));
        assertEquals(1, m.size());
    }

    @Test public void ordenes() {
        Limpieza.App a = new Limpieza.App(), b = new Limpieza.App();
        a.nombre = "a"; a.programa = 10; a.memoria = 5; a.ultima = 100;
        b.nombre = "b"; b.programa = 5; b.datos = 20; b.memoria = 1; b.ultima = 0;
        java.util.List<Limpieza.App> l = new java.util.ArrayList<>(Arrays.asList(a, b));
        Limpieza.ordenar(l, 0); assertSame(b, l.get(0));
        Limpieza.ordenar(l, 1); assertSame(a, l.get(0));
        Limpieza.ordenar(l, 2); assertSame(b, l.get(0));
    }
}
