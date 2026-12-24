package es.telealdia.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.util.List;
import java.util.Random;

/** Felicitación a pantalla completa, con la foto y confeti. Cualquier tecla la quita. */
public class Felicidades extends Activity {
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private List<Cumples.Cumple> hoy;
    private int n;
    private ImageView foto;
    private TextView nombre;

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Idioma.envolver(c)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.cargar(this);
        hoy = Cumples.deHoy(this);
        if (hoy.isEmpty()) { finish(); return; }
        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(Estilo.FONDO);
        raiz.setFocusable(true);
        Idioma.orientar(raiz);
        raiz.addView(new Confeti(this), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout caja = new LinearLayout(this);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setGravity(Gravity.CENTER_HORIZONTAL);
        foto = new ImageView(this);
        foto.setPadding(dp(5), dp(5), dp(5), dp(5));
        foto.setBackgroundColor(0xFFF5F2EC);
        foto.setAdjustViewBounds(true);
        foto.setMaxHeight(dp(270));
        foto.setMaxWidth(dp(480));
        caja.addView(foto, new LinearLayout.LayoutParams(-2, -2));
        TextView t = texto(24, Estilo.TEXTO);
        t.setText(Idioma.t("¡Feliz cumpleaños!"));
        t.setPadding(0, dp(22), 0, 0);
        caja.addView(t);
        nombre = texto(46, Estilo.ACENTO);
        nombre.setTypeface(null, Typeface.BOLD);
        caja.addView(nombre);
        raiz.addView(caja, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        setContentView(raiz);
        raiz.requestFocus();
        poner();
    }

    private void poner() {
        Cumples.Cumple x = hoy.get(n++ % hoy.size());
        nombre.setText(x.nombre);
        File f = Cumples.foto(this, x.id);
        Bitmap[] b = f.exists() ? Fondos.album(f, 960, 540) : null;
        foto.setVisibility(b == null ? View.GONE : View.VISIBLE);
        if (b != null) foto.setImageBitmap(b[1]);
        if (n <= hoy.size()) reloj.postDelayed(n < hoy.size() ? this::poner : this::finish, 15000);
    }

    private TextView texto(int sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    @Override public boolean onKeyDown(int tecla, KeyEvent e) {
        if (tecla == KeyEvent.KEYCODE_VOLUME_DOWN || tecla == KeyEvent.KEYCODE_VOLUME_UP || tecla == KeyEvent.KEYCODE_POWER) return super.onKeyDown(tecla, e);
        finish();
        return true;
    }

    @Override protected void onDestroy() {
        reloj.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private int dp(int n) { return Estilo.dp(this, n); }

    /** Papelitos que caen. */
    private static final class Confeti extends View {
        private static final int CUANTOS = 90;
        private static final int[] COLORES = {0xFFF2B544, 0xFF74C6FF, 0xFFB9E27C, 0xFFFFA48C, 0xFFD7A6FF, Color.WHITE};
        private final float[][] p = new float[CUANTOS][5];   // x, y, velocidad, tamaño, giro
        private final Paint pincel = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final long inicio = SystemClock.uptimeMillis();

        Confeti(Context c) {
            super(c);
            Random r = new Random(5);
            for (float[] x : p) { x[0] = r.nextFloat(); x[1] = r.nextFloat(); x[2] = .05f + r.nextFloat() * .09f; x[3] = 5 + r.nextFloat() * 7; x[4] = r.nextFloat() * 6; }
        }

        @Override protected void onDraw(Canvas c) {
            float t = (SystemClock.uptimeMillis() - inicio) / 1000f, d = getResources().getDisplayMetrics().density;
            for (int i = 0; i < CUANTOS; i++) {
                float[] x = p[i];
                float y = (x[1] + t * x[2]) % 1.1f - .05f;
                c.save();
                c.translate((x[0] + .012f * (float) Math.sin(t * 1.4 + x[4])) * getWidth(), y * getHeight());
                c.rotate((t * 60 + x[4] * 60) % 360);
                pincel.setColor(COLORES[i % COLORES.length]);
                pincel.setAlpha(190);
                float l = x[3] * d * .5f;
                c.drawRect(-l, -l * .5f, l, l * .5f, pincel);
                c.restore();
            }
            postInvalidateDelayed(33);
        }
    }
}
