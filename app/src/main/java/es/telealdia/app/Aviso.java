package es.telealdia.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Mensaje del móvil o recordatorio, en grande y encima de lo que haya. */
public class Aviso extends Activity {
    private static final int MENSAJE_DURA = 3 * 60000;
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private ToneGenerator tono;

    /** Falso si Android no deja mostrarlo: hay otra app abierta y falta el permiso. */
    static boolean mostrar(Context c, String titulo, String texto) { return mostrar(c, titulo, texto, false); }

    /** insiste: pita unos segundos más, como un temporizador de cocina. */
    static boolean mostrar(Context c, String titulo, String texto, boolean insiste) {
        if (!Mando.sePuede(c)) return false;
        try {
            c.startActivity(new Intent(c, Aviso.class).putExtra("titulo", titulo).putExtra("texto", texto).putExtra("insiste", insiste)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            return true;
        } catch (RuntimeException e) { return false; }
    }

    /** Cuenta atrás para abrir una app. Pulsar OK, Atrás o Inicio la para. */
    static boolean contar(Context c, Apps.Ficha f, boolean suena) {
        if (!Mando.sePuede(c)) return false;
        try {
            c.startActivity(new Intent(c, Aviso.class).putExtra("texto", f.nombre).putExtra("paquete", f.paquete).putExtra("callado", !suena)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            return true;
        } catch (RuntimeException e) { return false; }
    }

    private static final int CUENTA = 10;
    private String paquete;
    private TextView titulo;
    private int faltan = CUENTA;

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Idioma.envolver(c)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.cargar(this);
        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(0xB0000000);
        Idioma.orientar(raiz);
        LinearLayout caja = new LinearLayout(this);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(dp(36), dp(28), dp(36), dp(26));
        caja.setBackground(Estilo.caja(this, Estilo.PANEL));
        paquete = getIntent().getStringExtra("paquete");
        TextView t = titulo = new TextView(this);
        t.setText(Idioma.t(paquete != null ? "Se abre en " + CUENTA : getIntent().getStringExtra("titulo")));
        t.setTextSize(17);
        t.setTextColor(Estilo.ACENTO);
        t.setTypeface(Estilo.letra(this, true));
        caja.addView(t);
        TextView m = new TextView(this);
        m.setText(getIntent().getStringExtra("texto"));
        m.setTextSize(30);
        m.setTextColor(Estilo.TEXTO);
        m.setMaxLines(7);
        m.setPadding(0, dp(10), 0, dp(24));
        caja.addView(m);
        LinearLayout botones = new LinearLayout(this);
        Button v = boton(paquete != null ? "Ahora no" : "Vale", () -> { if (paquete != null) Encendido.yaNoAbrir(); finish(); });
        botones.addView(v, new LinearLayout.LayoutParams(-2, -2));
        if (paquete != null) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMarginStart(dp(14));
            botones.addView(boton("Abrir ya", this::abrir), p);
        }
        caja.addView(botones);
        raiz.addView(caja, new FrameLayout.LayoutParams(dp(620), -2, Gravity.CENTER));
        setContentView(raiz);
        v.requestFocus();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (paquete != null) reloj.postDelayed(this::contar, 1000);
        boolean insiste = getIntent().getBooleanExtra("insiste", false);
        if (!getIntent().getBooleanExtra("callado", false) && (insiste || !Silencio.ahora(this))) try {
            tono = new ToneGenerator(AudioManager.STREAM_MUSIC, 80);
            for (int i = 0; i < (insiste ? 14 : 3); i++) reloj.postDelayed(() -> { if (tono != null) tono.startTone(ToneGenerator.TONE_PROP_BEEP2, 300); }, 200 + i * 900);
        } catch (RuntimeException e) { /* la tele no da sonido: queda el mensaje */ }
        reloj.postDelayed(this::finish, MENSAJE_DURA);
    }

    private Button boton(String texto, Runnable accion) {
        Button v = Estilo.boton(this, texto);
        v.setOnClickListener(x -> accion.run());
        return v;
    }

    /** Con otro aviso encima, la cuenta espera. */
    private void contar() {
        if (hasWindowFocus() && --faltan <= 0) { abrir(); return; }
        titulo.setText(Idioma.t("Se abre en " + faltan));
        reloj.postDelayed(this::contar, 1000);
    }

    private void abrir() {
        reloj.removeCallbacksAndMessages(null);
        Encendido.yaNoAbrir();
        Apps.Ficha f = Apps.buscar(this, paquete);
        if (f != null && !Apps.cerrada(this, f)) try {
            Encendido.elegido = true;
            startActivity(f.abrir);
            Apps.abierta(this, f.paquete);
        } catch (RuntimeException e) { Idioma.aviso(this, "No se puede abrir", android.widget.Toast.LENGTH_SHORT); }
        finish();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (paquete != null) Encendido.yaNoAbrir();
        super.onBackPressed();
    }

    /** Si algo la tapa o se pulsa Inicio, ya no se abre nada. */
    @Override protected void onStop() {
        super.onStop();
        if (paquete != null) finish();
    }

    @Override protected void onDestroy() {
        reloj.removeCallbacksAndMessages(null);
        if (tono != null) tono.release();
        tono = null;
        super.onDestroy();
    }

    private int dp(int n) { return Estilo.dp(this, n); }
}
