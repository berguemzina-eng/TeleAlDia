package es.telealdia.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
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
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Pantalla de inicio ligera: la hora, el tiempo, tus favoritas, las entradas y el resto de apps. */
public class Escritorio extends Activity {

    private static final String ENTRADA = "#entrada:", ACCESO = "#acceso:";
    static final String[] SECCIONES = {"Favoritas", "Últimas", "Accesos", "Entradas", "Apps"};
    /** Columnas, ancho y alto de cada tamaño de icono; primero las apps y después las favoritas. */
    private static final int[][] ICONOS = {{6, 130, 73}, {5, 160, 90}, {4, 204, 115}}, FAVORITAS = {{5, 160, 90}, {4, 204, 115}, {3, 277, 156}};
    private static Escritorio aLaVista;

    /** Algo cambió desde el móvil: se vuelve a leer sin esperar a entrar otra vez. */
    static void refrescar() {
        final Escritorio e = aLaVista;
        if (e != null) e.runOnUiThread(() -> { if (!e.isDestroyed()) { e.ponerDia(); e.cargar(); } });
    }

    /** Mi pantalla se ve y no tiene nada delante. */
    static boolean despejada() { return aLaVista != null && aLaVista.hasWindowFocus(); }

    /** La nota fija de la casa; vacía si no hay. */
    static String nota(Context c) { return prefs(c).getString("nota", ""); }

    static void nota(Context c, String t) {
        t = t == null ? "" : t.trim();
        prefs(c).edit().putString("nota", t.substring(0, Math.min(140, t.length()))).apply();
    }

    /** Las cuatro secciones en el orden elegido, aunque lo guardado esté incompleto. */
    static List<String> orden(Context c) {
        List<String> l = Apps.lista(prefs(c), "secciones");
        l.retainAll(Arrays.asList(SECCIONES));
        List<String> r = new ArrayList<>(new LinkedHashSet<>(l));
        // Una sección nueva entra en su sitio, sin mover las que ya estaban ordenadas.
        for (int i = 0; i < SECCIONES.length; i++) if (!r.contains(SECCIONES[i])) r.add(Math.min(i, r.size()), SECCIONES[i]);
        return r;
    }

    private TextView cocina, dormir;
    private final Runnable segundo = this::cadaSegundo;

    /** HDMI o antena. */
    private static final class Entrada {
        String nombre;
        boolean antena;
        Intent abrir;
    }

