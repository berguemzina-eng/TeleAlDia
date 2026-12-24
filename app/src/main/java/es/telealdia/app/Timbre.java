package es.telealdia.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Suena cuando llega la hora de un recordatorio o de un temporizador. */
public class Timbre extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Recordatorios.revisar(c);
        Cuenta.revisar(c);
    }
}
