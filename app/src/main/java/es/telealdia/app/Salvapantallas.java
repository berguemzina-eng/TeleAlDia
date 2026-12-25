package es.telealdia.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import java.io.File;

/** Reloj grande sobre tus fondos. Se mueve cada minuto para no marcar la pantalla. */
public class Salvapantallas extends DreamService {
    private static final int[] SITIOS = {
            Gravity.BOTTOM | Gravity.START, Gravity.TOP | Gravity.END, Gravity.CENTER,
            Gravity.TOP | Gravity.START, Gravity.BOTTOM | Gravity.END};

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable paso = this::cambiar;
    private FrameLayout raiz;
    private ImageView fondo;
    private LinearLayout bloque;
    private TextView tiempo, hijri;
    private int vuelta;
    /** El salvapantallas que se está viendo, para poner encima el aviso de la cámara. */
    static volatile FrameLayout aLaVista;

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Idioma.envolver(c)); }

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        Estilo.cargar(this);
        raiz = new FrameLayout(this);
        raiz.setBackgroundColor(Estilo.FONDO);
        Idioma.orientar(raiz);
        Idioma.asegurar();
        fondo = new ImageView(this);
        fondo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        raiz.addView(fondo, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        bloque = new LinearLayout(this);
        bloque.setOrientation(LinearLayout.VERTICAL);
        int cual = RelojVista.elegido(this);
        if (cual == RelojVista.AGUJAS || cual == RelojVista.ZELLIGE) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Estilo.dp(this, 300), Estilo.dp(this, 300));
            p.gravity = Gravity.CENTER_HORIZONTAL;
            p.bottomMargin = Estilo.dp(this, 10);
            bloque.addView(new RelojVista(this, cual), p);
        } else if (cual == RelojVista.GIGANTE) {
            bloque.addView(texto("HH", 128, Estilo.TEXTO, true));
            TextClock m = texto("mm", 128, Estilo.ACENTO, true);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.topMargin = -Estilo.dp(this, 62);
            bloque.addView(m, p);
        } else bloque.addView(texto("HH:mm", 92, Estilo.TEXTO, true));
        bloque.addView(texto(Escritorio.fecha(), 24, Estilo.TEXTO, false));
        hijri = new TextView(this);
        hijri.setTextSize(19);
        hijri.setTextColor(Estilo.TEXTO);
        hijri.setAlpha(.85f);
        bloque.addView(hijri);
        tiempo = new TextView(this);
        tiempo.setTextSize(22);
        tiempo.setTextColor(Estilo.TEXTO);
        tiempo.setGravity(Gravity.CENTER_VERTICAL);
        tiempo.setPadding(0, Estilo.dp(this, 8), 0, 0);
        tiempo.setCompoundDrawablePadding(Estilo.dp(this, 10));
        bloque.addView(tiempo);
        // Cada línea con su propio ancho: si no, la más estrecha recortaría a las demás.
        for (int i = 0; i < bloque.getChildCount(); i++) bloque.getChildAt(i).getLayoutParams().width = bloque.getChildAt(i) instanceof RelojVista ? Estilo.dp(this, 300) : -2;
        raiz.addView(bloque, new FrameLayout.LayoutParams(-2, -2, SITIOS[0]));
        // El fundido de cada minuto mueve «raiz»; el aviso va en una capa que no se apaga con ella.
        FrameLayout capa = new FrameLayout(this);
        capa.setBackgroundColor(Estilo.FONDO);
        capa.addView(raiz, new FrameLayout.LayoutParams(-1, -1));
        setContentView(capa);
        aLaVista = capa;
        cambiar();
    }

    @Override public void onDetachedFromWindow() {
        aLaVista = null;
        reloj.removeCallbacks(paso);
        super.onDetachedFromWindow();
    }

    private void cambiar() {
        Idioma.asegurar();
        final int n = vuelta++;
        // Empieza por el fondo elegido y va pasando por los demás.
        final File[] fotos = Fotos.lista(this);
        final int elegido = Estilo.fondoElegido(this);
        final int cuantos = fotos.length > 0 ? Fondos.NOMBRES.length : Fondos.NOMBRES.length - 1;
        // Con «Tus fotos» se turnan solo las fotos.
        final int tipo = n == 0 || elegido >= Fondos.FOTO ? elegido : 1 + (elegido + n - 1) % (cuantos - 1);
        final File foto = fotos.length == 0 ? null : fotos[(elegido == Fondos.FOTO ? n : n / cuantos) % fotos.length];
        new Thread(() -> {
            new Tiempo(this).actualizar();
            final Bitmap b = Estilo.imagen(this, tipo, foto, 1280, 720, 70);
            final Tiempo.Dato d = new Tiempo(this).guardado();
            reloj.post(() -> poner(n, b, d));
        }).start();
        reloj.postDelayed(paso, 60000);
    }

    private void poner(int n, Bitmap b, Tiempo.Dato d) {
        raiz.animate().alpha(0f).setDuration(n == 0 ? 0 : 700).withEndAction(() -> {
            fondo.setImageBitmap(b);
            int m = Estilo.dp(this, 56);
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, SITIOS[n % SITIOS.length]);
            p.leftMargin = p.rightMargin = p.topMargin = p.bottomMargin = m;
            bloque.setLayoutParams(p);
            hijri.setText(Hijri.visible(this) ? Hijri.texto(this) : "");
            tiempo.setText(d == null ? "" : Tiempo.ahora(d));
            tiempo.setCompoundDrawablesRelativeWithIntrinsicBounds(d == null ? 0 : Tiempo.icono(d), 0, 0, 0);
            tiempo.setCompoundDrawableTintList(ColorStateList.valueOf(Estilo.ACENTO));
            raiz.animate().alpha(1f).setDuration(900).start();
        }).start();
    }

    private TextClock texto(String formato, int sp, int color, boolean fino) {
        TextClock t = new TextClock(this);
        t.setFormat24Hour(formato);
        t.setFormat12Hour(formato);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (fino) t.setLineSpacing(0, .82f);
        t.setTypeface(Estilo.letra(this, false));
        return t;
    }
}
