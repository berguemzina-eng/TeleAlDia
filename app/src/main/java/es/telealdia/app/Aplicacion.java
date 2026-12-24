package es.telealdia.app;

import android.app.Application;

public class Aplicacion extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Encendido.vigilar(this);
    }
}
