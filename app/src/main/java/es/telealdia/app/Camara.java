package es.telealdia.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * El enlace con la app Mi Cámara. Quien vigila es el móvil: aquí llega la foto del movimiento y sale
 * en una esquina, sin quitarle el mando ni parar lo que se esté viendo. Solo se guarda la última.
 */
final class Camara {
    static final String PAQUETE = "com.berguemzina.micamara", NOMBRE = "Mi Cámara";
    static final String VERSION = "https://raw.githubusercontent.com/berguemzina-eng/MiCamara-App/main/";
    private static final int DURA = 15000;
    private static final Handler PANTALLA = new Handler(Looper.getMainLooper());
    private static Runnable quitar;

    private Camara() {}

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("camara", Context.MODE_PRIVATE); }

    static boolean avisa(Context c) { return prefs(c).getBoolean("avisos", true); }

    static boolean suena(Context c) { return prefs(c).getBoolean("sonido", true); }

    static void avisar(Context c, boolean si) { prefs(c).edit().putBoolean("avisos", si).apply(); }

    static void sonar(Context c, boolean si) { prefs(c).edit().putBoolean("sonido", si).apply(); }

    /** El móvil ya ha hablado con esta tele alguna vez. */
    static boolean enlazada(Context c) { return prefs(c).getBoolean("enlazada", false); }

    static File foto(Context c) { return new File(c.getFilesDir(), "movimiento.jpg"); }

    /** La hora del último movimiento, si fue en las últimas 24 horas; si no, null. */
    static String ultima(Context c) {
        long t = prefs(c).getLong("ultima", 0), hace = System.currentTimeMillis() - t;
        return t == 0 || hace < 0 || hace > 86_400_000L ? null : new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date(t));
    }

    /** La app de la cámara, también si su icono está oculto: el botón la sustituye. Null si no está en la tele. */
    static Apps.Ficha app(Context c) {
        Apps.Ficha f = Apps.buscar(c, PAQUETE);
        if (f != null) return f;
        Intent i = c.getPackageManager().getLeanbackLaunchIntentForPackage(PAQUETE);
        if (i == null) return null;
        f = new Apps.Ficha();
        f.paquete = PAQUETE;
        f.nombre = NOMBRE;
        f.abrir = i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        f.protegida = Pin.protegidas(c).contains(PAQUETE);
        return f;
    }

    /** Con la app de la cámara bajo PIN, sus imágenes tampoco se enseñan. */
    static boolean cerrada(Context c) {
        Apps.Ficha f = app(c);
        return f != null && Apps.cerrada(c, f);
    }

    static void enlazar(Context c) { prefs(c).edit().putBoolean("enlazada", true).apply(); }

    /** Guarda el movimiento. La foto llega entera a un archivo aparte y después ocupa el sitio de la anterior. */
    static void guardar(Context c, File llega) throws IOException {
        Files.move(llega.toPath(), foto(c).toPath(), StandardCopyOption.REPLACE_EXISTING);
        prefs(c).edit().putLong("ultima", System.currentTimeMillis()).putBoolean("enlazada", true).apply();
    }

    /** Una copia para verla a pantalla completa: Vistazo borra el archivo que abre. */
    static Intent verUltima(Context c) throws IOException {
        File f = File.createTempFile("vistazo", ".tmp", c.getCacheDir());
        Files.copy(foto(c).toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING);
        return Vistazo.abrir(c, f);
    }

    /** Con la tele apagada no la enciende. */
    static boolean encendida(Context c) { return c.getSystemService(PowerManager.class).isInteractive(); }

    /** El aviso de la esquina. Falso si Android no deja dibujarlo: falta el permiso de «Salir siempre al encender». */
    static boolean mostrar(final Context app, final String titulo, final File foto) {
        if (!Encendido.permitido(app) && Salvapantallas.aLaVista == null) return false;
        final Bitmap b = foto == null || cerrada(app) ? null : leer(foto);
        PANTALLA.post(() -> {
            if (quitar != null) quitar.run();
            Context c = Idioma.envolver(app);
            Estilo.cargar(c);
            final View v = tarjeta(c, titulo, b);
            final FrameLayout sueno = Salvapantallas.aLaVista;
            final WindowManager w = app.getSystemService(WindowManager.class);
            int lado = Idioma.derechaAIzquierda() ? Gravity.LEFT : Gravity.RIGHT, m = Estilo.dp(c, 28);
            try {
                if (sueno != null) {
                    // El salvapantallas tapa las ventanas flotantes: el aviso va dentro de él.
                    FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | lado);
                    p.setMargins(m, m, m, m);
                    sueno.addView(v, p);
                } else {
                    WindowManager.LayoutParams p = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                            PixelFormat.TRANSLUCENT);
                    p.gravity = Gravity.TOP | lado;
                    p.x = p.y = m;
                    w.addView(v, p);
                }
            } catch (RuntimeException e) { return; }
            v.setAlpha(0f);
            v.animate().alpha(1f).setDuration(250).start();
            quitar = new Runnable() {
                @Override public void run() {
                    PANTALLA.removeCallbacks(this);
                    quitar = null;
                    try { if (sueno != null) sueno.removeView(v); else w.removeViewImmediate(v); }
                    catch (RuntimeException e) { /* la pantalla ya se había cerrado */ }
                }
            };
            PANTALLA.postDelayed(quitar, DURA);
            if (suena(app) && !Silencio.ahora(app)) pitar();
        });
        return true;
    }

    private static void pitar() {
        try {
            final ToneGenerator t = new ToneGenerator(AudioManager.STREAM_MUSIC, 60);
            t.startTone(ToneGenerator.TONE_PROP_BEEP2, 300);
            PANTALLA.postDelayed(t::release, 800);
        } catch (RuntimeException e) { /* la tele no da sonido: queda el aviso */ }
    }

    private static Bitmap leer(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        o.inSampleSize = 1;
        while (o.outWidth / (o.inSampleSize * 2) >= 640) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(f.getPath(), o);
    }

    private static View tarjeta(Context c, String titulo, Bitmap b) {
        LinearLayout caja = new LinearLayout(c);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setBackground(Estilo.caja(c, Estilo.PANEL));
        Idioma.orientar(caja);
        final int borde = Estilo.dp(c, 6), ancho = Estilo.dp(c, 300);
        caja.setPadding(borde, borde, borde, borde);
        if (b != null) {
            ImageView i = new ImageView(c);
            i.setImageBitmap(b);
            i.setScaleType(ImageView.ScaleType.CENTER_CROP);
            i.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), borde); }
            });
            i.setClipToOutline(true);
            caja.addView(i, new LinearLayout.LayoutParams(ancho, ancho * 9 / 16));
        }
        TextView t = new TextView(c);
        t.setText(Idioma.t(titulo));
        t.setTextSize(17);
        t.setTextColor(Estilo.TEXTO);
        t.setTypeface(Estilo.letra(c, true));
        t.setMaxLines(2);
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_camara, 0, 0, 0);
        t.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(Estilo.ACENTO));
        t.setCompoundDrawablePadding(Estilo.dp(c, 10));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Estilo.dp(c, 8), Estilo.dp(c, 8), Estilo.dp(c, 8), Estilo.dp(c, 6));
        caja.addView(t, new LinearLayout.LayoutParams(ancho, -2));
        return caja;
    }
}
