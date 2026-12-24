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

    private static long ms(String s) { return OffsetDateTime.parse(s).toInstant().toEpochMilli(); }
}
