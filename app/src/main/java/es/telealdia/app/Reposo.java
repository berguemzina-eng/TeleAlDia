package es.telealdia.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextClock;

/** Pantalla casi negra del temporizador de dormir. No impide que la tele se apague sola. Cualquier tecla la quita. */
public class Reposo extends Activity {
    private static final int[] SITIOS = {Gravity.CENTER, Gravity.TOP | Gravity.START, Gravity.BOTTOM | Gravity.END,
            Gravity.TOP | Gravity.END, Gravity.BOTTOM | Gravity.START};
    private final Handler h = new Handler(Looper.getMainLooper());
    private TextClock reloj;
    private int vuelta;

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Idioma.envolver(c)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(Color.BLACK);
        reloj = new TextClock(this);
        reloj.setFormat24Hour("HH:mm");
        reloj.setFormat12Hour("HH:mm");
        reloj.setTextSize(40);
        reloj.setTextColor(0xFF3A3A3A);
        raiz.addView(reloj);
        setContentView(raiz);
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = .01f;
        getWindow().setAttributes(p);
        mover();
    }

    private void mover() {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, SITIOS[vuelta++ % SITIOS.length]);
        p.leftMargin = p.rightMargin = p.topMargin = p.bottomMargin = Estilo.dp(this, 60);
        reloj.setLayoutParams(p);
        h.postDelayed(this::mover, 60000);
    }

    @Override public boolean onKeyDown(int tecla, KeyEvent e) {
        if (tecla == KeyEvent.KEYCODE_VOLUME_DOWN || tecla == KeyEvent.KEYCODE_VOLUME_UP || tecla == KeyEvent.KEYCODE_POWER) return super.onKeyDown(tecla, e);
        finish();
        return true;
    }

    @Override protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
