package es.telealdia.app;

import java.nio.file.*;
import java.security.*;
import java.security.interfaces.*;
import java.security.spec.*;
import java.util.Base64;

/** Prueba Adb.java contra el adbd de verdad de la tele virtual, con la clave que ya conoce. */
public class AdbReal {
    public static void main(String[] a) throws Exception {
        String pem = new String(Files.readAllBytes(Paths.get(System.getProperty("user.home"), ".android/adbkey"))).replaceAll("-----[^-]+-----|\\s", "");
        KeyFactory k = KeyFactory.getInstance("RSA");
        RSAPrivateCrtKey p = (RSAPrivateCrtKey) k.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
        KeyPair llave = new KeyPair(k.generatePublic(new RSAPublicKeySpec(p.getModulus(), p.getPublicExponent())), p);
        try (Adb c = Adb.abrir("127.0.0.1", 5555, llave, false, 1000)) {
            System.out.println("REAL conectado: " + c.orden("getprop ro.build.version.release; id -un", 20).trim().replace("\n", " "));
            System.out.println("REAL largo: " + c.orden("logcat -d -t 12000 | head -c 1500000", 60).length());
            String m = c.orden("dumpsys -t 40 meminfo -c", 60);
            System.out.println("REAL memoria: " + m.lines().filter(x -> x.startsWith("proc,")).limit(3).reduce("", (x, y) -> x + " | " + y));
            System.out.println("REAL vacia: [" + c.orden("true", 10) + "] mala: " + c.orden("pm clear no.existe", 20).trim());
        }
    }
}
