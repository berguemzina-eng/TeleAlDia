package es.telealdia.app;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.os.UserManager;

public class Aplicacion extends Application {
    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        Idioma.asegurar();
    }

    @Override public void onCreate() {
        super.onCreate();
        Fallos.vigilar(this);
        if (getSystemService(UserManager.class).isUserUnlocked()) { Encendido.vigilar(this); return; }
        // Recién encendida, Android aún no deja leer los datos de las apps: se espera a que lo permita.
        registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                unregisterReceiver(this);
                Encendido.vigilar(Aplicacion.this);
            }
        }, new IntentFilter(Intent.ACTION_USER_UNLOCKED));
    }
}
