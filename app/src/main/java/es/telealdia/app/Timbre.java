package es.telealdia.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Suena cuando llega la hora de un recordatorio, una cita, una app o un temporizador. */
public class Timbre extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { revisar(c); }

    /** El último en salir queda encima: primero la app, que espera a que se cierren los avisos. */
    static void revisar(Context c) {
        Ninos.latir(c);
        Aperturas.revisar(c);
        Citas.revisar(c);
        Recordatorios.revisar(c);
        Cuenta.revisar(c);
    }

    static void programar(Context c) {
        Ninos.latir(c);
        Aperturas.programar(c);
        Citas.programar(c);
        Recordatorios.programar(c);
        Cuenta.programar(c);
    }

    /** Cada cosa tiene su número. Con Long.MAX_VALUE se quita la alarma. */
    static void poner(Context c, int cual, long cuando) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, cual, new Intent(c, Timbre.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (cuando == Long.MAX_VALUE) { am.cancel(p); return; }
        // RTC no despierta la tele: con la pantalla apagada se espera a que la enciendan.
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExact(AlarmManager.RTC, cuando, p);
        else am.set(AlarmManager.RTC, cuando, p);
    }
}
