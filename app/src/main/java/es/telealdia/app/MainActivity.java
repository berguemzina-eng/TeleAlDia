package es.telealdia.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.StateListDrawable;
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
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private static final int FONDO = Estilo.FONDO, PANEL = Estilo.PANEL, FILA = Estilo.FILA, FOCO = Estilo.FOCO;
    private static final int TEXTO = Estilo.TEXTO, SUAVE = Estilo.SUAVE, ACENTO = Estilo.ACENTO;
    private static final int VERDE = Estilo.VERDE, ROJO = Estilo.ROJO;

    static final String SECCION = "seccion";
    static final int INICIO = 0, ACTUALIZAR = 1, ACELERAR = 2, PANTALLA = 3, ANDROID = 4, FUENTES = 5;
    private static final String[] SECCIONES = {"Inicio", "Actualizar", "Acelerar", "Mi pantalla", "Android", "Fuentes"};

    private final ExecutorService hilo = Executors.newSingleThreadExecutor();
    private final AtomicBoolean cancelar = new AtomicBoolean();
    private Fuentes fuentes;
    private Historial historial;
    private long fechaCargada;
    private boolean ocupado;
    private int seccion;
    private List<Hallazgo> hallazgos;      // null: aún no se ha buscado

    private LinearLayout menu, contenido;
    private ScrollView desplaza;
    private TextView estado;
    private ProgressBar barra;
    private Button principal, todas;
    private final Map<Hallazgo, TextView[]> filas = new HashMap<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        fuentes = new Fuentes(this);
        historial = new Historial(this);
        borrarDescargas();
        TrabajoSemanal.programar(this);
        LinearLayout raiz = new LinearLayout(this);
        raiz.setBackgroundColor(FONDO);

        menu = zona(View.FOCUS_RIGHT);
        menu.setBackgroundColor(PANEL);
        menu.setPadding(dp(40), dp(32), dp(20), dp(27));
        TextView marca = texto("Tele al Día", 22, TEXTO, true);
        marca.setPadding(dp(12), 0, 0, dp(20));
        menu.addView(marca);
        for (int i = 0; i < SECCIONES.length; i++) {
            final int n = i;
            TextView t = texto(SECCIONES[i], 17, TEXTO, false);
            t.setPadding(dp(12), dp(11), dp(12), dp(11));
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

    @Override protected void onResume() {
        super.onResume();
        // La búsqueda semanal pudo terminar mientras la app estaba en segundo plano.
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
            t.setTypeface(null, i == n ? Typeface.BOLD : Typeface.NORMAL);
        }
        switch (n) {
            case INICIO: inicio(); break;
            case ACTUALIZAR: actualizar(); break;
            case ACELERAR: acelerar(); break;
            case PANTALLA: miPantalla(); break;
            case ANDROID: sistema(); break;
            default: pantallaFuentes();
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
        if (hallazgos != null && fechaCargada > 0) dato("Apps", (n == 0 ? "Nada pendiente" : n == 1 ? "1 por actualizar" : n + " por actualizar")
                + "  ·  se buscó " + cuando(fechaCargada), n > 0 ? ACENTO : VERDE);
        dato("Android", Build.VERSION.RELEASE + "  ·  parche de seguridad " + parche(), TEXTO);
        boolean b64 = Build.SUPPORTED_64_BIT_ABIS.length > 0;
        dato("Procesador", (b64 ? "64 bits" : "32 bits") + "  ·  " + Build.SUPPORTED_ABIS[0], TEXTO);
        ActivityManager.MemoryInfo m = memoria();
        dato("Memoria", Logica.tamano(m.availMem) + " libres de " + Logica.tamano(m.totalMem), m.lowMemory ? ROJO : TEXTO);
        long libre = espacioLibre();
        boolean poco = libre < 2L << 30;
        dato("Almacenamiento", Logica.tamano(libre) + " libres" + (poco ? "  ·  poco: borra alguna app" : ""), poco ? ROJO : TEXTO);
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
            TextView[] t = fila(h.nombre, "", v -> alPulsar(h));
            filas.put(h, t);
            pintar(h);
        }
    }

    private void acelerar() {
        ActivityManager.MemoryInfo m = memoria();
        titulo("Acelerar la tele", "Memoria libre: " + Logica.tamano(m.availMem) + " de " + Logica.tamano(m.totalMem)
                + "  ·  Espacio libre: " + Logica.tamano(espacioLibre()));
        principal = boton("Cerrar apps en segundo plano", true, v -> cerrarApps());
        boton("Opciones de desarrollador (animaciones a 0,5x)", false, v -> {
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
            fila(String.valueOf(pm.getApplicationLabel(a)), Logica.tamano(peso(a)), v ->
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
        final boolean activa = botonInicioActivo();
        boton(activa ? "Dejar de usarla como inicio" : "Usarla como pantalla de inicio", false, v -> usarComoInicio(!activa));
        final int ocultas = Escritorio.ocultas(Escritorio.prefs(this)).size();
        if (ocultas > 0) boton(ocultas == 1 ? "Volver a mostrar 1 app oculta" : "Volver a mostrar " + ocultas + " apps ocultas", false, v -> {
            Escritorio.prefs(this).edit().remove("ocultas").apply();
            mostrar(PANTALLA);
            principal.requestFocus();
        });
        parrafo("Deja pulsado OK sobre una app para moverla al principio, ocultarla o desinstalarla.");
        parrafo("La pantalla de Xiaomi no se borra. Puedes volver a ella cuando quieras desde aquí.");
    }

    private ComponentName aliasInicio() { return new ComponentName(getPackageName(), "es.telealdia.app.BotonInicio"); }

    private boolean botonInicioActivo() {
        return getPackageManager().getComponentEnabledSetting(aliasInicio()) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    private void usarComoInicio(boolean si) {
        getPackageManager().setComponentEnabledSetting(aliasInicio(), si
                ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
        ResolveInfo r = getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        String quien = r == null ? "" : r.activityInfo.packageName;
        // Si la de Xiaomi tiene prioridad, dejarla activada no serviría de nada.
        boolean reservado = si && !getPackageName().equals(quien) && !"android".equals(quien);
        if (reservado) getPackageManager().setComponentEnabledSetting(aliasInicio(),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        mostrar(PANTALLA);
        principal.requestFocus();
        if (!si) decir("Hecho. El botón Inicio vuelve a la pantalla de Xiaomi.", VERDE);
        else if (reservado) decir("Esta tele reserva el botón Inicio para la de Xiaomi. Abre la tuya con «Abrir mi pantalla».", ACENTO);
        else if (getPackageName().equals(quien)) decir("Listo. Pulsa Inicio en el mando para verla.", VERDE);
        else decir("Pulsa Inicio en el mando, elige «Mi pantalla» y después «Siempre».", ACENTO);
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
            fila(repo, "Pulsa para quitar", v -> {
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
            for (Hallazgo h : trabajo) {
                if (cancelar.get()) break;
                if (una(h)) bien++;
                else if (h.estado != Hallazgo.Estado.AL_DIA) mal++;
                enPantalla(() -> pintar(h));
            }
            borrarDescargas();
            final int b = bien, m = mal;
            enPantalla(() -> {
                boolean parado = cancelar.get();
                terminar();
                if (hallazgos != null && fechaCargada > 0) historial.guardar(hallazgos, fechaCargada);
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

    private void cerrarApps() {
        if (ocupado) { decir("Espera a que termine, o pulsa Parar.", SUAVE); return; }
        final ActivityManager am = getSystemService(ActivityManager.class);
        final long antes = memoria().availMem;
        for (ApplicationInfo a : getPackageManager().getInstalledApplications(0))
            if ((a.flags & ApplicationInfo.FLAG_SYSTEM) == 0 && !a.packageName.equals(getPackageName()))
                am.killBackgroundProcesses(a.packageName);
        decir("Cerrando…", SUAVE);
        contenido.postDelayed(() -> {
            long ganado = memoria().availMem - antes;
            decir(ganado > 5L << 20 ? "Liberados " + Logica.tamano(ganado) + " de memoria."
                    : "Listo. Casi no había nada que cerrar.", VERDE);
        }, 1500);
    }

    private void empezar() {
        cancelar.set(false);
        ocupado = true;
        barra.setProgress(0);
        barra.setVisibility(View.VISIBLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (seccion <= ACTUALIZAR) principal.setText(textoPrincipal());
    }

    private void terminar() {
        ocupado = false;
        barra.setVisibility(View.INVISIBLE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (seccion <= ACTUALIZAR) principal.setText(textoPrincipal());
    }

    private void abrir(Intent... opciones) {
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
        return dias < 1 ? "hace menos de un día" : dias == 1 ? "hace 1 día" : "hace " + dias + " días";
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

    private TextView[] fila(String nombre, String derecha, View.OnClickListener accion) {
        LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setFocusable(true);
        f.setPadding(dp(16), dp(10), dp(16), dp(10));
        f.setBackground(fondo(FILA, FOCO, ACENTO));
        f.setOnClickListener(accion);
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
