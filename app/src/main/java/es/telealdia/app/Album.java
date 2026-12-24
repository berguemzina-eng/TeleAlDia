package es.telealdia.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Tus fotos a pantalla completa, una tras otra, con su nombre. OK las para; con las flechas se pasa a otra. */
public class Album extends Activity {
    static final String DESDE = "desde";
    private static final int PASO = 8000;
    private final ExecutorService hilo = Executors.newSingleThreadExecutor();
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable siguiente = () -> ir(1);
    private File[] fotos;
    private int n;
    private boolean parado;
    private FrameLayout raiz;
    private View hoja;
    private TextView nombre, pausa;

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Idioma.envolver(c)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.cargar(this);
        fotos = Fotos.lista(this);
        if (fotos.length == 0) { finish(); return; }
        n = Math.max(0, Math.min(fotos.length - 1, getIntent().getIntExtra(DESDE, 0)));
        raiz = new FrameLayout(this);
        raiz.setBackgroundColor(Color.BLACK);
        raiz.setFocusable(true);
        Idioma.orientar(raiz);
        nombre = new TextView(this);
        nombre.setTextSize(26);
        nombre.setTextColor(Color.WHITE);
        nombre.setGravity(Gravity.CENTER);
        nombre.setPadding(dp(48), dp(50), dp(48), dp(30));
        nombre.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0, 0xC8000000}));
        pausa = new TextView(this);
        pausa.setText(Idioma.t("En pausa"));
        pausa.setTextSize(16);
        pausa.setTextColor(Color.WHITE);
        pausa.setPadding(dp(14), dp(7), dp(14), dp(7));
        pausa.setBackground(Estilo.caja(this, 0x99000000));
        pausa.setVisibility(View.GONE);
        raiz.addView(nombre, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        p.topMargin = dp(27);
        p.setMarginEnd(dp(48));
        raiz.addView(pausa, p);
        setContentView(raiz);
        raiz.requestFocus();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ir(0);
    }

    private void ir(int paso) {
        reloj.removeCallbacks(siguiente);
        n = Math.floorMod(n + paso, fotos.length);
        final File f = fotos[n];
        final int esta = n;
        hilo.execute(() -> {
            final Bitmap[] b = Fondos.album(f, 1920, 1080);
            runOnUiThread(() -> {
                if (isDestroyed() || esta != n) return;
                if (b != null) poner(b, Fotos.nombreDe(this, f));
                if (!parado) reloj.postDelayed(siguiente, PASO);
            });
        });
    }

    private void poner(Bitmap[] b, String texto) {
        FrameLayout h = new FrameLayout(this);
        ImageView detras = new ImageView(this), foto = new ImageView(this);
        detras.setImageBitmap(b[0]);
        detras.setScaleType(ImageView.ScaleType.CENTER_CROP);
        foto.setImageBitmap(b[1]);
        foto.setScaleType(ImageView.ScaleType.FIT_CENTER);
        h.addView(detras, new FrameLayout.LayoutParams(-1, -1));
        h.addView(foto, new FrameLayout.LayoutParams(-1, -1));
        final View antes = hoja;
        hoja = h;
        h.setAlpha(0f);
        raiz.addView(h, antes == null ? 0 : raiz.indexOfChild(antes) + 1, new FrameLayout.LayoutParams(-1, -1));
        h.animate().alpha(1f).setDuration(600).withEndAction(() -> { if (antes != null) raiz.removeView(antes); }).start();
        nombre.setText(texto);
        nombre.setVisibility(texto.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override public boolean onKeyDown(int tecla, KeyEvent e) {
        boolean ar = Idioma.derechaAIzquierda();
        switch (tecla) {
            case KeyEvent.KEYCODE_DPAD_RIGHT: ir(ar ? -1 : 1); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: ir(ar ? 1 : -1); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                parado = !parado;
                pausa.setVisibility(parado ? View.VISIBLE : View.GONE);
                reloj.removeCallbacks(siguiente);
                if (!parado) reloj.postDelayed(siguiente, 1000);
                return true;
            default: return super.onKeyDown(tecla, e);
        }
    }

    @Override protected void onStop() {
        reloj.removeCallbacks(siguiente);
        super.onStop();
    }

    @Override protected void onRestart() {
        super.onRestart();
        if (!parado) reloj.postDelayed(siguiente, 2000);
    }

    @Override protected void onDestroy() {
        reloj.removeCallbacksAndMessages(null);
        hilo.shutdown();
        super.onDestroy();
    }

    private int dp(int n) { return Estilo.dp(this, n); }
}
