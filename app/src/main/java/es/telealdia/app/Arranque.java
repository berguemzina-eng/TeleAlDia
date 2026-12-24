package es.telealdia.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.UserManager;

/** Despierta la app cuanto antes al arrancar la tele. El trabajo lo hace {@link Encendido}. */
public class Arranque extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (c.getSystemService(UserManager.class).isUserUnlocked()) Encendido.arranque(c.getApplicationContext());
    }
}
