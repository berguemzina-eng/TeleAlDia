package es.telealdia.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Build;
import android.os.PowerManager;
import android.widget.Toast;
import java.util.Locale;

/** Los dos temporizadores: el de cocina, que pita, y el de dormir, que para lo que suena. */
final class Cuenta {
    private Cuenta() {}

    static final String COCINA = "cocina", DORMIR = "dormir";
    static final int MAXIMO = 12 * 60;
    private static final long AVISO = 60000, TARDE = 10 * 60000;

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("cuenta", Context.MODE_PRIVATE); }

    /** Milisegundos que faltan, o 0 si no está puesto. */
    static long queda(Context c, String cual) { return Math.max(0, prefs(c).getLong(cual, 0) - System.currentTimeMillis()); }

    /** Con 0 minutos se quita. */
    static void poner(Context c, String cual, int minutos) {
        SharedPreferences.Editor e = prefs(c).edit();
        if (minutos <= 0) e.remove(cual);
        else e.putLong(cual, System.currentTimeMillis() + Math.min(MAXIMO, minutos) * 60000L);
        if (cual.equals(DORMIR)) e.remove("avisado");
        e.apply();
        programar(c);
    }

    static String reloj(long ms) {
        long s = (ms + 999) / 1000;
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60);
    }

    static void programar(Context c) {
        long ahora = System.currentTimeMillis(), a = prefs(c).getLong(COCINA, 0), b = prefs(c).getLong(DORMIR, 0);
        long toca = a > 0 ? a : Long.MAX_VALUE;
        if (b > 0) toca = Math.min(toca, !prefs(c).getBoolean("avisado", false) && b - AVISO > ahora ? b - AVISO : b);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 10, new Intent(c, Timbre.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (toca == Long.MAX_VALUE) { am.cancel(p); return; }
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExact(AlarmManager.RTC, toca, p);
        else am.set(AlarmManager.RTC, toca, p);
    }

    static synchronized void revisar(Context c) {
        long ahora = System.currentTimeMillis(), a = prefs(c).getLong(COCINA, 0), b = prefs(c).getLong(DORMIR, 0);
        boolean encendida = c.getSystemService(PowerManager.class).isInteractive();
        if (a > 0 && ahora >= a) {
            prefs(c).edit().remove(COCINA).apply();
            if (encendida && ahora - a < TARDE && !Aviso.mostrar(c, "Temporizador", Idioma.t("Se acabó el tiempo"), true))
                Idioma.aviso(c, "Se acabó el tiempo", Toast.LENGTH_LONG);
        }
        if (b > 0 && ahora >= b) {
            prefs(c).edit().remove(DORMIR).remove("avisado").apply();
            if (encendida && ahora - b < TARDE) dormir(c);
        } else if (b > 0 && b - ahora <= AVISO + 2000 && !prefs(c).getBoolean("avisado", false)) {
            prefs(c).edit().putBoolean("avisado", true).apply();
            Idioma.aviso(c, "La tele se para en 1 minuto.", Toast.LENGTH_LONG);
        }
        programar(c);
    }

    /** Pide el sonido, con lo que las demás apps se callan, y tapa la pantalla con un reloj muy oscuro. */
    @SuppressWarnings("deprecation")
    private static void dormir(Context c) {
        c.getSystemService(AudioManager.class).requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        if (!Mando.sePuede(c)) { Idioma.aviso(c, "Hora de dormir", Toast.LENGTH_LONG); return; }
        try {
            Encendido.elegido = true;
            c.startActivity(new Intent(c, Reposo.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) { /* Android no lo permite: al menos queda en silencio */ }
    }
}
