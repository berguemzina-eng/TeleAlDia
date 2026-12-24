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
import android.widget.VideoView;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Tus fotos una tras otra, con su nombre. OK las para; a los lados se pasa a otra; arriba y abajo cambian el tamaño. */
public class Album extends Activity {
    static final String DESDE = "desde";
    private static final int PASO = 8000;
    /** Parte de la pantalla que ocupa la foto. */
    private static final float[] TAMANOS = {.45f, .60f, .73f, 1f};
    private final ExecutorService hilo = Executors.newSingleThreadExecutor();
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable siguiente = () -> ir(1);
    private File[] fotos;
    private int n;
    private boolean parado;
    private int tamano;
    private int ancho, alto;
    private FrameLayout marco;
    private VideoView video;
    private Musica musica;
    private final Runnable callar = () -> chivato("");
    private FrameLayout raiz;
    private View hoja;
    private TextView nombre, pausa;

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Idioma.envolver(c)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.cargar(this);
        fotos = Fotos.todo(this);
        musica = new Musica(this);
        if (fotos.length == 0) { finish(); return; }
        n = Math.max(0, Math.min(fotos.length - 1, getIntent().getIntExtra(DESDE, 0)));
        tamano = Math.max(0, Math.min(TAMANOS.length - 1, Estilo.prefs(this).getInt("album", 1)));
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
        chivato("▲▼ Tamaño  ·  OK Pausa");
        reloj.postDelayed(callar, 6000);
        ir(0);
    }

    /** Texto pequeño de la esquina. Si no hay nada que decir, solo avisa de la pausa. */
    private void chivato(String t) {
        if (t.isEmpty() && parado) t = "En pausa";
        pausa.setText(Idioma.t(t));
        pausa.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void cambiarTamano(int paso) {
        int nuevo = Math.max(0, Math.min(TAMANOS.length - 1, tamano + paso));
        if (nuevo != tamano) {
            tamano = nuevo;
            Estilo.prefs(this).edit().putInt("album", nuevo).apply();
            if (marco != null) enmarcar();
        }
        chivato("Tamaño " + (tamano + 1) + " de " + TAMANOS.length);
        reloj.removeCallbacks(callar);
        reloj.postDelayed(callar, 2500);
    }

    /** Da a la foto el tamaño elegido sin deformarla, con un borde blanco si no llena la pantalla. */
    private void enmarcar() {
        int w = getResources().getDisplayMetrics().widthPixels, h = getResources().getDisplayMetrics().heightPixels;
        float k = Math.min(w * TAMANOS[tamano] / ancho, h * TAMANOS[tamano] / alto);
        int borde = tamano == TAMANOS.length - 1 ? 0 : dp(5);
        marco.setPadding(borde, borde, borde, borde);
        marco.setBackgroundColor(borde == 0 ? Color.TRANSPARENT : 0xFFF5F2EC);
        marco.setLayoutParams(new FrameLayout.LayoutParams(Math.round(ancho * k) + 2 * borde,
                Math.round(alto * k) + 2 * borde, Gravity.CENTER));
    }

    private void ir(int paso) {
        reloj.removeCallbacks(siguiente);
        n = Math.floorMod(n + paso, fotos.length);
        final File f = fotos[n];
        final int esta = n;
        hilo.execute(() -> {
            final Bitmap[] b = Fondos.album(Fotos.esVideo(f) ? Fotos.mini(f) : f, 1920, 1080);
            runOnUiThread(() -> {
                if (isDestroyed() || esta != n) return;
                if (b != null) poner(b, Fotos.nombreDe(this, f), Fotos.esVideo(f) ? f : null);
                // El vídeo pasa al siguiente cuando termina.
                if (!parado && video == null) reloj.postDelayed(siguiente, PASO);
            });
        });
    }

    private void poner(Bitmap[] b, String texto, File pelicula) {
        if (video != null) video.stopPlayback();
        video = null;
        FrameLayout h = new FrameLayout(this);
        ImageView detras = new ImageView(this), foto = new ImageView(this);
        detras.setImageBitmap(b[0]);
        detras.setScaleType(ImageView.ScaleType.CENTER_CROP);
        foto.setImageBitmap(b[1]);
        foto.setScaleType(ImageView.ScaleType.FIT_CENTER);
        h.addView(detras, new FrameLayout.LayoutParams(-1, -1));
        marco = new FrameLayout(this);
        marco.addView(foto, new FrameLayout.LayoutParams(-1, -1));
        h.addView(marco, new FrameLayout.LayoutParams(-1, -1));
        ancho = b[1].getWidth();
        alto = b[1].getHeight();
        enmarcar();
        if (pelicula != null) proyectar(pelicula, foto); else if (!parado) musica.empezar();
        final View antes = hoja;
        hoja = h;
        h.setAlpha(0f);
        raiz.addView(h, antes == null ? 0 : raiz.indexOfChild(antes) + 1, new FrameLayout.LayoutParams(-1, -1));
        h.animate().alpha(1f).setDuration(600).withEndAction(() -> { if (antes != null) raiz.removeView(antes); }).start();
        nombre.setText(texto);
        nombre.setVisibility(texto.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void proyectar(File f, ImageView quieta) {
        musica.callar();
        final VideoView v = video = new VideoView(this);
        v.setFocusable(false);
        v.setOnPreparedListener(m -> {
            if (v != video) return;
            if (!parado) v.start();
            // La imagen fija se quita cuando ya hay vídeo debajo.
            reloj.postDelayed(() -> quieta.setVisibility(View.GONE), 350);
        });
        v.setOnCompletionListener(m -> { if (v == video) ir(1); });
        v.setOnErrorListener((m, a, b) -> {
            if (v != video) return true;
            video = null;
            chivato("La tele no puede con este vídeo");
            reloj.removeCallbacks(callar);
            reloj.postDelayed(callar, 4000);
            if (!parado) reloj.postDelayed(siguiente, 4000);
            return true;
        });
        marco.addView(v, 0, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        v.setVideoPath(f.getPath());
    }

    @Override public boolean onKeyDown(int tecla, KeyEvent e) {
        boolean ar = Idioma.derechaAIzquierda();
        switch (tecla) {
            case KeyEvent.KEYCODE_DPAD_RIGHT: ir(ar ? -1 : 1); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: ir(ar ? 1 : -1); return true;
            case KeyEvent.KEYCODE_DPAD_UP: cambiarTamano(1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: cambiarTamano(-1); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                parado = !parado;
                reloj.removeCallbacks(callar);
                chivato("");
                reloj.removeCallbacks(siguiente);
                if (video != null) { if (parado) video.pause(); else video.start(); }
                else if (parado) musica.callar();
                else { musica.empezar(); reloj.postDelayed(siguiente, 1000); }
                return true;
            default: return super.onKeyDown(tecla, e);
        }
    }

    @Override protected void onStop() {
        reloj.removeCallbacks(siguiente);
        if (musica != null) musica.callar();
        if (video != null) video.stopPlayback();
        video = null;
        super.onStop();
    }

    @Override protected void onRestart() {
        super.onRestart();
        if (!parado) ir(0);
    }

    @Override protected void onDestroy() {
        reloj.removeCallbacksAndMessages(null);
        hilo.shutdown();
        if (musica != null) musica.soltar();
        super.onDestroy();
    }

    private int dp(int n) { return Estilo.dp(this, n); }
}
