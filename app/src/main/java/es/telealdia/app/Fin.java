package es.telealdia.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Se acabó el tiempo de los niños por hoy. Solo se quita con el PIN o al día siguiente. */
public class Fin extends Activity {
    private static boolean aLaVista;
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private boolean pidiendo;
    private Button mas;

    static void mostrar(Context c) {
        if (aLaVista) return;
        if (!Mando.sePuede(c)) {
            Idioma.envolver(c);
            Idioma.aviso(c, "Se acabó el tiempo por hoy", Toast.LENGTH_LONG);
            return;
        }
        try {
            Encendido.elegido = true;
            c.startActivity(new Intent(c, Fin.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) { /* se vuelve a intentar en el próximo latido */ }
    }

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Idioma.envolver(c)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.cargar(this);
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setGravity(Gravity.CENTER);
        raiz.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(), Fondos.crear(3, Estilo.colores(this), 960, 540)));
        Idioma.orientar(raiz);
        ImageView luna = new ImageView(this);
        luna.setImageResource(R.drawable.ic_dormir);
        luna.setImageTintList(ColorStateList.valueOf(Estilo.ACENTO));
        raiz.addView(luna, new LinearLayout.LayoutParams(dp(84), dp(84)));
        raiz.addView(texto("Se acabó el tiempo por hoy", 34, Estilo.TEXTO, true));
        raiz.addView(texto("Mañana hay más.", 20, Estilo.SUAVE, false));
        LinearLayout botones = new LinearLayout(this);
        botones.setPadding(0, dp(28), 0, 0);
        mas = boton("Más tiempo", () -> new Dialogo(this).setTitle("Más tiempo").setItems(
                new String[] {"15 minutos", "30 minutos", "60 minutos"}, (d, n) -> {
                    Ninos.masTiempo(this, n == 0 ? 15 : n == 1 ? 30 : 60);
                    finish();
                }).show());
        botones.addView(mas);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMarginStart(dp(16));
        botones.addView(boton("Salir del modo niños", () -> {
            Ninos.poner(this, false);
            startActivity(new Intent(this, Escritorio.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        }), p);
        LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-2, -2);
        raiz.addView(botones, q);
        setContentView(raiz);
    }

    private TextView texto(String t, int sp, int color, boolean fuerte) {
        TextView v = new TextView(this);
        v.setText(Idioma.t(t));
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER);
        v.setTypeface(Estilo.letra(this, fuerte));
        return v;
    }

    /** Todo pide el PIN antes. */
    private Button boton(String t, Runnable accion) {
        Button v = Estilo.boton(this, t);
        v.setOnClickListener(x -> {
            if (pidiendo) return;
            pidiendo = true;
            Pin.verificar(this, "Escribe tu PIN", () -> { pidiendo = false; accion.run(); }, () -> pidiendo = false);
        });
        return v;
    }

    /** Pide el sonido para que se calle la app que hay debajo. */
    @SuppressWarnings("deprecation")
    @Override protected void onStart() {
        super.onStart();
        getSystemService(AudioManager.class).requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        mirar();
    }

    // Entre onResume y onPause: al pulsar Inicio, Mi pantalla se muestra antes de que esta llegue a onStop.
    @Override protected void onResume() {
        super.onResume();
        aLaVista = true;
        mas.requestFocusFromTouch();
    }

    @Override protected void onPause() {
        aLaVista = false;
        super.onPause();
    }

    /** Al empezar otro día, o si lo quitan desde otro sitio, se va sola. */
    private void mirar() {
        if (!Ninos.agotado(this)) { finish(); return; }
        reloj.postDelayed(this::mirar, 20000);
    }

    @Override protected void onStop() {
        reloj.removeCallbacksAndMessages(null);
        super.onStop();
    }

    @Override public void onBackPressed() { /* de aquí se sale con el PIN */ }

    private int dp(int n) { return Estilo.dp(this, n); }
}
