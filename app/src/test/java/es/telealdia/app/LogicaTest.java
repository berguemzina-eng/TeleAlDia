package es.telealdia.app;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class LogicaTest {
    static final String[] TV32 = {"armeabi-v7a", "armeabi"};
    static final String[] TV64 = {"arm64-v8a", "armeabi-v7a", "armeabi"};

    @Test public void versiones() {
        assertTrue(Logica.comparar("1.9", "v1.10.0") < 0);
        assertEquals(0, (int) Logica.comparar("12.1", "v12.1.0"));
        assertTrue(Logica.comparar("2.0-beta", "1.9.9") > 0);
        assertTrue(Logica.comparar("1.20261223235959999", "1.2") > 0);
        assertNull(Logica.comparar("1.0", "latest"));
        assertNull(Logica.comparar(null, "1.0"));
    }

    @Test public void eligeApkDeSuProcesador() {
        List<String> n = Arrays.asList("app-x86.apk", "app-arm64-v8a.apk", "app-armeabi-v7a.apk", "app-universal.apk", "app.aab");
        assertEquals(Arrays.asList(2, 3), Logica.ordenarApks(n, TV32));
        assertEquals(Arrays.asList(1, 2, 3), Logica.ordenarApks(n, TV64));
    }

    @Test public void prefiereVersionDeTele() {
        assertEquals(Arrays.asList(1, 0), Logica.ordenarApks(Arrays.asList("app-mobile.apk", "app-tv.apk"), TV32));
    }

    @Test public void librerias() {
        assertTrue(Logica.abiCompatible(Arrays.asList("classes.dex"), TV32));
        assertFalse(Logica.abiCompatible(Arrays.asList("lib/arm64-v8a/a.so"), TV32));
        assertTrue(Logica.abiCompatible(Arrays.asList("lib/x86/a.so", "lib/armeabi-v7a/a.so"), TV32));
    }

    @Test public void repos() {
        assertEquals("a-b/c.d", Logica.normalizarRepo(" https://github.com/a-b/c.d/releases "));
        assertEquals("a/b", Logica.normalizarRepo("a/b.git"));
        assertEquals("a/b", Logica.normalizarRepo("GitHub.com/a/b"));
        assertNull(Logica.normalizarRepo("hola"));
        assertNull(Logica.normalizarRepo("https://otra.com/a/b"));
    }
}
