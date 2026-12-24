package es.telealdia.app;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import java.util.function.IntConsumer;

/** Avisa de si la tele tiene internet mientras Mi pantalla está a la vista. */
final class Conexion {
    static final int SIN = 0, WIFI = 1, CABLE = 2;
    private static final int ESPERA = 6000;   // un corte más breve no se cuenta

    private final ConnectivityManager cm;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final IntConsumer aviso;
    private ConnectivityManager.NetworkCallback oido;

    Conexion(Context c, IntConsumer aviso) {
        cm = c.getSystemService(ConnectivityManager.class);
        this.aviso = aviso;
    }

    void escuchar() {
        if (oido != null) return;
        oido = new ConnectivityManager.NetworkCallback() {
            @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities c) {
                boolean cable = c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
                cambia(!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ? SIN : cable ? CABLE : WIFI);
            }

            @Override public void onLost(Network n) { cambia(SIN); }
        };
        cambia(SIN);   // si no hay ninguna red, Android no avisa de nada
        cm.registerDefaultNetworkCallback(oido, h);
    }

    void callar() {
        if (oido == null) return;
        cm.unregisterNetworkCallback(oido);
        oido = null;
        h.removeCallbacksAndMessages(null);
    }

    private void cambia(int estado) {
        h.removeCallbacksAndMessages(null);
        if (estado != SIN) aviso.accept(estado);
        else h.postDelayed(() -> aviso.accept(SIN), ESPERA);
    }
}
