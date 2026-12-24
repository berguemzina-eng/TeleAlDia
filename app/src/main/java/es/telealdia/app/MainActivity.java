package es.telealdia.app;

import static es.telealdia.app.Estilo.*;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.tv.TvContract;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONException;

public class MainActivity extends Activity {
    static final String SECCION = "seccion";
    private static final String ENFOCAR = "enfocar";
    static final int INICIO = 0, ACTUALIZAR = 1, ACELERAR = 2, PANTALLA = 3, DISENO = 4, ANDROID = 5, FUENTES = 6, ACERCA = 7;
    private static final String[] SECCIONES = {"Inicio", "Actualizar", "Acelerar", "Mi pantalla", "Diseño", "Android", "Fuentes", "Acerca de"};
    private static final int[] ICONOS = {R.drawable.ic_inicio, R.drawable.ic_actualizar, R.drawable.ic_acelerar,
            R.drawable.ic_pantalla, R.drawable.ic_diseno, R.drawable.ic_android, R.drawable.ic_fuentes, R.drawable.ic_acerca};

    private final ExecutorService hilo = Executors.newSingleThreadExecutor();
    private final ExecutorService hiloIconos = Executors.newSingleThreadExecutor();
    private final AtomicBoolean cancelar = new AtomicBoolean();
    private Fuentes fuentes;
    private Historial historial;
    private long fechaCargada;
    private boolean ocupado;
    private int seccion;
    private List<Hallazgo> hallazgos;      // null: aún no se ha buscado

    private LinearLayout raiz, menu, contenido;
    private boolean pidiendoPin;
    private ScrollView desplaza;
    private TextView estado;
    private ProgressBar barra;
    private View principal;
    private Button todas;
    private final Map<Hallazgo, TextView[]> filas = new HashMap<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.cargar(this);
        fuentes = new Fuentes(this);
        historial = new Historial(this);
        borrarDescargas();
        ArchivoPropio.archivo(this).delete();
        TrabajoDiario.programar(this);
        raiz = new LinearLayout(this);
        raiz.setBackgroundColor(FONDO);

        menu = zona(View.FOCUS_RIGHT);
        menu.setBackgroundColor(PANEL);
        menu.setPadding(dp(36), dp(30), dp(16), dp(20));
        TextView marca = texto("Tele al Día", 22, TEXTO, true);
        marca.setPadding(dp(12), 0, 0, dp(20));
        menu.addView(marca);
        for (int i = 0; i < SECCIONES.length; i++) {
            final int n = i;
            TextView t = texto(SECCIONES[i], 17, TEXTO, false);
            t.setPadding(dp(12), dp(11), dp(12), dp(11));
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setCompoundDrawablesRelativeWithIntrinsicBounds(ICONOS[i], 0, 0, 0);
            t.setCompoundDrawablePadding(dp(12));
            t.setFocusable(true);
            t.setBackground(fondo(PANEL, FOCO, ACENTO));
            t.setOnClickListener(v -> mostrar(n));
            menu.addView(t, margen(-1, -2, 4));
        }
        raiz.addView(menu, new LinearLayout.LayoutParams(dp(220), -1));

