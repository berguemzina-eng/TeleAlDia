package es.telealdia.app;

import static org.junit.Assert.*;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.junit.Test;

public class NovedadesTest {
    @Test public void enlaces() {
        assertEquals("https://youtube.com/@canal", Enlaces.limpiar(" youtube.com/@canal "));
        assertEquals("https://youtu.be/abc?si=1", Enlaces.limpiar("Mira esto https://youtu.be/abc?si=1 ahora"));
        assertEquals("https://a.es/x", Enlaces.limpiar("http://a.es/x"));
        for (String malo : new String[] {null, "", "hola", "javascript:alert(1)", "intent://x#Intent;end", "ftp://a.es", "https://u:p@a.es", "file:///sdcard"})
            assertNull(malo, Enlaces.limpiar(malo));
    }

    @Test public void fiestas() {
        assertEquals(Hijri.RAMADAN, Hijri.ocasion(1, 9));
        assertEquals(Hijri.FITR, Hijri.ocasion(3, 10));
        assertEquals(Hijri.NADA, Hijri.ocasion(4, 10));
        assertEquals(Hijri.NADA, Hijri.ocasion(9, 12));
        assertEquals(Hijri.ADHA, Hijri.ocasion(10, 12));
    }

    @Test public void proximoRecordatorio() {
        ZoneId z = ZoneId.of("Europe/Madrid");
        assertEquals(ms("2026-12-24T22:30:00+01:00"), Recordatorios.proxima(22, 30, ms("2026-12-24T22:00:00+01:00"), z));
        assertEquals(ms("2026-12-25T22:00:00+01:00"), Recordatorios.proxima(22, 0, ms("2026-12-24T22:00:00+01:00"), z));
        // El día del cambio de hora sigue siendo a la misma hora de reloj.
        assertEquals(ms("2027-03-28T08:00:00+02:00"), Recordatorios.proxima(8, 0, ms("2027-03-27T08:00:00+01:00"), z));
    }

    @Test public void wifiDeInvitados() {
        assertEquals("WIFI:T:WPA;S:Casa\\;1;P:a\\:b\\\\c\\,d12;;", Invitados.texto("Casa;1", "a:b\\c,d12"));
        assertTrue(Invitados.vale("Casa", "12345678"));
        assertTrue(Invitados.vale("Abierta", ""));
        assertFalse(Invitados.vale("Casa", "corta"));
        assertFalse(Invitados.vale("", "12345678"));
        assertFalse(Invitados.vale("un nombre de wifi bastante largo", "12345678901234567890123456789012345678901234567890123456789012"));
    }

    @Test public void cumples() {
        assertTrue(Cumples.existe(29, 2));
        assertFalse(Cumples.existe(31, 4));
        assertFalse(Cumples.existe(1, 13));
        assertTrue(Cumples.toca(29, 2, java.time.LocalDate.of(2027, 2, 28)));
        assertFalse(Cumples.toca(29, 2, java.time.LocalDate.of(2028, 2, 28)));
        assertTrue(Cumples.toca(29, 2, java.time.LocalDate.of(2028, 2, 29)));
    }

    @Test public void relojDeCuenta() {
        assertEquals("05:00", Cuenta.reloj(300000));
        assertEquals("1:30:00", Cuenta.reloj(5400000));
        assertEquals("00:01", Cuenta.reloj(1));
    }

    @Test public void avisosDeCitas() {
        ZoneId z = ZoneId.of("Europe/Madrid");
        java.time.LocalDate d = java.time.LocalDate.of(2026, 12, 28);
        java.time.LocalTime once = java.time.LocalTime.of(11, 30), ocho = java.time.LocalTime.of(8, 0);
        assertArrayEquals(new long[] {ms("2026-12-27T19:00:00+01:00"), ms("2026-12-28T00:00:00+01:00")}, Citas.ventana(d, once, 0, z));
        assertArrayEquals(new long[] {ms("2026-12-28T09:00:00+01:00"), ms("2026-12-28T10:30:00+01:00")}, Citas.ventana(d, once, 1, z));
        assertArrayEquals(new long[] {ms("2026-12-28T10:30:00+01:00"), ms("2026-12-28T11:30:00+01:00")}, Citas.ventana(d, once, 2, z));
        // A las ocho ya no hay aviso de las nueve; sin hora no hay aviso de una hora antes.
        assertNull(Citas.ventana(d, ocho, 1, z));
        assertNull(Citas.ventana(d, null, 2, z));
        assertArrayEquals(new long[] {ms("2026-12-28T09:00:00+01:00"), ms("2026-12-29T00:00:00+01:00")}, Citas.ventana(d, null, 1, z));
    }

    @Test public void silencioPorLaNoche() {
        assertTrue(Silencio.en(23, 22, 7));
        assertTrue(Silencio.en(6, 22, 7));
        assertFalse(Silencio.en(7, 22, 7));
        assertFalse(Silencio.en(21, 22, 7));
        assertTrue(Silencio.en(14, 13, 16));
        assertFalse(Silencio.en(16, 13, 16));
    }

    @Test public void tiempoDeLosNinos() {
        assertEquals(60000, Ninos.gastado(1000000, 1060000));
        assertEquals(0, Ninos.gastado(0, 1060000));
        assertEquals(0, Ninos.gastado(1060000, 1000000));
        assertEquals(0, Ninos.gastado(1000000, 1000000 + 3600000));
    }

    @Test public void difuminadoNoCambiaUnColorLiso() {
        int[] a = new int[12], b = new int[12];
        java.util.Arrays.fill(a, 0xFF336699);
        Fondos.promediar(a, b, 4, 3, 5);
        assertArrayEquals(a, b);
        a = new int[] {0xFF000000, 0xFF000000, 0xFF000000, 0xFFFFFFFF, 0xFF000000, 0xFF000000};
        b = new int[6];
        Fondos.promediar(a, b, 3, 2, 1);
        // Girado: columna 0 de la fila 1 queda en la posición 1.
        assertEquals(0xFFAAAAAA, b[1]);
    }

    @Test public void fallosGuardaLosUltimos() {
        String t = Fallos.juntar("nuevo", new String[] {"1", "2", "3", "4", "5"});
        assertTrue(t.startsWith("nuevo") && t.endsWith("4"));
    }

    private static long ms(String s) { return OffsetDateTime.parse(s).toInstant().toEpochMilli(); }
}