    private final ExecutorService hilo = Executors.newSingleThreadExecutor();
    // Aparte: si no hay internet, esperar al tiempo no debe retrasar las apps.
    private final ExecutorService hiloTiempo = Executors.newSingleThreadExecutor();
    private final ExecutorService hiloPared = Executors.newSingleThreadExecutor();
    private boolean sinPared;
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
    private TextView hijri, saludo, nota, citas, espacio;
    private Apps.Ficha camara;
    private String movimiento;
    private static final long POCO = 600L << 20;
    private boolean ninos;
    private View salidaNinos;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("escritorio", Context.MODE_PRIVATE); }

    static Set<String> ocultas(SharedPreferences p) { return new TreeSet<>(p.getStringSet("ocultas", new TreeSet<>())); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.cargar(this);
        diseno = Estilo.marca(this);
        ninos = Ninos.activo(this);
        prefs = prefs(this);
        if (b != null) ultima = b.getString("ultima", "");
        raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        Idioma.orientar(raiz);
        fotoPuesta = fotoQueToca();
        clavePared = diseno + "/" + fotoPuesta;
        // Si el fondo ya está hecho se pone al momento; si no, se prepara aparte y la pantalla no espera.
        if (clavePared.equals(claveGuardada) && paredGuardada != null) raiz.setBackground(new BitmapDrawable(getResources(), paredGuardada));
        else { raiz.setBackgroundColor(Estilo.FONDO); prepararPared(fotoPuesta, false); }

        LinearLayout cabecera = new LinearLayout(this);
        cabecera.setGravity(Gravity.CENTER_VERTICAL);
        cabecera.setClipChildren(false);
        cabecera.setClipToPadding(false);
        cabecera.setPadding(dp(48), dp(20), dp(48), dp(4));
        cabecera.addView(reloj("HH:mm", 44, Estilo.TEXTO));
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
        hijri = new TextView(this);
        hijri.setTextSize(14);
        hijri.setTextColor(Estilo.TEXTO);
        hijri.setAlpha(.8f);
        lado.addView(hijri);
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
        avisos = ficha("Tele al Día", v -> aTele(MainActivity.ACTUALIZAR));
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
        if (ninos) {
            avisos.setVisibility(View.GONE);
            ajustes.setVisibility(View.GONE);
            TextView salir = ficha("Salir del modo niños", v -> Pin.verificar(this, "PIN para salir", () -> { Ninos.poner(this, false); recreate(); }));
            salir.setGravity(Gravity.CENTER_VERTICAL);
            salir.setCompoundDrawablePadding(dp(8));
            salir.setCompoundDrawableTintList(ColorStateList.valueOf(Estilo.ACENTO));
            salir.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_candado, 0, 0, 0);
            cabecera.addView(salir);
            salidaNinos = salir;
        }
        raiz.addView(cabecera);
        saludo = new TextView(this);
        saludo.setTextSize(16);
        saludo.setTextColor(Estilo.ACENTO);
        saludo.setTypeface(Estilo.letra(this, true));
        saludo.setPadding(dp(48), dp(4), dp(48), 0);
        raiz.addView(saludo);
        LinearLayout papeles = new LinearLayout(this);
        papeles.setPadding(dp(48), dp(6), dp(48), 0);
        papeles.addView(nota = papel(R.drawable.ic_nota), new LinearLayout.LayoutParams(0, -1, 1));
        papeles.addView(citas = papel(R.drawable.ic_cita), new LinearLayout.LayoutParams(0, -1, 1));
        raiz.addView(papeles);
        // Sin sitio, la tele va lenta y no deja actualizar: se avisa aquí y se arregla con un toque.
        espacio = ficha("", v -> aTele(MainActivity.ACELERAR));
        espacio.setTextSize(15);
        espacio.setTextColor(Estilo.ROJO);
        espacio.setGravity(Gravity.CENTER_VERTICAL);
        espacio.setCompoundDrawablePadding(dp(10));
        espacio.setCompoundDrawableTintList(ColorStateList.valueOf(Estilo.ROJO));
        espacio.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_disco, 0, 0, 0);
        espacio.setVisibility(View.GONE);
        LinearLayout.LayoutParams e = new LinearLayout.LayoutParams(-2, -2);
        e.setMargins(dp(48), dp(8), dp(48), 0);
        raiz.addView(espacio, e);
        ponerDia();

        desplaza = new ScrollView(this);
        desplaza.setVerticalFadingEdgeEnabled(true);
        desplaza.setFadingEdgeLength(dp(22));
        desplaza.setVerticalScrollBarEnabled(false);
        rejilla = new LinearLayout(this);
        rejilla.setOrientation(LinearLayout.VERTICAL);
        rejilla.setClipChildren(false);
        // El margen va aquí dentro para que no se corte el borde de la app elegida.
        rejilla.setClipToPadding(false);
        rejilla.setPadding(dp(48), dp(14), dp(48), dp(30));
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
        aLaVista = this;
        conexion.escuchar();
        reloj.postDelayed(minuto, 60000);
    }

    @Override protected void onStop() {
        if (aLaVista == this) aLaVista = null;
        reloj.removeCallbacks(minuto);
        reloj.removeCallbacks(segundo);
        conexion.callar();
        Encendido.seTapa();
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        Idioma.asegurar();
        // Como pantalla de inicio se abre al encender la tele: así la búsqueda diaria nunca se pierde.
        TrabajoDiario.programar(this);
        if (diseno != Estilo.marca(this)) { recreate(); return; }
        Pin.cerrar();
        ponerDia();
        if (Ninos.agotado(this)) Fin.mostrar(this);
        cargar();
        ponerTiempo();
        pedirTiempo();
        cambiarFoto();
        // Un momento después, para que se vea antes la pantalla y no estorbe a lo que se abre al encender.
        reloj.postDelayed(() -> {
            if (aLaVista != this || !hasWindowFocus()) return;
            if (Cumples.porFelicitar(this)) startActivity(new Intent(this, Felicidades.class));
            else if (!ninos && Novedades.pendientes(this)) Novedades.mostrar(this);
        }, 3000);
    }

    /** Lo que cambia cada día: fecha hijri y saludo de las fiestas. */
    private void ponerDia() {
        hijri.setVisibility(Hijri.visible(this) ? View.VISIBLE : View.GONE);
        hijri.setText(Hijri.texto(this));
        int fiesta = Hijri.ocasion(this);
        StringBuilder t = new StringBuilder(fiesta == Hijri.NADA ? "" : Idioma.t(Hijri.saludo(fiesta)));
        for (Cumples.Cumple x : Cumples.deHoy(this))
            t.append(t.length() > 0 ? "   ·   " : "").append(Idioma.t("Feliz cumpleaños, " + Idioma.literal(x.nombre)));
        long queda = ninos ? Ninos.queda(this) : -1;
        if (queda >= 0) t.append(t.length() > 0 ? "   ·   " : "").append(Idioma.t("Quedan " + (queda + 59999) / 60000 + " minutos"));
        saludo.setText(t);
        saludo.setVisibility(t.length() == 0 ? View.GONE : View.VISIBLE);
        String n = ninos ? "" : nota(this), q = ninos ? "" : Citas.resumen(this);
        nota.setText(n);
        nota.setVisibility(n.isEmpty() ? View.GONE : View.VISIBLE);
        citas.setText(q);
        citas.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
        LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) citas.getLayoutParams();
        p.setMarginStart(n.isEmpty() ? 0 : dp(16));
        citas.setLayoutParams(p);
    }

    /** Un papelito bajo la hora: la nota fija o las citas. */
    private TextView papel(int icono) {
        TextView t = new TextView(this);
        t.setTextSize(16);
        t.setTextColor(Estilo.TEXTO);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(16), dp(5), dp(16), dp(5));
        t.setBackground(Estilo.caja(this, Estilo.PANEL));
        t.setCompoundDrawablePadding(dp(12));
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(icono, 0, 0, 0);
        t.setCompoundDrawableTintList(ColorStateList.valueOf(Estilo.ACENTO));
        return t;
    }

    /** Quien toca el mando ya está eligiendo: no se le abre nada solo. */
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        int k = e.getKeyCode();
        if (k != android.view.KeyEvent.KEYCODE_VOLUME_UP && k != android.view.KeyEvent.KEYCODE_VOLUME_DOWN) Encendido.yaNoAbrir();
        return super.dispatchKeyEvent(e);
    }

    private void aTele(int seccion) {
        Runnable entrar = () -> abrir(new Intent(this, MainActivity.class).putExtra(MainActivity.SECCION, seccion));
        if (Pin.teleCerrada(this)) Pin.verificar(this, "PIN para abrir Tele al Día", () -> { Pin.prolongar(); entrar.run(); });
        else entrar.run();
    }

    private void pedirTiempo() {
        hiloTiempo.execute(() -> { if (new Tiempo(this).actualizar()) runOnUiThread(this::ponerTiempo); });
    }

    /** Mi pantalla puede quedarse abierta horas: la noche, la foto y el tiempo cambian sin tocar nada. */
    private void cadaMinuto() {
        reloj.postDelayed(minuto, 60000);
        Idioma.asegurar();
        // Con una ventana abierta encima se espera, para no cerrarla.
        if (diseno != Estilo.marca(this)) { if (hasWindowFocus()) recreate(); return; }
        cambiarFoto();
        ponerDia();
        ponerTiempo();
        pedirTiempo();
    }

    static String fecha() { return Idioma.derechaAIzquierda() ? "EEEE، d MMMM" : "EEEE, d 'de' MMMM"; }

    private File fotoQueToca() { return Estilo.fondoElegido(this) == Fondos.FOTO ? Fotos.actual(this) : null; }

    /** El último fondo hecho. Se suelta si a la tele le falta memoria. */
    private static Bitmap paredGuardada;
    private static String claveGuardada = "";
    private String clavePared = "";

    private void prepararPared(final File foto, final boolean suave) {
        final String clave = clavePared;
        hiloPared.execute(() -> {
            int tipo = Estilo.fondoElegido(this);
            final Bitmap b = Estilo.imagen(this, tipo, foto, foto != null ? 1920 : 960, foto != null ? 1080 : 540, 95);
            runOnUiThread(() -> {
                if (isDestroyed() || !clave.equals(clavePared)) return;
                paredGuardada = b;
                claveGuardada = clave;
                final BitmapDrawable nueva = new BitmapDrawable(getResources(), b);
                if (!suave) { raiz.setBackground(nueva); return; }
                TransitionDrawable t = new TransitionDrawable(new Drawable[] {raiz.getBackground(), nueva});
                raiz.setBackground(t);
                t.startTransition(1200);
                // Al terminar se suelta la anterior: si no, se irían acumulando en memoria.
                reloj.postDelayed(() -> { if (raiz.getBackground() == t) raiz.setBackground(nueva); }, 1500);
            });
        });
    }

    private void cambiarFoto() {
        File toca = fotoQueToca();
        String clave = diseno + "/" + toca;
        if (clave.equals(clavePared) && !sinPared) return;
        boolean suave = !sinPared && fotoPuesta != null;
        sinPared = false;
        fotoPuesta = toca;
        clavePared = clave;
        prepararPared(toca, suave);
    }

    /** Con otra app delante y poca memoria, el fondo es lo que más ocupa: se suelta y se rehace al volver. */
    @Override public void onTrimMemory(int nivel) {
        super.onTrimMemory(nivel);
        if (nivel < TRIM_MEMORY_BACKGROUND || aLaVista == this) return;
        raiz.setBackgroundColor(Estilo.FONDO);
        paredGuardada = null;
        claveGuardada = "";
        sinPared = true;
        IMAGENES.clear();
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
        t.setText(d.nombre() + "\n" + d.extremos());
        t.setTextSize(13);
        t.setTextColor(Estilo.TEXTO);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPaddingRelative(dp(12), 0, 0, 0);
        t.setCompoundDrawablePadding(dp(6));
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(Tiempo.icono(d.codigo, true), 0, 0, 0);
        t.setCompoundDrawableTintList(ColorStateList.valueOf(Estilo.ACENTO));
        t.setContentDescription(d.nombre() + ": " + Idioma.t(Tiempo.nombre(d.codigo)) + ", " + d.extremos());
        return t;
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        desplaza.smoothScrollTo(0, 0);
        (primera != null ? primera : ninos ? salidaNinos : avisos).requestFocus();
    }

    @Override protected void onDestroy() {
        reloj.removeCallbacksAndMessages(null);
        hilo.shutdown();
        hiloTiempo.shutdown();
        hiloPared.shutdown();
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (ninos) return;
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
            final List<Enlaces.Enlace> enlaces = ninos ? new ArrayList<>() : Enlaces.lista(this);
            final boolean album = !ninos && Fotos.todo(this).length > 0;
            if (ninos) { Set<String> suyas = Ninos.apps(this); apps.removeIf(f -> !suyas.contains(f.paquete)); }
            final List<String> ultimas = Apps.verRecientes(this) ? Apps.lista(prefs, "recientes") : new ArrayList<>();
            final Apps.Ficha camaraYa = ninos ? null : Camara.app(this);
            final String movimientoYa = ninos ? null : Camara.ultima(this);
            final long libre = getFilesDir().getUsableSpace();
            StringBuilder s = new StringBuilder().append(ultimas).append(album).append(Invitados.red(this)).append(Estilo.iconos(this)).append(orden(this)).append(ocultas(prefs)).append(movimientoYa)
                    .append(camaraYa == null ? "" : "camara" + camaraYa.protegida).append('|');
            for (Enlaces.Enlace e : enlaces) s.append(e.nombre).append(e.url).append('|');
            for (Apps.Ficha f : apps) s.append(f.paquete).append('/').append(f.clase).append(f.favorita).append(f.protegida).append('|');
            final List<Entrada> entradas = ninos ? new ArrayList<>() : entradas();
            for (Entrada e : entradas) s.append(e.nombre).append('|');
            final boolean cerrados = Pin.ajustesCerrados(this), tele = Pin.teleCerrada(this);
            final String clave = s.toString();
            final boolean cambia = !clave.equals(pintado);
            // Lo ya cargado se reutiliza; lo que falte se pone después, uno a uno, con las apps ya en pantalla.
            if (cambia) for (Apps.Ficha f : apps) {
                Apps.Ficha antes = IMAGENES.get(f.paquete + "/" + f.clase);
                if (antes != null) { f.imagen = antes.imagen; f.cartel = antes.cartel; }
            }
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                avisos.setText(Idioma.t(nuevas == 0 ? "Tele al Día" : nuevas == 1 ? "1 actualización" : nuevas + " actualizaciones"));
                ajustes.setCompoundDrawablesRelativeWithIntrinsicBounds(cerrados ? R.drawable.ic_candado : 0, 0, 0, 0);
                avisos.setCompoundDrawablesRelativeWithIntrinsicBounds(tele ? R.drawable.ic_candado : 0, 0, 0, 0);
                espacio.setVisibility(!ninos && libre < POCO ? View.VISIBLE : View.GONE);
                espacio.setText(Idioma.t("Queda poco espacio en la tele: " + Logica.tamano(libre)));
                avisos.setTextColor(nuevas == 0 ? Estilo.TEXTO : Estilo.ACENTO);
                if (cambia) { pintado = clave; camara = camaraYa; movimiento = movimientoYa; pintar(apps, entradas, enlaces, album, ultimas); traerImagenes(apps); }
                else cadaSegundo();
            });
        });
    }

    /** Los carteles de las apps, para no volver a leerlos cada vez que cambia algo. */
    private static final Map<String, Apps.Ficha> IMAGENES = new ConcurrentHashMap<>();

    private void traerImagenes(final List<Apps.Ficha> apps) {
        final Set<String> estan = new HashSet<>();
        hiloPared.execute(() -> {
            for (final Apps.Ficha f : apps) {
                if (isDestroyed()) return;
                estan.add(f.paquete + "/" + f.clase);
                if (f.imagen != null) continue;
                Apps.ponerImagen(this, f);
                if (f.imagen == null) continue;
                IMAGENES.put(f.paquete + "/" + f.clase, f);
                runOnUiThread(() -> {
                    List<FrameLayout> l = cajas.get(f.paquete);
                    if (l != null) for (FrameLayout v : l) dibujar(v, f);
                });
            }
            if (!ninos) IMAGENES.keySet().retainAll(estan);
        });
    }

    /** Dónde está cada app: puede salir en su sección y entre las últimas. */
    private final Map<String, List<FrameLayout>> cajas = new java.util.HashMap<>();

    private void dibujar(FrameLayout caja, Apps.Ficha f) {
        ImageView im = new ImageView(this);
        // Cada caja con su copia: la misma imagen en dos sitios se pelearía por el tamaño.
        im.setImageDrawable(f.imagen.getConstantState() == null ? f.imagen : f.imagen.getConstantState().newDrawable(getResources()));
        im.setScaleType(f.cartel ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        int lado = f.cartel ? -1 : caja.getLayoutParams().height * 58 / 100;
        // Debajo del candado, si lo hay.
        caja.addView(im, 0, new FrameLayout.LayoutParams(lado, lado, Gravity.CENTER));
    }

    private void entrar(Apps.Ficha f) {
        if (f.protegida) Pin.verificar(this, "PIN para abrir " + Idioma.literal(f.nombre), () -> abrir(f)); else abrir(f);
    }

    private void abrir(Apps.Ficha f) {
        abrir(f.abrir);
        Apps.abierta(this, f.paquete);
    }

    private void entrar(Enlaces.Enlace e) {
        Runnable ya = () -> abrir(Enlaces.abrir(this, e.url));
        if (Enlaces.protegido(this, e.url)) Pin.verificar(this, "PIN para abrir " + Idioma.literal(e.nombre), ya); else ya.run();
    }

    private void opciones(final Apps.Ficha f) {
        if (ninos) return;
        if (f.protegida) Pin.verificar(this, "PIN para cambiar " + Idioma.literal(f.nombre), () -> menu(f)); else menu(f);
    }

    private void menu(final Apps.Ficha f) {
        String[] textos = {f.favorita ? "Quitar de favoritas" : "Añadir a favoritas", "Mover al principio",
                f.protegida ? "Quitar el PIN de esta app" : "Pedir PIN para abrirla", "Ocultar", "Información y desinstalar"};
        new Dialogo(this).setTitle(Idioma.literal(f.nombre)).setItems(textos, (d, n) -> {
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
                            Idioma.aviso(this, "PIN guardado. " + Idioma.literal(f.nombre) + " lo pedirá al abrirse, igual que Ajustes, Play Store y Tele al Día.", Toast.LENGTH_LONG);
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

    private void pintar(List<Apps.Ficha> apps, List<Entrada> entradas, List<Enlaces.Enlace> enlaces, boolean album, List<String> ultimas) {
        boolean estreno = rejilla.getChildCount() == 0;
        rejilla.removeAllViews();
        cajas.clear();
        primera = null;
        // La primera vez entra con un fundido corto.
        if (estreno) {
            rejilla.setAlpha(0f);
            rejilla.setTranslationY(dp(14));
            rejilla.animate().alpha(1f).translationY(0).setDuration(260).start();
        }
        if (ninos) {
            List<View> suyas = new ArrayList<>();
            for (Apps.Ficha f : apps) suyas.add(cartel(f, "ninos", 115));
            seccion(suyas.isEmpty() ? null : "¿A qué jugamos?", suyas, 4, 204);
            (primera != null ? primera : salidaNinos).requestFocus();
            return;
        }
        List<Apps.Ficha> favoritas = new ArrayList<>(), resto = new ArrayList<>();
        for (Apps.Ficha f : apps) (f.favorita ? favoritas : resto).add(f);

        int[] chico = ICONOS[Estilo.iconos(this)], grande = FAVORITAS[Estilo.iconos(this)];
        cocina = dormir = null;
        for (String cual : orden(this)) {
            List<View> vistas = new ArrayList<>();
            switch (cual) {
                case "Favoritas":
                    for (Apps.Ficha f : favoritas) vistas.add(cartel(f, cual, grande[2]));
                    seccion(cual, vistas, grande[0], grande[1]);
                    break;
                case "Últimas":
                    for (String u : ultimas) for (Apps.Ficha f : apps) if (f.paquete.equals(u)) { vistas.add(cartel(f, cual, 73)); break; }
                    // Con una sola no hay nada que elegir.
                    if (vistas.size() > 1) seccion(cual, vistas, 6, 130);
                    break;
                case "Accesos":
                    if (muestra("camara") && (camara != null || movimiento != null)) vistas.add(botonCamara(camara, movimiento));
                    if (album && muestra("album")) vistas.add(acceso("Álbum de fotos", R.drawable.ic_foto, v -> abrir(new Intent(this, Album.class)), oculta("album")));
                    if (Invitados.hay(this) && muestra("invitados")) vistas.add(acceso("Wifi para invitados", R.drawable.ic_wifi, v -> invitados(), oculta("invitados")));
                    if (muestra("cocina")) vistas.add(cocina = (TextView) acceso("Temporizador", R.drawable.ic_reloj, v -> cuenta(Cuenta.COCINA), oculta("cocina")));
                    if (muestra("dormir")) vistas.add(dormir = (TextView) acceso("Dormir", R.drawable.ic_dormir, v -> cuenta(Cuenta.DORMIR), oculta("dormir")));
                    for (Enlaces.Enlace e : enlaces) vistas.add(acceso(Idioma.literal(e.nombre), R.drawable.ic_enlace, v -> entrar(e), v -> {
                        new Dialogo(this).setTitle(Idioma.literal(e.nombre)).setItems(new String[] {"Quitar este enlace"}, (d, n) -> { Enlaces.quitar(this, e.url); cargar(); }).show();
                        return true;
                    }));
                    seccion(cual, vistas, 4, 204);
                    break;
                case "Entradas":
                    for (Entrada e : entradas) vistas.add(boton(e));
                    seccion(cual, vistas, 5, 160);
                    break;
                default:
                    for (Apps.Ficha f : resto) vistas.add(cartel(f, cual, chico[2]));
                    seccion(cual, vistas, chico[0], chico[1]);
            }
        }
        cadaSegundo();

        View v = rejilla.findViewWithTag(ultima);
        // Si cambió de sección, por ejemplo al hacerla favorita, se busca donde esté ahora.
        List<FrameLayout> donde = cajas.get(ultima.substring(ultima.indexOf('/') + 1));
        if (v == null && donde != null) v = donde.get(0);
        if (v == null) v = primera;
        (v != null ? v : avisos).requestFocus();
    }

    private boolean muestra(String acceso) { return !ocultas(prefs).contains(ACCESO + acceso); }

    private View.OnLongClickListener oculta(final String acceso) {
        return v -> {
            new Dialogo(this).setTitle(null).setItems(new String[] {"Ocultar este botón"}, (d, n) -> ocultar(acceso)).show();
            return true;
        };
    }

    private void ocultar(String acceso) {
        Set<String> s = ocultas(prefs);
        s.add(ACCESO + acceso);
        prefs.edit().putStringSet("ocultas", s).apply();
        Idioma.aviso(this, "Para recuperarlo: Tele al Día, Mi pantalla", Toast.LENGTH_LONG);
        cargar();
    }

    /** Abre la cámara, con la hora del último movimiento. Sin la app en la tele, enseña la última foto. */
    private View botonCamara(final Apps.Ficha f, final String hora) {
        View v = acceso("Cámara", R.drawable.ic_camara, x -> { if (f != null) entrar(f); else ultimaFoto(); }, x -> {
            final boolean hay = hora != null && Camara.foto(this).exists();
            new Dialogo(this).setTitle("Cámara").setItems(hay ? new String[] {"Ver el último movimiento", "Ocultar este botón"} : new String[] {"Ocultar este botón"}, (d, n) -> {
                if (!hay || n == 1) ocultar("camara");
                else if (f != null && f.protegida) Pin.verificar(this, "PIN para abrir " + Idioma.literal(f.nombre), this::ultimaFoto);
                else ultimaFoto();
            }).show();
            return true;
        });
        if (hora != null) ((TextView) v).setText(Idioma.t("Cámara") + "  ·  " + Idioma.cifras(hora));
        if (hora != null) v.setContentDescription(Idioma.t("Cámara") + ". " + Idioma.t("Último movimiento") + " " + hora);
        return v;
    }

    private void ultimaFoto() {
        try { startActivity(Camara.verUltima(this)); }
        catch (java.io.IOException | RuntimeException e) { Idioma.aviso(this, "No se puede abrir", Toast.LENGTH_SHORT); }
    }

    // ---------- Temporizadores y wifi ----------

    /** Lo que falta, segundo a segundo, solo mientras haya algo contando. */
    private void cadaSegundo() {
        reloj.removeCallbacks(segundo);
        long a = Cuenta.queda(this, Cuenta.COCINA), b = Cuenta.queda(this, Cuenta.DORMIR);
        if (cocina != null) cocina.setText(a > 0 ? Idioma.cifras(Cuenta.reloj(a)) : Idioma.t("Temporizador"));
        if (dormir != null) dormir.setText(b > 0 ? Idioma.t("Dormir") + "  " + Idioma.cifras(Cuenta.reloj(b)) : Idioma.t("Dormir"));
        if (aLaVista == this && (a > 0 || b > 0)) reloj.postDelayed(segundo, 1000);
    }

    private void cuenta(final String cual) {
        final boolean es = cual.equals(Cuenta.COCINA), puesto = Cuenta.queda(this, cual) > 0;
        final int[] minutos = es ? new int[] {5, 10, 20, 30, 60} : new int[] {15, 30, 60, 90, 120};
        String[] t = new String[minutos.length + (puesto ? 1 : 0)];
        if (puesto) t[0] = "Quitarlo";
        for (int i = 0; i < minutos.length; i++) t[i + (puesto ? 1 : 0)] = minutos[i] + " minutos";
        new Dialogo(this).setTitle(es ? "Avisar dentro de" : "Parar la tele dentro de").setItems(t, (d, n) -> {
            if (puesto) n--;
            Cuenta.poner(this, cual, n < 0 ? 0 : minutos[n]);
            if (!es && n >= 0 && !Encendido.permitido(this))
                Idioma.aviso(this, "Para que funcione con otra app abierta, activa «Salir siempre al encender la tele».", Toast.LENGTH_LONG);
            cadaSegundo();
        }).show();
    }

    private void invitados() {
        LinearLayout caja = new LinearLayout(this);
        caja.setGravity(Gravity.CENTER_VERTICAL);
        caja.setPadding(dp(24), dp(14), dp(24), dp(8));
        ImageView qr = new ImageView(this);
        qr.setImageBitmap(MainActivity.dibujarQr(Invitados.texto(Invitados.red(this), Invitados.clave(this))));
        qr.setContentDescription(Idioma.t("Código QR"));
        caja.addView(qr, new LinearLayout.LayoutParams(dp(230), dp(230)));
        TextView t = new TextView(this);
        t.setText(Idioma.t("Apunta con la cámara del móvil y toca Conectar.") + "\n\n" + Invitados.red(this));
        t.setTextSize(20);
        t.setTextColor(Estilo.TEXTO);
        t.setPaddingRelative(dp(26), 0, 0, 0);
        caja.addView(t, new LinearLayout.LayoutParams(dp(300), -2));
        AlertDialog d = new Dialogo(this).setTitle("Wifi para invitados").setView(caja).setNegativeButton("Cerrar", null).create();
        d.show();
        d.getWindow().setLayout(dp(630), -2);
    }

    private void seccion(String titulo, List<View> vistas, int columnas, int ancho) {
        if (vistas.isEmpty()) return;
        if (titulo != null) {
            TextView t = new TextView(this);
            t.setText(Idioma.t(titulo));
            t.setTextSize(14);
            t.setTextColor(Estilo.TEXTO);
            t.setAlpha(.72f);
            t.setTypeface(Estilo.letra(this, true));
            t.setPadding(0, 0, 0, dp(5));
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
        return acceso(e.nombre, e.antena ? R.drawable.ic_antena : R.drawable.ic_hdmi, v -> abrir(e.abrir), v -> {
            new Dialogo(this).setTitle(e.nombre).setItems(new String[] {"Ocultar este botón"}, (d, n) -> {
                Set<String> s = ocultas(prefs);
                s.add(ENTRADA + e.nombre);
                prefs.edit().putStringSet("ocultas", s).apply();
                Idioma.aviso(this, "Para recuperarlo: Tele al Día, Mi pantalla", Toast.LENGTH_LONG);
                cargar();
            }).show();
            return true;
        });
    }

    private View acceso(String nombre, int icono, View.OnClickListener accion, View.OnLongClickListener larga) {
        TextView t = new TextView(this);
        t.setText(Idioma.t(nombre));
        t.setTextSize(16);
        t.setTextColor(Estilo.TEXTO);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPaddingRelative(dp(16), dp(11), dp(12), dp(11));
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(icono, 0, 0, 0);
        t.setCompoundDrawableTintList(ColorStateList.valueOf(Estilo.ACENTO));
        t.setCompoundDrawablePadding(dp(12));
        t.setFocusable(true);
        t.setBackground(Estilo.fondo(this, Estilo.FILA, Estilo.FOCO, Estilo.ACENTO));
        t.setOnFocusChangeListener((v, si) -> { Estilo.crecer(v, si, 1.04f); if (si) arriba(v); });
        t.setOnClickListener(accion);
        if (larga != null) t.setOnLongClickListener(larga);
        if (primera == null) primera = t;
        return t;
    }

    /** En la primera fila se sube del todo, para que se vea también su título. */
    private void arriba(final View v) {
        v.post(() -> {
            if (!v.isAttachedToWindow() || !v.hasFocus()) return;
            android.graphics.Rect r = new android.graphics.Rect(0, 0, v.getWidth(), v.getHeight());
            rejilla.offsetDescendantRectToMyCoords(v, r);
            if (r.top < dp(60)) desplaza.smoothScrollTo(0, 0);
        });
    }

    private View cartel(final Apps.Ficha f, final String donde, int alto) {
        LinearLayout todo = new LinearLayout(this);
        todo.setOrientation(LinearLayout.VERTICAL);
        todo.setClipChildren(false);
        final FrameLayout caja = new FrameLayout(this);
        caja.setBackground(Estilo.fondo(this, Estilo.FILA, Estilo.FOCO, Estilo.ACENTO));
        caja.setForeground(Estilo.fondo(this, Color.TRANSPARENT, Color.TRANSPARENT, Estilo.ACENTO));
        caja.setClipToOutline(true);
        caja.setFocusable(true);
        caja.setContentDescription(f.protegida ? Idioma.t(Idioma.literal(f.nombre) + ", con PIN") : f.nombre);
        caja.setTag(donde + "/" + f.paquete);
        cajas.computeIfAbsent(f.paquete, k -> new ArrayList<>()).add(caja);
        if (primera == null) primera = caja;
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
        nombre.setAlpha(.7f);
        nombre.setSingleLine(true);
        nombre.setEllipsize(TextUtils.TruncateAt.END);
        nombre.setGravity(Gravity.CENTER_HORIZONTAL);
        nombre.setPadding(0, dp(5), 0, 0);
        caja.setOnFocusChangeListener((v, si) -> {
            Estilo.crecer(v, si, 1.09f);
            if (si) arriba(v);
            nombre.animate().alpha(si ? 1f : .7f).translationY(si ? dp(4) : 0).setDuration(170).start();
        });
        caja.setOnClickListener(v -> { ultima = donde + "/" + f.paquete; entrar(f); });
        caja.setOnLongClickListener(v -> { ultima = donde + "/" + f.paquete; opciones(f); return true; });
        todo.addView(caja, new LinearLayout.LayoutParams(-1, dp(alto)));
        if (f.imagen != null) dibujar(caja, f);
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
        t.setTypeface(Estilo.letra(this, true));
        t.setFocusable(true);
        t.setPadding(dp(16), dp(6), dp(16), dp(6));
        t.setBackground(Estilo.fondo(this, Estilo.FILA, Estilo.FOCO, Estilo.ACENTO));
        t.setOnFocusChangeListener((v, si) -> { Estilo.crecer(v, si, 1.05f); if (si && desplaza != null) desplaza.smoothScrollTo(0, 0); });
        t.setOnClickListener(accion);
        return t;
    }

    private int dp(int n) { return Estilo.dp(this, n); }
}
