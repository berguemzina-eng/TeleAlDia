package es.telealdia.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Una foto recién enviada del móvil, a pantalla completa. No se guarda: el archivo se borra al leerlo. */
public class Vistazo extends Activity {
    private static final int DURA = 10 * 60000;
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final ExecutorService hilo = Executors.newSingleThreadExecutor();
    private ImageView detras, foto;
    private TextView pista;

    static Intent abrir(Context c, File f) {
        return new Intent(c, Vistazo.class).putExtra("foto", f.getPath()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Idioma.envolver(c)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.cargar(this);
        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(Color.BLACK);
        raiz.setFocusable(true);
        Idioma.orientar(raiz);
        detras = new ImageView(this);
        detras.setScaleType(ImageView.ScaleType.CENTER_CROP);
        raiz.addView(detras, new FrameLayout.LayoutParams(-1, -1));
        foto = new ImageView(this);
        foto.setScaleType(ImageView.ScaleType.FIT_CENTER);
        raiz.addView(foto, new FrameLayout.LayoutParams(-1, -1));
        pista = new TextView(this);
        pista.setText(Idioma.t("Pulsa OK para quitarla"));
        pista.setTextSize(16);
        pista.setTextColor(Color.WHITE);
        pista.setPadding(Estilo.dp(this, 14), Estilo.dp(this, 7), Estilo.dp(this, 14), Estilo.dp(this, 7));
        pista.setBackground(Estilo.caja(this, 0x99000000));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        p.bottomMargin = Estilo.dp(this, 30);
        raiz.addView(pista, p);
        setContentView(raiz);
        raiz.requestFocus();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        leer(getIntent());
    }

    /** Llega otra foto con una ya puesta: la cambia. */
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        leer(i);
    }

    private void leer(Intent i) {
        final String ruta = i.getStringExtra("foto");
        if (ruta == null) { finish(); return; }
        hilo.execute(() -> {
            File f = new File(ruta);
            final Bitmap[] b = Fondos.album(f, 1920, 1080);
            f.delete();
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (b == null) { finish(); return; }
                detras.setImageBitmap(b[0]);
                foto.setImageBitmap(b[1]);
                pista.setVisibility(TextView.VISIBLE);
                reloj.removeCallbacksAndMessages(null);
                reloj.postDelayed(() -> pista.setVisibility(TextView.GONE), 5000);
                reloj.postDelayed(this::finish, DURA);
            });
        });
    }

    @Override public boolean onKeyDown(int tecla, KeyEvent e) {
        if (tecla == KeyEvent.KEYCODE_VOLUME_DOWN || tecla == KeyEvent.KEYCODE_VOLUME_UP || tecla == KeyEvent.KEYCODE_POWER) return super.onKeyDown(tecla, e);
        finish();
        return true;
    }

    @Override protected void onStop() {
        super.onStop();
        finish();
    }

    @Override protected void onDestroy() {
        reloj.removeCallbacksAndMessages(null);
        hilo.shutdown();
        super.onDestroy();
    }
}
