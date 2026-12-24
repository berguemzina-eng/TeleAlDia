package es.telealdia.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.TransitionDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Pantalla de inicio ligera: la hora, el tiempo, tus favoritas, las entradas y el resto de apps. */
public class Escritorio extends Activity {

    private static final String ENTRADA = "#entrada:";

    /** HDMI o antena. */
    private static final class Entrada {
        String nombre;
        boolean antena;
        Intent abrir;
    }

    private final ExecutorService hilo = Executors.newSingleThreadExecutor();
    // Aparte: si no hay internet, esperar al tiempo no debe retrasar las apps.
    private final ExecutorService hiloTiempo = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private LinearLayout rejilla;
    private ScrollView desplaza;
    private TextView avisos, tiempo, ajustes, red;
    private LinearLayout raiz, proximos;
    private File fotoPuesta;
    private Conexion conexion;
    private int enlace = -1;
    private boolean cortada;
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable minuto = this::cadaMinuto;
    private String pintado = "", ultima = "";
    private View primera;
    private int diseno;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("escritorio", Context.MODE_PRIVATE); }

    static Set<String> ocultas(SharedPreferences p) { return new TreeSet<>(p.getStringSet("ocultas", new TreeSet<>())); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.cargar(this);
        diseno = Estilo.marca(this);
        prefs = prefs(this);
        if (b != null) ultima = b.getString("ultima", "");
        raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setLayoutDirection(Idioma.direccion());
        fotoPuesta = fotoQueToca();
        raiz.setBackground(pared(fotoPuesta));
        raiz.setClipChildren(false);

        LinearLayout cabecera = new LinearLayout(this);
        cabecera.setGravity(Gravity.CENTER_VERTICAL);
        cabecera.setPadding(dp(48), dp(27), dp(48), dp(6));
        cabecera.addView(reloj("HH:mm", 34, Estilo.TEXTO));
        LinearLayout lado = new LinearLayout(this);
        lado.setOrientation(LinearLayout.VERTICAL);
        lado.setPaddingRelative(dp(18), 0, dp(12), 0);
        LinearLayout linea = new LinearLayout(this);
        linea.setGravity(Gravity.CENTER_VERTICAL);
        linea.addView(reloj(fecha(), 16, Estilo.TEXTO));
        red = new TextView(this);
        red.setTextSize(14);
        red.setTextColor(Estilo.ROJO);
        red.setSingleLine(true);
        red.setGravity(Gravity.CENTER_VERTICAL);
        red.setPaddingRelative(dp(10), 0, 0, 0);
        red.setCompoundDrawablePadding(dp(6));
        linea.addView(red);
        lado.addView(linea);
        tiempo = new TextView(this);
        tiempo.setTextSize(15);
        tiempo.setTextColor(Estilo.TEXTO);
        tiempo.setGravity(Gravity.CENTER_VERTICAL);
        tiempo.setPadding(0, dp(3), 0, 0);
        tiempo.setCompoundDrawablePadding(dp(8));
        tiempo.setCompoundDrawableTintList(ColorStateList.valueOf(Estilo.ACENTO));
        tiempo.setVisibility(View.GONE);
        lado.addView(tiempo);
        cabecera.addView(lado, new LinearLayout.LayoutParams(0, -2, 1));
        proximos = new LinearLayout(this);
        proximos.setPaddingRelative(0, 0, dp(16), 0);
        cabecera.addView(proximos);
        avisos = ficha("Tele al Día", v -> {
            Runnable entrar = () -> abrir(new Intent(this, MainActivity.class)
                    .putExtra(MainActivity.SECCION, MainActivity.ACTUALIZAR));
            if (Pin.teleCerrada(this)) Pin.verificar(this, "PIN para abrir Tele al Día", () -> { Pin.prolongar(); entrar.run(); });
            else entrar.run();
        });
        avisos.setGravity(Gravity.CENTER_VERTICAL);
        avisos.setCompoundDrawablePadding(dp(8));
        avisos.setCompoundDrawableTintList(ColorStateList.valueOf(Estilo.ACENTO));
        cabecera.addView(avisos);
        ajustes = ficha("Ajustes", v -> {
            if (Pin.ajustesCerrados(this)) Pin.verificar(this, "PIN para abrir Ajustes", () -> abrir(new Intent(Settings.ACTION_SETTINGS)));
            else abrir(new Intent(Settings.ACTION_SETTINGS));
        });
        ajustes.setGravity(Gravity.CENTER_VERTICAL);
        ajustes.setCompoundDrawablePadding(dp(8));
        ajustes.setCompoundDrawableTintList(ColorStateList.valueOf(Estilo.ACENTO));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMarginStart(dp(12));
        cabecera.addView(ajustes, p);
        raiz.addView(cabecera);

        desplaza = new ScrollView(this);
        rejilla = new LinearLayout(this);
        rejilla.setOrientation(LinearLayout.VERTICAL);
        rejilla.setClipChildren(false);
        // El margen va aquí dentro para que no se corte el borde de la app elegida.
        rejilla.setClipToPadding(false);
        rejilla.setPadding(dp(48), dp(16), dp(48), dp(27));
        desplaza.addView(rejilla);
        raiz.addView(desplaza, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(raiz);
        conexion = new Conexion(this, this::ponerRed);
    }

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Idioma.envolver(c)); }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("ultima", ultima);
    }

    @Override protected void onStart() {
        super.onStart();
        Encendido.seVe();
        conexion.escuchar();
        reloj.postDelayed(minuto, 60000);
    }

    @Override protected void onStop() {
        reloj.removeCallbacks(minuto);
        conexion.callar();
        Encendido.seTapa();
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        // Como pantalla de inicio se abre al encender la tele: así la búsqueda diaria nunca se pierde.
        TrabajoDiario.programar(this);
        if (diseno != Estilo.marca(this)) { recreate(); return; }
        Pin.cerrar();
        cargar();
        ponerTiempo();
        pedirTiempo();
        cambiarFoto();
    }

    private void pedirTiempo() {
        hiloTiempo.execute(() -> { if (new Tiempo(this).actualizar()) runOnUiThread(this::ponerTiempo); });
    }

    /** Mi pantalla puede quedarse abierta horas: la noche, la foto y el tiempo cambian sin tocar nada. */
    private void cadaMinuto() {
        reloj.postDelayed(minuto, 60000);
        // Con una ventana abierta encima se espera, para no cerrarla.
        if (diseno != Estilo.marca(this)) { if (hasWindowFocus()) recreate(); return; }
        cambiarFoto();
        ponerTiempo();
        pedirTiempo();
    }

    static String fecha() { return Idioma.derechaAIzquierda() ? "EEEE، d MMMM" : "EEEE, d 'de' MMMM"; }

    private File fotoQueToca() { return Estilo.fondoElegido(this) == Fondos.FOTO ? Fotos.actual(this) : null; }

    private BitmapDrawable pared(File foto) {
        int tipo = Estilo.fondoElegido(this);
        return new BitmapDrawable(getResources(),
                Estilo.imagen(this, tipo, foto, foto != null ? 1920 : 960, foto != null ? 1080 : 540, 95));
    }

    private void cambiarFoto() {
        final File toca = fotoQueToca();
        if (Objects.equals(toca, fotoPuesta)) return;
        final File antes = fotoPuesta;
        fotoPuesta = toca;
        hiloTiempo.execute(() -> {
            final BitmapDrawable nueva = pared(toca);
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (antes == null) { raiz.setBackground(nueva); return; }
                TransitionDrawable t = new TransitionDrawable(new Drawable[] {raiz.getBackground(), nueva});
                raiz.setBackground(t);
                t.startTransition(1200);
                // Al terminar se suelta la anterior: si no, se irían acumulando en memoria.
                reloj.postDelayed(() -> { if (raiz.getBackground() == t) raiz.setBackground(nueva); }, 1500);
            });
        });
    }

    private void ponerRed(int estado) {
        if (estado == enlace) return;
        // Solo se avisa de un cambio; al encender, la red tarda un poco y no es un corte.
        if (enlace > Conexion.SIN && estado == Conexion.SIN) {
            cortada = true;
            Idioma.aviso(this, "Se ha cortado internet", Toast.LENGTH_LONG);
        } else if (estado != Conexion.SIN) {
            if (cortada) Idioma.aviso(this, "Internet ha vuelto", Toast.LENGTH_SHORT);
            cortada = false;
            pedirTiempo();
        }
        enlace = estado;
        boolean sin = estado == Conexion.SIN;
        red.setText(sin ? Idioma.t("Sin internet") : "");
        red.setContentDescription(Idioma.t(sin ? "Sin internet" : "Con internet"));
        red.setCompoundDrawablesRelativeWithIntrinsicBounds(sin ? R.drawable.ic_sin_red
                : estado == Conexion.CABLE ? R.drawable.ic_cable : R.drawable.ic_wifi, 0, 0, 0);
        red.setCompoundDrawableTintList(ColorStateList.valueOf(sin ? Estilo.ROJO : Estilo.VERDE));
    }

    private void ponerTiempo() {
        Tiempo.Dato d = new Tiempo(this).guardado();
        tiempo.setVisibility(d == null ? View.GONE : View.VISIBLE);
        proximos.removeAllViews();
        if (d == null) return;
        for (int i = 1; i < d.dias.size(); i++) proximos.addView(dia(d.dias.get(i)));
        tiempo.setText(Tiempo.linea(d));
        tiempo.setCompoundDrawablesRelativeWithIntrinsicBounds(Tiempo.icono(d), 0, 0, 0);
    }

    /** Un día de los que vienen: nombre, dibujo y temperaturas. */
    private View dia(Tiempo.Dia d) {
        TextView t = new TextView(this);
        t.setText(d.nombre() + "\n" + d.min + "° / " + d.max + "°");
        t.setTextSize(13);
        t.setTextColor(Estilo.TEXTO);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPaddingRelative(dp(12), 0, 0, 0);
        t.setCompoundDrawablePadding(dp(6));
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(Tiempo.icono(d.codigo, true), 0, 0, 0);
        t.setCompoundDrawableTintList(ColorStateList.valueOf(Estilo.ACENTO));
        t.setContentDescription(d.nombre() + ": " + Idioma.t(Tiempo.nombre(d.codigo)) + ", " + d.min + "° / " + d.max + "°");
        return t;
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        desplaza.smoothScrollTo(0, 0);
        (primera != null ? primera : avisos).requestFocus();
    }

    @Override protected void onDestroy() {
        reloj.removeCallbacksAndMessages(null);
        hilo.shutdown();
        hiloTiempo.shutdown();
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        // Si es la pantalla de inicio de la tele, no hay nada detrás a donde volver.
        ResolveInfo r = getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        if (r == null || !getPackageName().equals(r.activityInfo.packageName)) super.onBackPressed();
    }

    // ---------- Apps ----------

    private void cargar() {
        hilo.execute(() -> {
            final int nuevas = Historial.porActualizar(new Historial(this).cargar());
            final List<Apps.Ficha> apps = Apps.listar(this);
            StringBuilder s = new StringBuilder();
            for (Apps.Ficha f : apps) s.append(f.paquete).append('/').append(f.clase).append(f.favorita).append(f.protegida).append('|');
            final List<Entrada> entradas = entradas();
            for (Entrada e : entradas) s.append(e.nombre).append('|');
            final boolean cerrados = Pin.ajustesCerrados(this), tele = Pin.teleCerrada(this);
            final String clave = s.toString();
            final boolean cambia = !clave.equals(pintado);
            if (cambia) for (Apps.Ficha f : apps) Apps.ponerImagen(this, f);
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                avisos.setText(Idioma.t(nuevas == 0 ? "Tele al Día" : nuevas == 1 ? "1 actualización" : nuevas + " actualizaciones"));
                ajustes.setCompoundDrawablesRelativeWithIntrinsicBounds(cerrados ? R.drawable.ic_candado : 0, 0, 0, 0);
                avisos.setCompoundDrawablesRelativeWithIntrinsicBounds(tele ? R.drawable.ic_candado : 0, 0, 0, 0);
                avisos.setTextColor(nuevas == 0 ? Estilo.TEXTO : Estilo.ACENTO);
                if (cambia) { pintado = clave; pintar(apps, entradas); }
            });
        });
    }

    private void entrar(Apps.Ficha f) {
        if (f.protegida) Pin.verificar(this, "PIN para abrir " + f.nombre, () -> abrir(f.abrir));
        else abrir(f.abrir);
    }

    private void opciones(final Apps.Ficha f) {
        if (f.protegida) Pin.verificar(this, "PIN para cambiar " + f.nombre, () -> menu(f)); else menu(f);
    }

    private void menu(final Apps.Ficha f) {
        ultima = f.paquete;
        String[] textos = {f.favorita ? "Quitar de favoritas" : "Añadir a favoritas", "Mover al principio",
                f.protegida ? "Quitar el PIN de esta app" : "Pedir PIN para abrirla", "Ocultar", "Información y desinstalar"};
        new Dialogo(this).setTitle(f.nombre).setItems(textos, (d, n) -> {
            switch (n) {
                case 0: {
                    List<String> l = Apps.lista(prefs, "favoritas");
                    l.remove(f.paquete);
                    if (!f.favorita) l.add(f.paquete);
                    Apps.guardar(prefs, "favoritas", l);
                    break;
                }
                case 1: {
                    String clave = f.favorita ? "favoritas" : "orden";
                    List<String> l = Apps.lista(prefs, clave);
                    l.remove(f.paquete);
                    l.add(0, f.paquete);
                    Apps.guardar(prefs, clave, l);
                    break;
                }
                case 2:
                    if (!f.protegida && !Pin.activo(this)) {
                        Pin.crear(this, () -> {
                            Pin.proteger(this, f.paquete, true);
                            Idioma.aviso(this, "PIN guardado. " + f.nombre + " lo pedirá al abrirse, igual que Ajustes, Play Store y Tele al Día.", Toast.LENGTH_LONG);
                            cargar();
                        });
                        return;
                    }
                    Pin.proteger(this, f.paquete, !f.protegida);
                    break;
                case 3: {
                    Set<String> s = ocultas(prefs);
                    s.add(f.paquete);
                    prefs.edit().putStringSet("ocultas", s).apply();
                    Idioma.aviso(this, "Para recuperarla: Tele al Día, Mi pantalla", Toast.LENGTH_LONG);
                    break;
                }
                default: {
                    Runnable info = () -> abrir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + f.paquete)));
                    // Si la app ya pidió el PIN para llegar aquí, no se pide dos veces.
                    if (Pin.ajustesCerrados(this) && !f.protegida) Pin.verificar(this, "PIN para abrir Ajustes", info); else info.run();
                    return;
                }
            }
            cargar();
        }).show();
    }

    private void abrir(Intent i) {
        try { startActivity(i); Encendido.elegido = true; }
        catch (ActivityNotFoundException | SecurityException e) {
            Idioma.aviso(this, "No se puede abrir", Toast.LENGTH_SHORT);
        }
    }

    // ---------- HDMI y antena ----------

    private List<Entrada> entradas() {
        List<Entrada> lista = new ArrayList<>();
        try {
            TvInputManager m = (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
            Entrada antena = null;
            if (m != null) for (TvInputInfo i : m.getTvInputList()) {
                if (i.getParentId() != null || i.isHidden(this)) continue;
                if (i.isPassthroughInput()) lista.add(entrada(String.valueOf(i.loadLabel(this)), false,
                        TvContract.buildChannelUriForPassthroughInput(i.getId())));
                else if (antena == null) antena = entrada("Televisión", true, TvContract.Channels.CONTENT_URI);
            }
            if (antena != null) lista.add(0, antena);
            Set<String> ocultas = ocultas(prefs);
            lista.removeIf(e -> ocultas.contains(ENTRADA + e.nombre));
        } catch (RuntimeException e) { /* esta tele no deja consultarlas */ }
        if (BuildConfig.DEMO) for (String n : new String[] {"Televisión", "HDMI 1", "HDMI 2", "HDMI 3"})
            if (!ocultas(prefs).contains(ENTRADA + n)) lista.add(entrada(n, n.startsWith("T"), Uri.EMPTY));
        return lista;
    }

    private static Entrada entrada(String nombre, boolean antena, Uri canal) {
        Entrada e = new Entrada();
        e.nombre = nombre;
        e.antena = antena;
        e.abrir = new Intent(Intent.ACTION_VIEW, canal);
        return e;
    }

    // ---------- Dibujo ----------

    private void pintar(List<Apps.Ficha> apps, List<Entrada> entradas) {
        rejilla.removeAllViews();
        primera = null;
        View anterior = null;
        List<Apps.Ficha> favoritas = new ArrayList<>(), resto = new ArrayList<>();
        for (Apps.Ficha f : apps) (f.favorita ? favoritas : resto).add(f);

        boolean titulos = !favoritas.isEmpty() || !entradas.isEmpty();
        List<View> vistas = new ArrayList<>();
        for (Apps.Ficha f : favoritas) vistas.add(cartel(f, 115));
        seccion("Favoritas", vistas, 4, 204);
        vistas = new ArrayList<>();
        for (Entrada e : entradas) vistas.add(boton(e));
        seccion("Entradas", vistas, 5, 160);
        vistas = new ArrayList<>();
        for (Apps.Ficha f : resto) vistas.add(cartel(f, 90));
        seccion(titulos ? "Apps" : null, vistas, 5, 160);

        View v = rejilla.findViewWithTag(ultima);
        if (v == null) v = primera;
        (v != null ? v : avisos).requestFocus();
    }

    private void seccion(String titulo, List<View> vistas, int columnas, int ancho) {
        if (vistas.isEmpty()) return;
        if (titulo != null) {
            TextView t = new TextView(this);
            t.setText(Idioma.t(titulo));
            t.setTextSize(16);
            t.setTextColor(Estilo.TEXTO);
            t.setTypeface(null, Typeface.BOLD);
            t.setPadding(0, 0, 0, dp(8));
            rejilla.addView(t);
        }
        LinearLayout fila = null;
        for (int i = 0; i < vistas.size(); i++) {
            if (i % columnas == 0) {
                fila = new LinearLayout(this);
                fila.setClipChildren(false);
                fila.setClipToPadding(false);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
                p.bottomMargin = dp(14);
                rejilla.addView(fila, p);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(ancho), -2);
            if (i % columnas > 0) p.setMarginStart(dp(16));
            fila.addView(vistas.get(i), p);
        }
    }

    private View boton(final Entrada e) {
        TextView t = new TextView(this);
        t.setText(Idioma.t(e.nombre));
        t.setTextSize(16);
        t.setTextColor(Estilo.TEXTO);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPaddingRelative(dp(16), dp(15), dp(12), dp(15));
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(e.antena ? R.drawable.ic_antena : R.drawable.ic_hdmi, 0, 0, 0);
        t.setCompoundDrawableTintList(ColorStateList.valueOf(Estilo.ACENTO));
        t.setCompoundDrawablePadding(dp(12));
        t.setFocusable(true);
        t.setBackground(Estilo.fondo(this, Estilo.FILA, Estilo.FOCO, Estilo.ACENTO));
        t.setOnClickListener(v -> abrir(e.abrir));
        t.setOnLongClickListener(v -> {
            new Dialogo(this).setTitle(e.nombre).setItems(new String[] {"Ocultar este botón"}, (d, n) -> {
                Set<String> s = ocultas(prefs);
                s.add(ENTRADA + e.nombre);
                prefs.edit().putStringSet("ocultas", s).apply();
                Idioma.aviso(this, "Para recuperarlo: Tele al Día, Mi pantalla", Toast.LENGTH_LONG);
                cargar();
            }).show();
            return true;
        });
        if (primera == null) primera = t;
        return t;
    }

    private View cartel(final Apps.Ficha f, int alto) {
        LinearLayout todo = new LinearLayout(this);
        todo.setOrientation(LinearLayout.VERTICAL);
        todo.setClipChildren(false);
        final FrameLayout caja = new FrameLayout(this);
        caja.setBackground(Estilo.fondo(this, Estilo.FILA, Estilo.FOCO, Estilo.ACENTO));
        caja.setForeground(Estilo.fondo(this, Color.TRANSPARENT, Color.TRANSPARENT, Estilo.ACENTO));
        caja.setClipToOutline(true);
        caja.setFocusable(true);
        caja.setContentDescription(f.protegida ? Idioma.t(f.nombre + ", con PIN") : f.nombre);
        caja.setTag(f.paquete);
        if (primera == null) primera = caja;
        if (f.imagen != null) {
            ImageView im = new ImageView(this);
            im.setImageDrawable(f.imagen);
            im.setScaleType(f.cartel ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
            int lado = f.cartel ? -1 : dp(alto * 58 / 100);
            caja.addView(im, new FrameLayout.LayoutParams(lado, lado, Gravity.CENTER));
        }
        if (f.protegida) {
            ImageView c = new ImageView(this);
            c.setImageResource(R.drawable.ic_candado);
            c.setImageTintList(ColorStateList.valueOf(Estilo.ACENTO));
            c.setPadding(dp(5), dp(5), dp(5), dp(5));
            c.setBackground(Estilo.caja(this, Estilo.FONDO));
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.TOP | Gravity.END);
            p.topMargin = dp(6);
            p.setMarginEnd(dp(6));
            caja.addView(c, p);
        }
        final TextView nombre = new TextView(this);
        nombre.setText(f.nombre);
        nombre.setTextSize(13);
        nombre.setTextColor(Estilo.TEXTO);
        nombre.setAlpha(.75f);
        nombre.setSingleLine(true);
        nombre.setEllipsize(TextUtils.TruncateAt.END);
        nombre.setGravity(Gravity.CENTER_HORIZONTAL);
        nombre.setPadding(0, dp(7), 0, 0);
        caja.setOnFocusChangeListener((v, si) -> {
            float t = si ? 1.06f : 1f;
            v.animate().scaleX(t).scaleY(t).setDuration(110).start();
            nombre.setAlpha(si ? 1f : .75f);
        });
        caja.setOnClickListener(v -> { ultima = f.paquete; entrar(f); });
        caja.setOnLongClickListener(v -> { opciones(f); return true; });
        todo.addView(caja, new LinearLayout.LayoutParams(-1, dp(alto)));
        todo.addView(nombre, new LinearLayout.LayoutParams(-1, -2));
        return todo;
    }

    private TextClock reloj(String formato, int sp, int color) {
        TextClock t = new TextClock(this);
        t.setFormat24Hour(formato);
        t.setFormat12Hour(formato);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private TextView ficha(String texto, View.OnClickListener accion) {
        TextView t = new TextView(this);
        t.setText(Idioma.t(texto));
        t.setTextSize(16);
        t.setTextColor(Estilo.TEXTO);
        t.setTypeface(null, Typeface.BOLD);
        t.setFocusable(true);
        t.setPadding(dp(16), dp(9), dp(16), dp(9));
        t.setBackground(Estilo.fondo(this, Estilo.FILA, Estilo.FOCO, Estilo.ACENTO));
        t.setOnClickListener(accion);
        return t;
    }

    private int dp(int n) { return Estilo.dp(this, n); }
}
