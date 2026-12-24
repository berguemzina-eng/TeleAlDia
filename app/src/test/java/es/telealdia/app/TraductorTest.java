package es.telealdia.app;

import static org.junit.Assert.*;

import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;

public class TraductorTest {
    private static final String ARCHIVO = "src/main/assets/ar.tsv";

    private static Traductor arabe() throws Exception {
        return new Traductor(new InputStreamReader(new FileInputStream(ARCHIVO), StandardCharsets.UTF_8));
    }

    private static int huecos(String s) { return s.split("\\{n?\\}", -1).length - 1; }

    @Test public void cadaLineaEstaCompleta() throws Exception {
        for (String l : Files.readAllLines(Paths.get(ARCHIVO), StandardCharsets.UTF_8)) {
            String[] p = l.split("\t", -1);
            assertEquals(l, 2, p.length);
            assertFalse(l, p[1].trim().isEmpty());
            assertTrue(l, huecos(p[1]) <= huecos(p[0]));
        }
    }

    @Test public void traduceTextosCompuestos() throws Exception {
        Traductor t = arabe();
        assertEquals("آخر بحث: منذ 3 أيام", t.traducir("Se buscó hace 3 días"));
        assertEquals("الرمز السري لفتح الإعدادات", t.traducir("PIN para abrir Ajustes"));
        assertEquals("توقف البحث. تعذّر فحص 2.", t.traducir("Búsqueda parada. No se pudieron comprobar 2."));
        assertEquals("Netflix", t.traducir("Netflix"));
        // Los nombres que escribe el usuario no se tocan, ni solos ni dentro de una frase.
        assertEquals("Canal de prueba", t.traducir("\u0001Canal de prueba\u0002"));
        assertEquals("A. B de C، برمز سري", t.traducir("\u0001A. B de C\u0002, con PIN"));
        assertEquals("الرمز السري لفتح Canal de prueba", t.traducir("PIN para abrir \u0001Canal de prueba\u0002"));
    }
}