        LinearLayout derecha = zona(View.FOCUS_LEFT);
        derecha.setPadding(dp(32), dp(32), dp(48), 0);
        desplaza = new ScrollView(this);
        desplaza.setFillViewport(false);
        desplaza.setClipToPadding(false);
        desplaza.setPadding(0, 0, 0, dp(20));
        contenido = columna();
        desplaza.addView(contenido);
        derecha.addView(desplaza, new LinearLayout.LayoutParams(-1, 0, 1));
        estado = texto("", 15, SUAVE, false);
        estado.setMaxLines(2);
        estado.setPadding(0, dp(8), 0, dp(6));
        derecha.addView(estado);
        barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        barra.setMax(1000);
        barra.setVisibility(View.INVISIBLE);
        LinearLayout.LayoutParams pb = new LinearLayout.LayoutParams(-1, dp(6));
        pb.bottomMargin = dp(27);
        derecha.addView(barra, pb);
        raiz.addView(derecha, new LinearLayout.LayoutParams(0, -1, 1));
        setContentView(raiz);
        recargar();
        mostrar(getIntent().getIntExtra(SECCION, INICIO));
        principal.requestFocus();
        if (historial.caducado()) buscar(true);
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (!i.hasExtra(SECCION)) return;
        mostrar(i.getIntExtra(SECCION, INICIO));
        principal.requestFocus();
    }

    @Override protected void onStart() {
        super.onStart();
        // Abierta por el usuario, venga de donde venga: Mi pantalla no debe taparla.
        Encendido.elegido = true;
    }

    @Override protected void onPause() {
        // Quien ya entró con el PIN puede ir a Ajustes o instalar algo y volver sin repetirlo.
        if (raiz.getVisibility() == View.VISIBLE) Pin.prolongar();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        boolean cerrada = Pin.teleCerrada(this) && !Pin.abierto();
        raiz.setVisibility(cerrada ? View.INVISIBLE : View.VISIBLE);
        if (cerrada && !pidiendoPin) {
            pidiendoPin = true;
            Pin.verificar(this, "PIN para abrir Tele al Día", () -> {
                pidiendoPin = false;
                Pin.prolongar();
                raiz.setVisibility(View.VISIBLE);
                principal.requestFocus();
            }, this::finish);
        }
        if (seccion == PANTALLA && !ocupado) { mostrar(PANTALLA); principal.requestFocus(); }
        // La búsqueda diaria pudo terminar mientras la app estaba en segundo plano.
        if (!ocupado && historial.fecha() > fechaCargada) {
            recargar();
            if (seccion <= ACTUALIZAR) { mostrar(seccion); principal.requestFocus(); }
        }
    }

    private void recargar() {
        fechaCargada = historial.fecha();
        hallazgos = historial.cargar();
    }

    @Override protected void onDestroy() {
        cancelar.set(true);
        hilo.shutdown();
        hiloIconos.shutdown();
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (seccion != INICIO) { mostrar(INICIO); principal.requestFocus(); }
        else super.onBackPressed();
    }

    // ---------- Pantallas ----------

    private void mostrar(int n) {
        seccion = n;
        contenido.removeAllViews();
        filas.clear();
        principal = null;
        todas = null;
        desplaza.scrollTo(0, 0);
        for (int i = 0; i < SECCIONES.length; i++) {
            TextView t = (TextView) menu.getChildAt(i + 1);
            t.setTextColor(i == n ? ACENTO : TEXTO);
            t.setCompoundDrawableTintList(ColorStateList.valueOf(i == n ? ACENTO : SUAVE));
            t.setTypeface(null, i == n ? Typeface.BOLD : Typeface.NORMAL);
        }
        switch (n) {
            case INICIO: inicio(); break;
            case ACTUALIZAR: actualizar(); break;
            case ACELERAR: acelerar(); break;
            case PANTALLA: miPantalla(); break;
            case DISENO: diseno(); break;
            case ANDROID: sistema(); break;
            case FUENTES: pantallaFuentes(); break;
            default: acerca();
        }
        if (!ocupado) estado.setText("");
    }

    private void inicio() {
        titulo("Tu tele", Build.MANUFACTURER + " " + Build.MODEL);
        principal = boton(textoPrincipal(), true, v -> buscarOParar());
        final int n = Historial.porActualizar(hallazgos);
        if (n > 0) boton(n == 1 ? "Ver 1 actualización" : "Ver " + n + " actualizaciones", false, v -> {
            mostrar(ACTUALIZAR);
            (todas != null ? todas : principal).requestFocus();
        });
        LinearLayout tarjetas = new LinearLayout(this);
        tarjetas.setPadding(0, dp(12), 0, dp(6));
        boolean sabe = hallazgos != null && fechaCargada > 0;
        tarjeta(tarjetas, "Apps", !sabe ? "Sin buscar" : n == 0 ? "Al día" : n == 1 ? "1 pendiente" : n + " pendientes",
                sabe ? "Se buscó " + cuando(fechaCargada) : "Pulsa Buscar", -1, !sabe ? TEXTO : n > 0 ? ACENTO : VERDE);
        long libre = espacioLibre(), total = new StatFs(Environment.getDataDirectory().getPath()).getTotalBytes();
        boolean poco = libre < 2L << 30;
        tarjeta(tarjetas, "Almacenamiento", Logica.tamano(libre) + " libres", poco ? "Poco: borra alguna app" : "de " + Logica.tamano(total),
                1f - libre / (float) total, poco ? ROJO : TEXTO);
        ActivityManager.MemoryInfo m = memoria();
        tarjeta(tarjetas, "Memoria", Logica.tamano(m.availMem) + " libres", "de " + Logica.tamano(m.totalMem),
                1f - m.availMem / (float) m.totalMem, m.lowMemory ? ROJO : TEXTO);
        contenido.addView(tarjetas);
        dato("Android", Build.VERSION.RELEASE + "  ·  parche de seguridad " + parche(), TEXTO);
        boolean b64 = Build.SUPPORTED_64_BIT_ABIS.length > 0;
        dato("Procesador", (b64 ? "64 bits" : "32 bits") + "  ·  " + Build.SUPPORTED_ABIS[0], TEXTO);
    }

    /** Dato grande con una barra de lo ocupado. Con usado negativo, sin barra. */
    private void tarjeta(LinearLayout fila, String nombre, String valor, String detalle, float usado, int color) {
        LinearLayout t = columna();
        t.setPadding(dp(16), dp(14), dp(16), dp(14));
        t.setBackground(Estilo.caja(this, PANEL));
        t.addView(texto(nombre, 14, SUAVE, false));
        TextView v = texto(valor, 20, color, true);
        v.setSingleLine(true);
        t.addView(v);
        t.addView(texto(detalle, 13, SUAVE, false));
        if (usado >= 0) {
            LinearLayout riel = new LinearLayout(this);
            riel.setBackground(Estilo.caja(this, FILA));
            View lleno = new View(this);
            lleno.setBackground(Estilo.caja(this, color == ROJO ? ROJO : ACENTO));
            riel.addView(lleno, new LinearLayout.LayoutParams(0, -1, Math.max(.02f, usado)));
            riel.addView(new View(this), new LinearLayout.LayoutParams(0, -1, Math.max(0f, 1f - usado)));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(6));
            p.topMargin = dp(10);
            t.addView(riel, p);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
        if (fila.getChildCount() > 0) p.leftMargin = dp(12);
        fila.addView(t, p);
    }

    private void actualizar() {
        titulo("Actualizar apps", "Solo se ofrece lo que sirve para el procesador y el Android de esta tele.");
        principal = boton(textoPrincipal(), true, v -> buscarOParar());
        if (hallazgos == null) return;
        int listas = 0, play = 0;
        for (Hallazgo h : hallazgos) {
            if (h.estado == Hallazgo.Estado.ACTUALIZAR) listas++;
            if (h.estado == Hallazgo.Estado.PLAY) play++;
        }
        if (listas > 1) todas = boton("Actualizar las " + listas, false, v -> {
            List<Hallazgo> cola = new ArrayList<>();
            for (Hallazgo h : hallazgos) if (h.estado == Hallazgo.Estado.ACTUALIZAR) cola.add(h);
            procesar(cola);
        });
        if (play > 0) boton(play == 1 ? "Abrir Google Play (1 app suya)" : "Abrir Google Play (" + play + " apps suyas)", false,
                v -> abrir(new Intent("com.google.android.finsky.VIEW_MY_DOWNLOADS").setPackage("com.android.vending"),
                        getPackageManager().getLeanbackLaunchIntentForPackage("com.android.vending"),
                        getPackageManager().getLaunchIntentForPackage("com.android.vending")));
        if (hallazgos.isEmpty()) parrafo("No hay apps instaladas que comprobar.");
        for (final Hallazgo h : hallazgos) {
            TextView[] t = fila(h.nombre, "", h.versionActual == null ? null : h.paquete, v -> alPulsar(h));
            filas.put(h, t);
            pintar(h);
        }
    }

    private void acelerar() {
        ActivityManager.MemoryInfo m = memoria();
        titulo("Acelerar la tele", "Memoria libre: " + Logica.tamano(m.availMem) + " de " + Logica.tamano(m.totalMem)
                + "  ·  Espacio libre: " + Logica.tamano(espacioLibre()));
        principal = boton("Opciones de desarrollador (animaciones a 0,5x)", true, v -> {
            if (Settings.Global.getInt(getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 0)
                decir("Primero actívalas: en Información, pulsa 7 veces sobre Compilación.", ACENTO);
            else abrir(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        });
        subtitulo("Tus apps, de mayor a menor");
        parrafo("Pulsa una para borrar su caché o desinstalarla. El tamaño no incluye sus datos.");
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = new ArrayList<>();
        for (ApplicationInfo a : pm.getInstalledApplications(0))
            if ((a.flags & ApplicationInfo.FLAG_SYSTEM) == 0 && !a.packageName.equals(getPackageName())) apps.add(a);
        apps.sort((x, y) -> Long.compare(peso(y), peso(x)));
        for (final ApplicationInfo a : apps) {
            fila(String.valueOf(pm.getApplicationLabel(a)), Logica.tamano(peso(a)), a.packageName, v ->
                    abrir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.packageName))));
        }
    }

    private void sistema() {
        titulo("Android de la tele", "Tienes Android " + Build.VERSION.RELEASE + ", con parche de seguridad " + parche() + ".");
        principal = boton("Buscar en Xiaomi", true, v -> abrir(
                new Intent("android.settings.SYSTEM_UPDATE_SETTINGS"),
                new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
                new Intent(Settings.ACTION_SETTINGS)));
        boton("Abrir Ajustes", false, v -> abrir(new Intent(Settings.ACTION_SETTINGS)));
        parrafo("El sistema solo lo puede actualizar Xiaomi, porque va firmado con su clave. Este botón abre su buscador oficial: si hay una versión nueva para tu modelo, saldrá ahí.");
        parrafo("Compilación: " + Build.DISPLAY);
    }

    private void miPantalla() {
        titulo("Mi pantalla", "Una pantalla de inicio ligera: tus apps y la hora, sin anuncios ni recomendaciones.");
        principal = boton("Abrir mi pantalla", true, v -> startActivity(new Intent(this, Escritorio.class)));
        final ResolveInfo inicio = inicioActual();
        String quien = inicio == null ? "" : inicio.activityInfo.packageName;
        boolean mia = getPackageName().equals(quien);
        final boolean activa = botonInicioActivo();
        boolean sola = mia && !hayOtroInicio();
        if (!sola) boton(mia ? "Volver a la de Xiaomi" : activa ? "Cancelar" : "Usarla como pantalla de inicio", false, v -> usarComoInicio(!activa));
        final int ocultas = Escritorio.ocultas(Escritorio.prefs(this)).size();
        if (ocultas > 0) boton("Volver a mostrar lo oculto (" + ocultas + ")", false, v -> {
            Escritorio.prefs(this).edit().remove("ocultas").apply();
            mostrar(PANTALLA);
            principal.requestFocus();
        });
        if (mia) {
            parrafo("Es la pantalla de inicio de tu tele: sale al encenderla y con el botón Inicio.");
        } else if (activa && "android".equals(quien)) {
            parrafo("Pulsa Inicio en el mando, elige «Mi pantalla» y después «Siempre».");
        } else if (activa && inicio != null) {
            subtitulo("Falta un paso, desde el móvil");
            parrafo("Esta tele reserva el botón Inicio para «" + inicio.loadLabel(getPackageManager())
                    + "». Desactívala con este comando ADB (IP de la tele: " + ip() + "):");
            comando("pm disable-user --user 0 " + quien);
            parrafo("Después espera medio minuto antes de apagar la tele.");
            Escritorio.prefs(this).edit().putString("fabrica", quien).apply();
            parrafo("No la borra. Para recuperarla:");
            comando("pm enable " + quien);
        }
        subtitulo("Ajustes de Mi pantalla");
        final String ciudad = new Tiempo(this).ciudad();
        fila("El tiempo", ciudad == null ? "Elegir ciudad" : ciudad, null, v -> elegirCiudad());
        final boolean pedido = Encendido.pedido(this), permitido = Encendido.permitido(this);
        fila("Salir siempre al encender la tele", !pedido ? "Desactivado" : permitido ? "Activado" : "Falta el permiso", null, v -> {
            Encendido.pedir(this, !pedido || !permitido);
            if (pedido && permitido) { volverAPantalla("Desactivado."); return; }
            if (permitido) { volverAPantalla("Listo. Saldrá Mi pantalla cada vez que enciendas la tele."); return; }
            abrir(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())),
                    new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
                    new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        });
        if (pedido) fila("Registro de encendido", "Ver", null, v -> verRegistro());
        if (pedido && !permitido) {
            parrafo("Falta permitir a Tele al Día «Mostrar sobre otras aplicaciones» en Ajustes. Si tu tele no lo enseña, usa este comando ADB desde el móvil:");
            comando("appops set " + getPackageName() + " SYSTEM_ALERT_WINDOW allow");
        }
        fila("PIN para niños", Pin.activo(this) ? "Activado" : "Desactivado", null, v -> ajustarPin());
        fila("Salvapantallas con reloj", "Elegir en Ajustes", null, v -> {
            decir("En Ajustes: Preferencias del dispositivo > Salvapantallas > elige «Reloj de Tele al Día».", ACENTO);
            abrir(new Intent(Settings.ACTION_DREAM_SETTINGS),
                    new Intent(Intent.ACTION_MAIN).setClassName("com.android.tv.settings", "com.android.tv.settings.device.display.daydream.DaydreamActivity"),
                    new Intent(Settings.ACTION_DISPLAY_SETTINGS), new Intent(Settings.ACTION_SETTINGS));
        });
        parrafo("Deja pulsado OK sobre una app para hacerla favorita, moverla, ponerle PIN, ocultarla o desinstalarla.");
        if (sola) {
            subtitulo("Recuperar la pantalla de Xiaomi");
            parrafo("Usa este comando ADB desde el móvil (IP de la tele: " + ip() + "). Hazlo antes de desinstalar esta app.");
            comando("pm enable " + deFabrica());
        }
    }

    private void verRegistro() {
        ResolveInfo tele = getPackageManager().resolveActivity(new Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI), 0);
        ResolveInfo inicio = inicioActual();
        String t = "Permiso: " + (Encendido.permitido(this) ? "sí" : "NO")
                + "  ·  Inicio: " + (inicio == null ? "?" : inicio.activityInfo.packageName)
                + "\nApp de canales: " + (tele == null ? "?" : tele.activityInfo.packageName) + "\n\n" + Encendido.registro();
        TextView v = texto(t, 14, TEXTO, false);
        v.setTypeface(Typeface.MONOSPACE);
        v.setPadding(dp(24), dp(8), dp(24), dp(8));
        ScrollView s = new ScrollView(this);
        s.addView(v);
        new AlertDialog.Builder(this).setTitle("Registro de encendido").setView(s).setPositiveButton("Cerrar", null).show();
    }

    private void elegirCiudad() {
        final EditText campo = new EditText(this);
        campo.setHint("Nombre de la ciudad");
        campo.setSingleLine(true);
        campo.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        LinearLayout caja = columna();
        caja.setPadding(dp(24), dp(12), dp(24), 0);
        caja.addView(campo);
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("El tiempo").setView(caja)
                .setPositiveButton("Buscar", (d, n) -> buscarCiudad(campo.getText().toString()))
                .setNegativeButton("Cancelar", null);
        if (new Tiempo(this).ciudad() != null) b.setNeutralButton("Quitar el tiempo", (d, n) -> { new Tiempo(this).quitar(); volverAPantalla("Hecho."); });
        final AlertDialog d = b.show();
        campo.setOnEditorActionListener((v, accion, tecla) -> {
            // Con teclado o con el móvil como mando llega como tecla Intro.
            if (accion != EditorInfo.IME_ACTION_SEARCH && tecla == null) return false;
            d.dismiss();
            buscarCiudad(campo.getText().toString());
            return true;
        });
    }

    private void buscarCiudad(final String nombre) {
        if (nombre.trim().length() < 2) { decir("Escribe el nombre de la ciudad.", ROJO); return; }
        decir("Buscando " + nombre.trim() + "…", SUAVE);
        hiloIconos.execute(() -> {
            try {
                final List<Tiempo.Ciudad> lista = Tiempo.buscar(nombre);
                enPantalla(() -> {
                    if (lista.isEmpty()) { decir("No encuentro esa ciudad. Prueba a escribirla de otra forma.", ROJO); return; }
                    String[] textos = new String[lista.size()];
                    for (int i = 0; i < textos.length; i++) textos[i] = lista.get(i).nombre + "  ·  " + lista.get(i).detalle;
                    decir("", SUAVE);
                    new AlertDialog.Builder(this).setTitle("¿Cuál es la tuya?").setItems(textos, (d, n) -> {
                        new Tiempo(this).elegir(lista.get(n));
                        volverAPantalla("Listo. El tiempo de " + lista.get(n).nombre + " saldrá junto a la hora.");
                    }).show();
                });
            } catch (IOException | JSONException | RuntimeException e) { enPantalla(() -> decir(Red.motivo(e), ROJO)); }
        });
    }

    private void ajustarPin() {
        if (!Pin.activo(this)) {
            Pin.crear(this, () -> volverAPantalla("PIN guardado. Ajustes, Play Store y Tele al Día ya lo piden. Para otra app: deja pulsado OK sobre ella en Mi pantalla."));
            return;
        }
        Pin.verificar(this, "Escribe tu PIN", () -> new AlertDialog.Builder(this).setTitle("PIN para niños")
                .setItems(new String[] {"Cambiar el PIN",
                        Pin.ajustesCerrados(this) ? "No pedir PIN en Ajustes" : "Pedir PIN en Ajustes",
                        Pin.teleCerrada(this) ? "No pedir PIN en Tele al Día" : "Pedir PIN en Tele al Día", "Quitar el PIN de todo"}, (d, n) -> {
                    if (n == 0) Pin.crear(this, () -> volverAPantalla("PIN cambiado."));
                    else if (n == 1) {
                        boolean cerrar = !Pin.ajustesCerrados(this);
                        Pin.proteger(this, Pin.AJUSTES, cerrar);
                        volverAPantalla(cerrar ? "Ajustes pedirá el PIN." : "Ajustes ya no pide el PIN.");
                    } else if (n == 2) {
                        boolean cerrar = !Pin.teleCerrada(this);
                        Pin.prolongar();
                        Pin.proteger(this, Pin.TELE, cerrar);
                        volverAPantalla(cerrar ? "Tele al Día pedirá el PIN." : "Tele al Día ya no pide el PIN.");
                    } else { Pin.quitar(this); volverAPantalla("PIN quitado."); }
                }).show());
    }

    private void volverAPantalla(String mensaje) {
        mostrar(PANTALLA);
        principal.requestFocus();
        decir(mensaje, VERDE);
    }

    /** La pantalla de inicio que traía la tele, recordada antes de desactivarla. */
    private String deFabrica() { return Escritorio.prefs(this).getString("fabrica", "com.google.android.tvlauncher"); }

    private void comando(String t) {
        TextView v = texto(t, 16, ACENTO, false);
        v.setTypeface(Typeface.MONOSPACE);
        v.setPadding(dp(14), dp(9), dp(14), dp(9));
        v.setBackground(Estilo.caja(this, PANEL));
        contenido.addView(v, margen(-1, -2, 4));
    }

    private static String ip() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
                for (InetAddress a : Collections.list(n.getInetAddresses()))
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
        } catch (IOException | RuntimeException e) { /* se indica abajo */ }
        return "mírala en Información > Estado";
    }

    private ComponentName aliasInicio() { return new ComponentName(getPackageName(), "es.telealdia.app.BotonInicio"); }

    private boolean botonInicioActivo() {
        return getPackageManager().getComponentEnabledSetting(aliasInicio()) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    private static Intent intentInicio() { return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME); }

    private ResolveInfo inicioActual() {
        return getPackageManager().resolveActivity(intentInicio(), PackageManager.MATCH_DEFAULT_ONLY);
    }

    /** ¿Hay otra pantalla de inicio de verdad? La de emergencia de Ajustes (prioridad negativa) no cuenta. */
    private boolean hayOtroInicio() {
        for (ResolveInfo r : getPackageManager().queryIntentActivities(intentInicio(), PackageManager.MATCH_DEFAULT_ONLY))
            if (r.priority >= 0 && !getPackageName().equals(r.activityInfo.packageName)) return true;
        return false;
    }

    private void usarComoInicio(boolean si) {
        if (!si && !hayOtroInicio()) {
            decir("Antes recupera la de Xiaomi desde el móvil: pm enable " + deFabrica() + ". Si no, la tele se quedaría sin inicio.", ROJO);
            return;
        }
        getPackageManager().setComponentEnabledSetting(aliasInicio(), si
                ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
        mostrar(PANTALLA);
        principal.requestFocus();
        if (!si) decir("Hecho. El botón Inicio abre la pantalla de Xiaomi.", VERDE);
        else if (inicioActual() != null && getPackageName().equals(inicioActual().activityInfo.packageName))
            decir("Listo. Pulsa Inicio en el mando para verla.", VERDE);
    }

    private void pantallaFuentes() {
        titulo("Fuentes", "Añade una app que publique su APK en GitHub y la buscaremos también.");
        final EditText campo = new EditText(this);
        campo.setHint("usuario/proyecto");
        campo.setHintTextColor(SUAVE);
        campo.setTextColor(TEXTO);
        campo.setTextSize(17);
        campo.setSingleLine(true);
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        campo.setImeOptions(EditorInfo.IME_ACTION_DONE);
        campo.setPadding(dp(16), dp(12), dp(16), dp(12));
        campo.setBackground(fondo(FILA, FOCO, ACENTO));
        contenido.addView(campo, margen(-1, -2, 8));
        principal = boton("Añadir", true, v -> {
            String repo = Logica.normalizarRepo(campo.getText().toString());
            if (repo == null) { decir("Escríbelo así: usuario/proyecto", ROJO); return; }
            fuentes.anadir(repo);
            mostrar(FUENTES);
            principal.requestFocus();
            decir(repo + " añadido. Ve a Actualizar y pulsa Buscar.", VERDE);
        });
        parrafo("Añade solo proyectos en los que confíes: la app comprueba que el APK sea compatible, no que sea seguro.");
        for (final String repo : fuentes.repos()) {
            fila(repo, "Pulsa para quitar", null, v -> {
                fuentes.quitar(repo);
                mostrar(FUENTES);
                principal.requestFocus();
                decir(repo + " quitado.", SUAVE);
            });
        }
        subtitulo("Ya incluidas");
        StringBuilder s = new StringBuilder("F-Droid, para cualquier app instalada fuera de Google Play.");
        for (String repo : Fuentes.catalogo().values()) s.append("\n").append(repo);
        parrafo(s.toString());
    }

    private void diseno() {
        titulo("Diseño", "Elige el color de la app y el fondo de Mi pantalla.");
        subtitulo("Color");
        LinearLayout f = hilera();
        for (int i = 0; i < Estilo.TEMAS.length; i++)
            muestra(f, Estilo.TEMAS[i], Fondos.muestra(Estilo.COLORES[i], dp(120), dp(68)), Estilo.tema(this) == i, "tema", i);
        subtitulo("Fondo de Mi pantalla");
        f = hilera();
        int fondos = Estilo.foto(this).exists() ? Fondos.NOMBRES.length : Fondos.NOMBRES.length - 1;
        for (int i = 0; i < fondos; i++)
            muestra(f, Fondos.NOMBRES[i], Estilo.imagen(this, i, dp(100), dp(56), 40), Estilo.fondoElegido(this) == i, "fondo", i);
        boton("Enviar una foto desde el móvil", false, v -> recibirFoto());
    }

    private void recibirFoto() {
        String ip = ip();
        if (!Character.isDigit(ip.charAt(0))) { decir("La tele no está conectada a tu wifi.", ROJO); return; }
        final Buzon buzon;
        final AlertDialog[] ventana = new AlertDialog[1];
        try (InputStream in = getAssets().open("enviar.html")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] t = new byte[8192];
            for (int n; (n = in.read(t)) > 0; ) b.write(t, 0, n);
            buzon = new Buzon(b.toByteArray(), new File(getCacheDir(), "foto.tmp"), Estilo.foto(this), () -> enPantalla(() -> {
                ventana[0].dismiss();
                Estilo.prefs(this).edit().putInt("fondo", Fondos.FOTO).apply();
                getIntent().putExtra(SECCION, DISENO).putExtra(ENFOCAR, "fondo");
                recreate();
            }));
        } catch (IOException e) { decir("No se pudo preparar el envío. Prueba otra vez.", ROJO); return; }
        String direccion = buzon.direccion(ip);
        LinearLayout caja = new LinearLayout(this);
        caja.setGravity(Gravity.CENTER_VERTICAL);
        caja.setPadding(dp(24), dp(16), dp(24), dp(8));
        ImageView qr = new ImageView(this);
        qr.setImageBitmap(dibujarQr(direccion));
        qr.setContentDescription("Código QR");
        caja.addView(qr, new LinearLayout.LayoutParams(dp(190), dp(190)));
        TextView t = texto("1. Conecta el móvil al mismo wifi.\n2. Lee el código con la cámara.\n3. Elige la foto y envíala.\n\nSin cámara, escribe en el navegador:\n" + direccion, 16, TEXTO, false);
        t.setLineSpacing(0, 1.2f);
        t.setPadding(dp(24), 0, 0, 0);
        caja.addView(t, new LinearLayout.LayoutParams(dp(330), -2));
        ventana[0] = new AlertDialog.Builder(this).setTitle("Tu foto de fondo").setView(caja).setNegativeButton("Cancelar", null).create();
        ventana[0].setOnDismissListener(d -> buzon.cerrar());
        ventana[0].show();
        ventana[0].getWindow().setLayout(dp(620), -2);
    }

    private static Bitmap dibujarQr(String texto) {
        boolean[][] q = Qr.crear(texto);
        int lado = q.length + 8, k = Math.max(1, 400 / lado);
        Bitmap b = Bitmap.createBitmap(lado * k, lado * k, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < lado * k; y++) for (int x = 0; x < lado * k; x++) {
            int f = y / k - 4, c = x / k - 4;
            boolean oscuro = f >= 0 && c >= 0 && f < q.length && c < q.length && q[f][c];
            b.setPixel(x, y, oscuro ? Color.BLACK : Color.WHITE);
        }
        return b;
    }

    private LinearLayout hilera() {
        LinearLayout f = new LinearLayout(this);
        f.setPadding(0, dp(8), 0, dp(12));
        contenido.addView(f);
        return f;
    }

    private void muestra(LinearLayout fila, String nombre, Bitmap imagen, boolean elegida, final String clave, final int n) {
        LinearLayout todo = columna();
        FrameLayout caja = new FrameLayout(this);
        caja.setBackground(Estilo.caja(this, FILA));
        caja.setForeground(fondo(Color.TRANSPARENT, Color.TRANSPARENT, ACENTO));
        caja.setClipToOutline(true);
        caja.setFocusable(true);
        caja.setContentDescription(nombre + (elegida ? ", elegido" : ""));
        ImageView im = new ImageView(this);
        im.setImageBitmap(imagen);
        im.setScaleType(ImageView.ScaleType.CENTER_CROP);
        caja.addView(im, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        View borde = new View(this);
        GradientDrawable linea = Estilo.caja(this, Color.TRANSPARENT);
        linea.setStroke(dp(1), FOCO);
        borde.setBackground(linea);
        caja.addView(borde, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        caja.setOnClickListener(v -> {
            if (ocupado) { decir("Espera a que termine, o pulsa Parar.", SUAVE); return; }
            Estilo.prefs(this).edit().putInt(clave, n).apply();
            // Se vuelve a dibujar con el diseño nuevo, en esta misma sección.
            getIntent().putExtra(SECCION, DISENO).putExtra(ENFOCAR, clave);
            recreate();
        });
        boolean color = clave.equals("tema");
        todo.addView(caja, new LinearLayout.LayoutParams(-1, dp(color ? 68 : 56)));
        TextView t = texto(elegida ? "✓ " + nombre : nombre, 14, elegida ? ACENTO : SUAVE, elegida);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setPadding(0, dp(6), 0, 0);
        todo.addView(t);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(color ? 120 : 100), -2);
        if (fila.getChildCount() > 0) p.leftMargin = dp(12);
        fila.addView(todo, p);
        if (principal == null || (elegida && clave.equals(getIntent().getStringExtra(ENFOCAR)))) principal = caja;
    }

    private void acerca() {
        titulo("Acerca de", "Tele al Día " + BuildConfig.VERSION_NAME);
        principal = boton("Buscar una versión nueva", true, v -> {
            if (ocupado) { decir("Ya se está buscando.", SUAVE); return; }
            mostrar(ACTUALIZAR);
            principal.requestFocus();
            buscar(false);
        });
        subtitulo("Qué permisos usa");
        parrafo("Internet y estado de la red: para buscar y descargar actualizaciones.\nInstalar apps: para actualizar. Android te pide confirmar cada una.\nMostrar sobre otras aplicaciones: opcional, solo para que salga Mi pantalla al encender. No dibuja nada encima de otras apps.");
        subtitulo("Privacidad");
        parrafo("Sin cuentas, anuncios ni estadísticas. Para saber si hay versiones nuevas, pregunta a GitHub y a F-Droid por las apps que no son de Google Play. A F-Droid le llega el nombre de cada una.\nSi pones el tiempo, Open-Meteo recibe las coordenadas aproximadas de la ciudad que elijas, no las de la tele. La foto de fondo va del móvil a la tele por tu wifi.");
        subtitulo("Datos del tiempo");
        parrafo("Open-Meteo.com, con licencia CC BY 4.0.");
        if (!BuildConfig.REPO.isEmpty()) {
            subtitulo("Código");
            parrafo("github.com/" + BuildConfig.REPO);
        }
    }

    // ---------- Acciones ----------

    private String textoPrincipal() { return ocupado ? "Parar" : "Buscar actualizaciones"; }

    private void buscarOParar() {
        if (ocupado) { cancelar.set(true); decir("Parando…", SUAVE); } else buscar(false);
    }

    /** sola: la app la lanzó al abrirse, así que no cambia de pantalla. */
    private void buscar(final boolean sola) {
        empezar();
        final long inicio = System.currentTimeMillis();
        hilo.execute(() -> {
            final List<Hallazgo> r = new Buscador(this, fuentes).buscar(cancelar, t -> enPantalla(() -> decir(t, SUAVE)));
            enPantalla(() -> {
                boolean parado = cancelar.get();
                if (!parado && Historial.util(r)) { historial.guardar(r, inicio); fechaCargada = inicio; }
                // Una búsqueda parada, o automática y sin internet, no borra lo que ya se sabía.
                if (hallazgos == null || (!parado && (!sola || Historial.util(r)))) hallazgos = r;
                terminar();
                boolean quieta = sola && seccion != ACTUALIZAR;
                if (!quieta || seccion == INICIO) mostrar(quieta ? INICIO : ACTUALIZAR);
                int n = 0, errores = 0;
                for (Hallazgo h : r) {
                    if (h.estado == Hallazgo.Estado.ACTUALIZAR) n++;
                    if (h.estado == Hallazgo.Estado.ERROR) errores++;
                }
                if (!quieta) (todas != null ? todas : principal).requestFocus();
                else if (seccion == INICIO) principal.requestFocus();
                String fin = parado ? "Búsqueda parada. " : "";
                fin += n == 0 ? "No hay actualizaciones que instalar." : n == 1 ? "1 app por actualizar." : n + " apps por actualizar.";
                if (errores > 0) fin += " No se pudieron comprobar " + errores + ".";
                decir(fin, errores > 0 ? ROJO : n > 0 ? ACENTO : VERDE);
            });
        });
    }

    private void alPulsar(Hallazgo h) {
        if (ocupado) { decir("Espera a que termine, o pulsa Parar.", SUAVE); return; }
        if (h.instalable()) {
            List<Hallazgo> uno = new ArrayList<>();
            uno.add(h);
            procesar(uno);
        } else if (h.estado == Hallazgo.Estado.PLAY) {
            abrir(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + h.paquete)));
        } else if (h.paquete != null && h.versionActual != null) {
            abrir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + h.paquete)));
        } else decir(h.nota, SUAVE);
    }

    private void procesar(List<Hallazgo> cola) {
        if (ocupado) { decir("Espera a que termine, o pulsa Parar.", SUAVE); return; }
        if (!getPackageManager().canRequestPackageInstalls()) {
            abrir(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())),
                    new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES),
                    new Intent(Settings.ACTION_SECURITY_SETTINGS));
            decir("Permite a «Tele al Día» instalar apps, vuelve aquí y repite.", ACENTO);
            return;
        }
        // Ella misma va la última: al actualizarse, Android la cierra.
        cola.sort((a, b) -> Boolean.compare(getPackageName().equals(a.paquete), getPackageName().equals(b.paquete)));
        empezar();
        final List<Hallazgo> trabajo = cola;
        hilo.execute(() -> {
            int bien = 0, mal = 0;
            boolean sistema = false;
            for (Hallazgo h : trabajo) {
                if (cancelar.get()) break;
                h.enSistema = false;
                if (una(h)) bien++;
                else if (h.enSistema) sistema = true;
                else if (h.estado != Hallazgo.Estado.AL_DIA) mal++;
                enPantalla(() -> pintar(h));
            }
            borrarDescargas();
            final int b = bien, m = mal;
            final boolean s = sistema;
            enPantalla(() -> {
                boolean parado = cancelar.get();
                terminar();
                if (hallazgos != null && fechaCargada > 0) historial.guardar(hallazgos, fechaCargada);
                if (s && m == 0) { decir("En la ventana de Android: pulsa Instalar y, al terminar, Abrir.", ACENTO); return; }
                String fin = (parado ? "Parado. " : "") + (b == 1 ? "1 app instalada." : b + " apps instaladas.");
                if (m > 0) fin += m == 1 ? " 1 no se pudo: mira el motivo en la lista." : " " + m + " no se pudieron: mira el motivo en la lista.";
                decir(fin, m > 0 ? ROJO : VERDE);
            });
        });
    }

    /** Descarga, comprueba e instala una app. Va en el hilo de trabajo. */
    private boolean una(Hallazgo h) {
        File apk = new File(getCacheDir(), "descarga.apk");
        try {
            Verificador v = null;
            for (String enlace : h.enlaces) {
                Red.descargar(enlace, apk, cancelar, (hechos, total) -> enPantalla(() -> {
                    decir("Descargando " + h.nombre + ": " + Logica.tamano(hechos)
                            + (total > 0 ? " de " + Logica.tamano(total) : ""), SUAVE);
                    barra.setProgress(total > 0 ? (int) (hechos * 1000 / total) : 0);
                }));
                enPantalla(() -> decir("Comprobando que " + h.nombre + " sirve para esta tele…", SUAVE));
                v = Verificador.revisar(this, apk, h);
                if (v.resultado != Verificador.Resultado.OTRO_PROCESADOR) break;
            }
            if (v == null) return false;
            if (h.repo != null && v.paquete != null) fuentes.recordarPaquete(h.repo, v.paquete);
            if (v.resultado == Verificador.Resultado.YA_AL_DIA) {
                h.estado = Hallazgo.Estado.AL_DIA;
                h.nota = "";
                if (h.versionActual == null) h.versionActual = h.versionNueva;
                return false;
            }
            if (v.resultado != Verificador.Resultado.VALE) {
                boolean firma = Verificador.MSG_FIRMA.equals(v.motivo);
                h.estado = firma ? Hallazgo.Estado.OTRA_FIRMA : Hallazgo.Estado.NO_COMPATIBLE;
                h.nota = v.motivo;
                // No se vuelve a bajar lo que no sirve. La firma sí puede cambiar si se reinstala la app.
                if (!firma && !Verificador.MSG_DANADO.equals(v.motivo)) fuentes.descartar(h.marca, v.motivo);
                return false;
            }
            if (getPackageName().equals(v.paquete)) {
                // Android cierra esta app para cambiarla: mejor que lo lleve su propia ventana.
                File propia = ArchivoPropio.archivo(this);
                propia.delete();
                if (!apk.renameTo(propia)) throw new IOException("No se pudo preparar la instalación");
                h.enSistema = true;
                h.nota = "Pulsa Instalar y, al terminar, Abrir";
                enPantalla(() -> abrirYa(ArchivoPropio.instalar()));
                return false;
            }
            enPantalla(() -> decir("Confirma la instalación de " + h.nombre + " en la ventana de Android.", ACENTO));
            String error = Instalador.instalar(getApplicationContext(), apk, cancelar);
            if (error != null) { h.nota = error; return false; }
            h.paquete = v.paquete;
            h.versionActual = h.versionNueva;
            h.estado = Hallazgo.Estado.AL_DIA;
            h.nota = "Recién instalada";
            return true;
        } catch (IOException | RuntimeException e) {
            h.nota = e instanceof Red.ErrorHttp ? "No se pudo descargar (" + e.getMessage() + ")"
                    : e.getMessage() == null ? "Algo falló al instalar" : e.getMessage();
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } finally {
            apk.delete();
        }
    }

    private void empezar() {
        cancelar.set(false);
        ocupado = true;
        barra.setProgress(0);
        barra.setVisibility(View.VISIBLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (seccion <= ACTUALIZAR) ((Button) principal).setText(textoPrincipal());
    }

    private void terminar() {
        ocupado = false;
        barra.setVisibility(View.INVISIBLE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (seccion <= ACTUALIZAR) ((Button) principal).setText(textoPrincipal());
    }

    /** Todo lo que sale de la app hacia Ajustes o Play Store pasa por aquí, y pide el PIN si está puesto. */
    private void abrir(Intent... opciones) { Pin.verificarAjustes(this, () -> abrirYa(opciones)); }

    private void abrirYa(Intent... opciones) {
        for (Intent i : opciones) {
            if (i == null) continue;
            try { startActivity(i); return; }
            catch (ActivityNotFoundException | SecurityException e) { /* se prueba la siguiente */ }
        }
        decir("Esta tele no permite abrir esa pantalla desde aquí. Búscala en Ajustes.", ROJO);
    }

    // ---------- Datos ----------

    private ActivityManager.MemoryInfo memoria() {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(m);
        return m;
    }

    private static String cuando(long fecha) {
        long dias = (System.currentTimeMillis() - fecha) / (24L * 3600 * 1000);
        return dias < 1 ? "hace poco" : dias == 1 ? "hace 1 día" : "hace " + dias + " días";
    }

    private static long espacioLibre() {
        return new StatFs(Environment.getDataDirectory().getPath()).getAvailableBytes();
    }

    private static long peso(ApplicationInfo a) {
        long t = a.sourceDir == null ? 0 : new File(a.sourceDir).length();
        if (a.splitSourceDirs != null) for (String s : a.splitSourceDirs) t += new File(s).length();
        return t;
    }

    private static String parche() {
        String p = Build.VERSION.SECURITY_PATCH;
        try {
            LocalDate d = LocalDate.parse(p);
            long meses = ChronoUnit.MONTHS.between(d, LocalDate.now());
            String f = String.format("%02d/%d", d.getMonthValue(), d.getYear());
            return meses < 1 ? f : meses < 24 ? f + " (hace " + meses + (meses == 1 ? " mes)" : " meses)") : f + " (hace " + meses / 12 + " años)";
        } catch (RuntimeException e) { return TextUtils.isEmpty(p) ? "desconocido" : p; }
    }

    private void borrarDescargas() { new File(getCacheDir(), "descarga.apk").delete(); }

    private void enPantalla(Runnable r) {
        runOnUiThread(() -> { if (!isDestroyed()) r.run(); });
    }

    // ---------- Piezas visuales ----------

    private void pintar(Hallazgo h) {
        TextView[] t = filas.get(h);
        if (t == null) return;
        String derecha, detalle = h.versionActual == null ? "Sin instalar" : "Versión " + h.versionActual;
        int color = SUAVE;
        switch (h.estado) {
            case ACTUALIZAR: derecha = "Actualizar"; color = ACENTO; break;
            case NUEVA: derecha = "Instalar"; color = ACENTO; break;
            case AL_DIA: derecha = "Al día"; color = VERDE; break;
            case PLAY: derecha = "Google Play"; break;
            case OTRA_FIRMA: derecha = "Otra firma"; color = ROJO; break;
            case NO_COMPATIBLE: derecha = "No compatible"; color = ROJO; break;
            case ERROR: derecha = "Sin comprobar"; color = ROJO; break;
            default: derecha = "Sin fuente";
        }
        if (h.instalable() && h.versionNueva != null) detalle += "  →  " + h.versionNueva;
        if (!h.nota.isEmpty()) detalle += "\n" + h.nota;
        t[1].setText(detalle);
        t[1].setVisibility(View.VISIBLE);
        t[2].setText(derecha);
        t[2].setTextColor(color);
    }

    private void decir(String t, int color) { estado.setText(t); estado.setTextColor(color); }

    private void titulo(String t, String sub) {
        contenido.addView(texto(t, 28, TEXTO, true));
        TextView s = texto(sub, 16, SUAVE, false);
        s.setPadding(0, dp(4), 0, dp(16));
        contenido.addView(s);
    }

    private void subtitulo(String t) {
        TextView v = texto(t, 19, TEXTO, true);
        v.setPadding(0, dp(18), 0, dp(2));
        contenido.addView(v);
    }

    private void parrafo(String t) {
        TextView v = texto(t, 15, SUAVE, false);
        v.setLineSpacing(0, 1.2f);
        v.setPadding(0, dp(6), 0, dp(8));
        contenido.addView(v);
    }

    private void dato(String nombre, String valor, int color) {
        LinearLayout f = new LinearLayout(this);
        f.setPadding(0, dp(10), 0, dp(2));
        f.addView(texto(nombre, 17, SUAVE, false), new LinearLayout.LayoutParams(dp(160), -2));
        f.addView(texto(valor, 17, color, false), new LinearLayout.LayoutParams(0, -2, 1));
        contenido.addView(f);
    }

    private Button boton(String t, boolean fuerte, View.OnClickListener accion) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTextColor(fuerte ? FONDO : TEXTO);
        b.setTypeface(null, fuerte ? Typeface.BOLD : Typeface.NORMAL);
        b.setStateListAnimator(null);
        b.setPadding(dp(20), dp(10), dp(20), dp(10));
        b.setBackground(fuerte ? fondo(ACENTO, ACENTO, Color.WHITE) : fondo(FILA, FOCO, ACENTO));
        b.setOnClickListener(accion);
        contenido.addView(b, margen(-2, -2, 8));
        return b;
    }

    private TextView[] fila(String nombre, String derecha, final String paquete, View.OnClickListener accion) {
        LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setFocusable(true);
        f.setPadding(dp(16), dp(10), dp(16), dp(10));
        f.setBackground(fondo(FILA, FOCO, ACENTO));
        f.setOnClickListener(accion);
        if (paquete != null) {
            final ImageView icono = new ImageView(this);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(34), dp(34));
            p.rightMargin = dp(14);
            f.addView(icono, p);
            hiloIconos.execute(() -> {
                try {
                    final Drawable d = getPackageManager().getApplicationIcon(paquete);
                    enPantalla(() -> icono.setImageDrawable(d));
                } catch (PackageManager.NameNotFoundException e) { /* se queda sin icono */ }
            });
        }
        LinearLayout izq = columna();
        TextView a = texto(nombre, 17, TEXTO, false), d = texto("", 14, SUAVE, false), r = texto(derecha, 15, SUAVE, false);
        a.setSingleLine(true);
        a.setEllipsize(TextUtils.TruncateAt.END);
        d.setVisibility(View.GONE);
        izq.addView(a);
        izq.addView(d);
        f.addView(izq, new LinearLayout.LayoutParams(0, -2, 1));
        r.setPadding(dp(16), 0, 0, 0);
        f.addView(r);
        contenido.addView(f, margen(-1, -2, 6));
        return new TextView[] {a, d, r};
    }

    private TextView texto(String t, int sp, int color, boolean negrita) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        if (negrita) v.setTypeface(null, Typeface.BOLD);
        return v;
    }

    /** Columna de la que el mando solo sale por un lado: derecha desde el menú, izquierda desde el contenido. */
    private LinearLayout zona(final int salida) {
        LinearLayout l = new LinearLayout(this) {
            @Override public View focusSearch(View actual, int direccion) {
                View v = super.focusSearch(actual, direccion);
                if (v != null && dentro(v)) return v;
                if (direccion != salida) return actual;
                return salida == View.FOCUS_LEFT ? menu.getChildAt(seccion + 1) : principal;
            }

            private boolean dentro(View v) {
                for (Object p = v; p instanceof View; p = ((View) p).getParent()) if (p == this) return true;
                return false;
            }
        };
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout columna() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams margen(int ancho, int alto, int abajo) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ancho, alto);
        p.bottomMargin = dp(abajo);
        return p;
    }

    private StateListDrawable fondo(int normal, int foco, int borde) { return Estilo.fondo(this, normal, foco, borde); }

    private int dp(int n) { return Estilo.dp(this, n); }
}
