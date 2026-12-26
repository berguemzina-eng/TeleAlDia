package es.telealdia.app;

import static es.telealdia.app.Estilo.*;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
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
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.json.JSONException;

public class MainActivity extends Activity {
    static final String SECCION = "seccion";
    private static final String ENFOCAR = "enfocar", MENSAJE = "mensaje", GRUPO = "grupo";
    /** Los ajustes de Mi pantalla van repartidos: nombre del grupo y lo que hay dentro. */
    private static final String[][] GRUPOS = {
            {"Lo que se ve", "Elegir apps y botones, tiempo, fecha hijri y orden"},
            {"Desde el móvil", "Mando, enlaces, wifi, escribir y copia"},
            {"La familia", "Citas, nota, recordatorios, cumpleaños, modo niños y PIN"},
            {"Al encender la tele", "Salir siempre y abrir apps solas"}};
    static final int INICIO = 0, ACTUALIZAR = 1, ACELERAR = 2, PANTALLA = 3, ALBUM = 4, DISENO = 5, ACERCA = 6, FUENTES = 7;
    private static final String[] SECCIONES = {"Inicio", "Actualizar", "Limpiar", "Mi pantalla", "Álbum", "Diseño", "Acerca de"};
    private static final int[] ICONOS = {R.drawable.ic_inicio, R.drawable.ic_actualizar, R.drawable.ic_acelerar,
            R.drawable.ic_pantalla, R.drawable.ic_foto, R.drawable.ic_diseno, R.drawable.ic_acerca};

    private final ExecutorService hilo = Executors.newSingleThreadExecutor();
    private final ExecutorService hiloIconos = Executors.newSingleThreadExecutor();
    private final ExecutorService hiloLimpieza = Executors.newSingleThreadExecutor();
    private final AtomicBoolean cancelar = new AtomicBoolean();
    private Fuentes fuentes;
    private Historial historial;
    private long fechaCargada;
    private boolean ocupado;
    private int seccion;
    /** Si está a la vista, el móvil puede abrir otra app sin el permiso especial. */
    static boolean visible;
    private List<Hallazgo> hallazgos;      // null: aún no se ha buscado

    private LinearLayout raiz, menu, contenido;
    private boolean pidiendoPin;
    private int grupo = -1;
    /** Última fila pulsada, para volver a ella y no al principio. */
    private String ultimaFila;
    private int diseno;
    private AlertDialog ventanaQr;
    private String mensaje;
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
        Idioma.orientar(raiz);
        diseno = Estilo.marca(this);

        menu = zona(true);
        menu.setBackgroundColor(PANEL);
        menu.setPaddingRelative(dp(36), dp(30), dp(16), dp(20));
        TextView marca = texto("Tele al Día", 22, TEXTO, true);
        marca.setPaddingRelative(dp(12), 0, 0, dp(20));
        menu.addView(marca);
        for (int i = 0; i < SECCIONES.length; i++) {
            final int n = i;
            TextView t = texto(SECCIONES[i], 17, TEXTO, false);
            t.setPadding(dp(12), dp(7), dp(12), dp(7));
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setCompoundDrawablesRelativeWithIntrinsicBounds(ICONOS[i], 0, 0, 0);
            t.setCompoundDrawablePadding(dp(12));
            t.setFocusable(true);
            t.setBackground(fondo(PANEL, FOCO, ACENTO));
            t.setOnClickListener(v -> { grupo = -1; ultimaFila = null; mostrar(n); });
            menu.addView(t, margen(-1, -2, 4));
        }
        raiz.addView(menu, new LinearLayout.LayoutParams(dp(220), -1));

        LinearLayout derecha = zona(false);
        derecha.setPaddingRelative(dp(32), dp(32), dp(48), 0);
        desplaza = new ScrollView(this);
        desplaza.setFillViewport(false);
        desplaza.setVerticalFadingEdgeEnabled(true);
        desplaza.setFadingEdgeLength(dp(18));
        desplaza.setVerticalScrollBarEnabled(false);
        contenido = columna();
        contenido.setPadding(0, 0, 0, dp(20));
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
        grupo = getIntent().getIntExtra(GRUPO, -1);
        getIntent().removeExtra(GRUPO);
        mostrar(getIntent().getIntExtra(SECCION, INICIO));
        principal.requestFocus();
        mensaje = getIntent().getStringExtra(MENSAJE);
        getIntent().removeExtra(MENSAJE);
        if (historial.caducado()) buscar(true);
    }

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Idioma.envolver(c)); }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (!i.hasExtra(SECCION)) return;
        grupo = -1;
        ultimaFila = null;
        mostrar(i.getIntExtra(SECCION, INICIO));
        principal.requestFocus();
    }

    @Override protected void onStart() {
        super.onStart();
        visible = true;
        // Abierta por el usuario, venga de donde venga: Mi pantalla no debe taparla.
        Encendido.elegido = true;
    }

    @Override protected void onStop() {
        visible = false;
        // Durante la pregunta de Android esta pantalla se queda debajo: no se corta a medias.
        if (seccion == ACELERAR && !limpiando) salirDeLimpieza();
        super.onStop();
    }

    @Override protected void onPause() {
        // Quien ya entró con el PIN puede ir a Ajustes o instalar algo y volver sin repetirlo.
        if (raiz.getVisibility() == View.VISIBLE) Pin.prolongar();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        Idioma.asegurar();
        // Los colores pudieron cambiar mientras estaba detrás, por ejemplo al hacerse de noche.
        if (!ocupado && diseno != Estilo.marca(this)) { getIntent().putExtra(SECCION, seccion).putExtra(GRUPO, grupo); recreate(); return; }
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
        if (seccion == ACELERAR && medidas == null && !limpiando) { mostrar(ACELERAR); principal.requestFocus(); }
        if (seccion == PANTALLA && !ocupado) { mostrar(PANTALLA); principal.requestFocus(); }
        if (mensaje != null) { decir(mensaje, VERDE); mensaje = null; }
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
        if (seccion == ACELERAR) salirDeLimpieza();
        if (ventanaQr != null) ventanaQr.dismiss();
        hilo.shutdown();
        hiloIconos.shutdown();
        hiloLimpieza.shutdown();
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (seccion == PANTALLA && grupo >= 0) {
            ultimaFila = GRUPOS[grupo][0];
            grupo = -1;
            mostrar(PANTALLA);
            principal.requestFocus();
        } else if (seccion != INICIO) { ultimaFila = null; mostrar(seccion == FUENTES ? ACERCA : INICIO); principal.requestFocus(); }
        else super.onBackPressed();
    }

    // ---------- Pantallas ----------

    private void mostrar(int n) {
        if (seccion == ACELERAR && n != ACELERAR) salirDeLimpieza();
        seccion = n;
        contenido.removeAllViews();
        filas.clear();
        principal = null;
        todas = null;
        desplaza.scrollTo(0, 0);
        for (int i = 0; i < SECCIONES.length; i++) {
            TextView t = (TextView) menu.getChildAt(i + 1);
            boolean es = i == Math.min(n, ACERCA);
            t.setTextColor(es ? ACENTO : TEXTO);
            t.setCompoundDrawableTintList(ColorStateList.valueOf(es ? ACENTO : SUAVE));
            t.setTypeface(Estilo.letra(this, es));
        }
        switch (n) {
            case INICIO: inicio(); break;
            case ACTUALIZAR: actualizar(); break;
            case ACELERAR: acelerar(); break;
            case PANTALLA: miPantalla(); break;
            case ALBUM: album(); break;
            case DISENO: diseno(); break;
            case FUENTES: pantallaFuentes(); break;
            default: acerca();
        }
        if (n >= ACELERAR && ultimaFila != null) {
            View v = contenido.findViewWithTag(ultimaFila);
            if (v != null) principal = v;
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
        if (fila.getChildCount() > 0) p.setMarginStart(dp(12));
        fila.addView(t, p);
    }

    private void actualizar() {
        titulo("Actualizar apps", "Solo se ofrece lo que sirve para el procesador y el Android de esta tele.");
        principal = boton(textoPrincipal(), true, v -> buscarOParar());
        boton("Instalar un APK desde el móvil", false, v -> recibirApk());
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
            TextView[] t = fila(Idioma.literal(h.nombre), "", h.versionActual == null ? null : h.paquete, v -> alPulsar(h));
            filas.put(h, t);
            pintar(h);
        }
    }

    // ---------- Limpiar ----------

    private List<Limpieza.App> medidas, borradas = new ArrayList<>();
    private boolean limpiando;
    private int comoOrdena;

    private void acelerar() {
        ActivityManager.MemoryInfo m = memoria();
        titulo("Limpiar la tele", "Todo desde aquí: borrar, cerrar y desinstalar sin salir de Tele al Día.");
        final boolean si = Limpieza.enlazada();
        long temporal = 0;
        if (medidas != null) for (Limpieza.App a : medidas) temporal += a.temporal;
        LinearLayout tarjetas = new LinearLayout(this);
        tarjetas.setPadding(0, 0, 0, dp(10));
        long libre = espacioLibre(), total = new StatFs(Environment.getDataDirectory().getPath()).getTotalBytes();
        tarjeta(tarjetas, "Memoria", Logica.tamano(m.availMem) + " libres", "de " + Logica.tamano(m.totalMem), 1f - m.availMem / (float) m.totalMem, m.lowMemory ? ROJO : TEXTO);
        tarjeta(tarjetas, "Almacenamiento", Logica.tamano(libre) + " libres", "de " + Logica.tamano(total), 1f - libre / (float) total, libre < 2L << 30 ? ROJO : TEXTO);
        if (si && medidas != null) tarjeta(tarjetas, "Archivos temporales", Logica.tamano(temporal), "Se pueden borrar sin perder nada", -1, TEXTO);
        contenido.addView(tarjetas);
        if (!si && medidas == null && Limpieza.activada(this)) {
            principal = boton("Preparando la limpieza…", true, v -> { });
        } else if (!si) {
            principal = boton("Activar la limpieza", true, v -> activarLimpieza());
            parrafo("Solo se hace una vez. Mientras tanto puedes desinstalar tus apps de una en una.");
        } else {
            principal = boton("Borrar temporales", true, v -> limpiar("Borrando archivos temporales…", () -> {
                long antes = espacioLibre();
                Limpieza.borrarTemporales();
                return "Hecho. Se han liberado " + Idioma.literal(Idioma.cifras(Logica.tamano(Math.max(0, espacioLibre() - antes)))) + ".";
            }));
            Button b = boton("Cerrar lo del fondo", false, v -> limpiar("Cerrando apps…", () -> {
                long antes = memoria().availMem;
                Limpieza.cerrarSegundoPlano();
                Thread.sleep(1500);
                return "Hecho. Memoria libre: " + Idioma.literal(Idioma.cifras(Logica.tamano(antes) + " → " + Logica.tamano(memoria().availMem))) + ".";
            }));
            Button c = boton("Desinstalar varias", false, v -> desinstalarVarias());
            juntar((Button) principal, b, c);
            final float a = Limpieza.animaciones(this);
            fila("Animaciones", a <= .55f ? "Rápidas" : "Normales", null, v -> {
                if (Limpieza.animar(this, a <= .55f ? 1f : .5f)) { mostrar(ACELERAR); principal.requestFocus(); decir(a <= .55f ? "Animaciones normales." : "Animaciones rápidas: los menús se notan más ágiles.", VERDE); }
                else decir("No se pudo cambiar.", ROJO);
            });
        }
        if (medidas == null) { if (!limpiando) medir(null); else parrafo("Midiendo las apps…"); return; }
        final String[] ordenes = {"Lo que más ocupa", "Lo que más memoria usa", "Lo que hace más que no abres"};
        if (si) fila("Orden de la lista", ordenes[comoOrdena], null, v -> { comoOrdena = (comoOrdena + 1) % ordenes.length; mostrar(ACELERAR); principal.requestFocus(); });
        if (si && !borradas.isEmpty()) fila("Recuperar apps de la tele", String.valueOf(borradas.size()), null, v -> recuperar());
        Limpieza.ordenar(medidas, si ? comoOrdena : 0);
        for (int suyas = 0; suyas < 2; suyas++) {
            boolean primera = true;
            for (final Limpieza.App a : medidas) {
                if (a.deLaTele != (suyas == 1)) continue;
                if (primera) subtitulo(suyas == 0 ? "Tus apps" : "Las que vinieron con la tele");
                primera = false;
                TextView[] t = fila(Idioma.literal(a.nombre), a.apagada ? "Desactivada" : Logica.tamano(a.todo()), a.paquete, v -> opciones(a));
                if (a.apagada) t[2].setTextColor(ROJO);
                String d = a.memoria > 0 ? "Memoria: " + Idioma.literal(Idioma.cifras(Logica.tamano(a.memoria))) : "";
                if (a.ultima >= 0) d += (d.isEmpty() ? "" : "  ·  ") + (a.ultima == 0 ? "Sin abrir en un año" : "Abierta " + cuando(a.ultima));
                if (!d.isEmpty()) { t[1].setText(Idioma.t(d)); t[1].setVisibility(View.VISIBLE); }
            }
        }
    }

    /** Pone los botones uno al lado de otro. */
    private void juntar(Button... l) {
        LinearLayout f = new LinearLayout(this);
        for (Button b : l) {
            contenido.removeView(b);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.setMarginEnd(dp(10));
            f.addView(b, p);
        }
        contenido.addView(f, margen(-1, -2, 10));
    }

    private interface Limpia { String hacer() throws IOException, InterruptedException; }

    /** Una orden cada vez, fuera de la pantalla; al terminar se vuelve a medir. */
    private void limpiar(String mientras, Limpia que) {
        if (limpiando) { decir("Espera a que termine.", SUAVE); return; }
        limpiando = true;
        decir(mientras, SUAVE);
        hiloLimpieza.execute(() -> {
            String fin;
            boolean bien = true;
            try { fin = que.hacer(); }
            catch (IOException | InterruptedException | RuntimeException e) { fin = "No se pudo. Prueba otra vez."; bien = false; }
            final String t = fin;
            final int color = bien ? VERDE : ROJO;
            enPantalla(() -> { limpiando = false; medir(() -> decir(t, color)); });
        });
    }

    private void medir(final Runnable despues) {
        limpiando = true;
        hiloLimpieza.execute(() -> {
            try { Limpieza.enlazar(getApplicationContext(), false); } catch (IOException e) { /* sin enlace se enseña lo que se pueda */ }
            final List<Limpieza.App> l = Limpieza.medir(getApplicationContext()), b = Limpieza.borradas(getApplicationContext());
            enPantalla(() -> {
                limpiando = false;
                medidas = l;
                borradas = b;
                // Se fue mientras se medía: se cierra todo y al volver se mide otra vez.
                if (seccion != ACELERAR || !visible) { salirDeLimpieza(); return; }
                boolean enMenu = menu.hasFocus();
                mostrar(ACELERAR);
                if (!enMenu) principal.requestFocus();
                if (despues != null) despues.run();
            });
        });
        if (seccion == ACELERAR && medidas == null) parrafo("Midiendo las apps…");
    }

    /** Fuera de la limpieza no queda nada abierto: la siguiente vez se enciende y se mide de nuevo. */
    private void salirDeLimpieza() {
        medidas = null;
        final Context c = getApplicationContext();
        if (!hiloLimpieza.isShutdown()) hiloLimpieza.execute(() -> Limpieza.soltar(c));
    }

    private void activarLimpieza() {
        if (limpiando) { decir("Espera a que termine.", SUAVE); return; }
        if (!Limpieza.depuracion(this)) {
            TextView t = texto("1. Entra en Opciones para desarrolladores.\n2. Enciende «Depuración USB».\n3. Vuelve aquí y pulsa otra vez «Activar la limpieza».\n\nDespués, Tele al Día la enciende solo mientras limpias y la apaga al salir.", 17, TEXTO, false);
            t.setLineSpacing(dp(5), 1);
            t.setPadding(dp(26), dp(10), dp(26), dp(10));
            new Dialogo(this).setTitle("Falta encender la depuración").setView(t).setPositiveButton("Ir allí", (d, n) -> {
                if (Settings.Global.getInt(getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 0)
                    decir("Primero actívalas: en Información, pulsa 7 veces sobre Compilación.", ACENTO);
                else abrir(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
            }).setNegativeButton("Cancelar", null).show();
            return;
        }
        limpiando = true;
        decir("La tele te va a preguntar: marca «Permitir siempre» y acepta.", ACENTO);
        hiloLimpieza.execute(() -> {
            String t = "Limpieza activada.";
            int color = VERDE;
            try { Limpieza.enlazar(getApplicationContext(), true); }
            catch (Adb.SinPermiso e) { t = "No se ha aceptado. Pulsa otra vez y elige «Permitir siempre»."; color = ROJO; }
            catch (IOException e) { android.util.Log.i("TeleAlDia", "Sin limpieza: " + e); t = "La tele no contesta. Apaga y enciende la «Depuración USB», o reinicia la tele, y prueba otra vez."; color = ROJO; }
            final String s = t;
            final int k = color;
            enPantalla(() -> { limpiando = false; medidas = null; medir(() -> decir(s, k)); });
        });
    }

    private static final String AVISO_TELE = "Vino con la tele. Desaparece con sus datos y no vuelve al apagar y encender. Si te hace falta, la traes de vuelta con «Recuperar apps de la tele».";

    private void recuperar() {
        if (limpiando) { decir("Espera a que termine.", SUAVE); return; }
        final List<Limpieza.App> l = borradas;
        String[] n = new String[l.size()];
        for (int i = 0; i < n.length; i++) n[i] = Idioma.literal(l.get(i).nombre);
        new Dialogo(this).setTitle("¿Cuál quieres recuperar?").setItems(n, (d, i) ->
                limpiar("Recuperando " + n[i] + "…", () -> Limpieza.recuperar(l.get(i)) ? "Recuperada." : "La tele no deja recuperarla.")).show();
    }

    private void opciones(final Limpieza.App a) {
        if (limpiando) { decir("Espera a que termine.", SUAVE); return; }
        final String nombre = Idioma.literal(a.nombre);
        final List<String> t = new ArrayList<>();
        final List<Runnable> r = new ArrayList<>();
        if (Limpieza.enlazada()) {
            if (a.apagada) {
                t.add("Volver a activarla");
                r.add(() -> limpiar("Activando " + nombre + "…", () -> Limpieza.apagar(a, false) ? "Activada." : "La tele no deja activarla."));
            } else {
                if (a.memoria > 0) { t.add("Cerrarla ahora"); r.add(() -> limpiar("Cerrando " + nombre + "…", () -> { Limpieza.cerrar(a); return "Cerrada."; })); }
                t.add("Borrar sus datos");
                r.add(() -> seguro("¿Borrar los datos de " + nombre + "?", "Queda como recién instalada: tendrás que volver a entrar con tu cuenta.", "Borrar",
                        () -> limpiar("Borrando los datos de " + nombre + "…", () -> Limpieza.borrarDatos(a) ? "Datos borrados." : "La tele no deja borrarlos.")));
                if (a.deLaTele) {
                    t.add("Desactivarla");
                    r.add(() -> seguro("¿Desactivar " + nombre + "?", "Deja de funcionar y de gastar memoria, pero sigue en la lista. Puedes volver a activarla aquí.", "Desactivar",
                            () -> limpiar("Desactivando " + nombre + "…", () -> Limpieza.apagar(a, true) ? "Desactivada." : "La tele no deja desactivarla.")));
                }
            }
        }
        if (a.deLaTele && Limpieza.enlazada()) {
            t.add("Borrarla de la tele");
            r.add(() -> seguro("¿Borrar " + nombre + " de la tele?", AVISO_TELE, "Desinstalar",
                    () -> limpiar("Desinstalando " + nombre + "…", () -> Limpieza.desinstalar(a) ? "Desinstalada." : "La tele no deja borrarla. Prueba a desactivarla.")));
        }
        if (!a.deLaTele) {
            t.add("Desinstalarla");
            r.add(() -> {
                if (Limpieza.enlazada()) seguro("¿Desinstalar " + nombre + "?", "Se borra con todos sus datos.", "Desinstalar",
                        () -> limpiar("Desinstalando " + nombre + "…", () -> Limpieza.desinstalar(a) ? "Desinstalada." : "La tele no deja desinstalarla."));
                else {
                    // Lo pregunta Android; al volver se mide otra vez.
                    medidas = null;
                    startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.paquete)));
                }
            });
        }
        if (t.isEmpty()) { decir("Activa primero la limpieza.", SUAVE); return; }
        new Dialogo(this).setTitle(nombre).setItems(t.toArray(new String[0]), (d, n) -> r.get(n).run()).show();
    }

    /** Lo que no tiene vuelta atrás se pregunta, con «Cancelar» elegido. */
    private void seguro(String titulo, String texto, String si, Runnable listo) {
        TextView t = texto(texto, 17, TEXTO, false);
        t.setPadding(dp(26), dp(10), dp(26), dp(10));
        final AlertDialog d = new Dialogo(this).setTitle(titulo).setView(t).setPositiveButton(si, (x, n) -> listo.run()).setNegativeButton("Cancelar", null).show();
        final Button no = d.getButton(AlertDialog.BUTTON_NEGATIVE);
        no.post(no::requestFocusFromTouch);
    }

    private void desinstalarVarias() {
        if (limpiando || medidas == null) { decir("Espera a que termine.", SUAVE); return; }
        final List<Limpieza.App> suyas = new ArrayList<>();
        for (Limpieza.App a : medidas) if (!a.deLaTele) suyas.add(a);
        final int propias = suyas.size();
        for (Limpieza.App a : medidas) if (a.deLaTele) suyas.add(a);
        if (suyas.isEmpty()) { decir("No tienes apps que desinstalar.", SUAVE); return; }
        final String[] n = new String[suyas.size()];
        for (int i = 0; i < n.length; i++) n[i] = suyas.get(i).nombre + "  ·  " + (i < propias ? Idioma.cifras(Logica.tamano(suyas.get(i).todo())) : Idioma.t("Vino con la tele"));
        final boolean[] si = new boolean[n.length];
        new Dialogo(this).setTitle("¿Cuáles quieres desinstalar?").setMultiChoiceItems(n, si, (d, i, v) -> { }).setNegativeButton("Cancelar", null).setPositiveButton("Seguir", (d, x) -> {
            final List<Limpieza.App> fuera = new ArrayList<>();
            StringBuilder s = new StringBuilder();
            boolean tele = false;
            for (int i = propias; i < si.length; i++) tele |= si[i];
            for (int i = 0; i < si.length; i++) if (si[i]) { fuera.add(suyas.get(i)); s.append(s.length() > 0 ? ", " : "").append(suyas.get(i).nombre); }
            if (fuera.isEmpty()) return;
            seguro("¿Desinstalar " + fuera.size() + " apps?", Idioma.literal(s.toString()) + (tele ? "\n" + "Las de la tele se pueden recuperar después." : ""), "Desinstalar", () -> limpiar("Desinstalando…", () -> {
                int bien = 0;
                for (Limpieza.App a : fuera) if (Limpieza.desinstalar(a)) bien++;
                return "Desinstaladas: " + bien + " de " + fuera.size() + ".";
            }));
        }).show();
    }

    /** Una sola lista con todo lo que puede salir en Mi pantalla. */
    private void elegirVisibles() {
        final android.content.SharedPreferences p = Escritorio.prefs(this);
        final java.util.Set<String> ocultas = Escritorio.ocultas(p);
        final List<String[]> l = Escritorio.todo(this);
        final String[] nombres = new String[l.size()];
        final boolean[] si = new boolean[l.size()];
        for (int i = 0; i < nombres.length; i++) { nombres[i] = l.get(i)[1]; si[i] = !ocultas.contains(l.get(i)[0]); }
        new Dialogo(this).setTitle("Elige lo que se ve en Mi pantalla").setMultiChoiceItems(nombres, si, (d, n, v) -> {
            if (v) ocultas.remove(l.get(n)[0]); else ocultas.add(l.get(n)[0]);
            p.edit().putStringSet("ocultas", new java.util.TreeSet<>(ocultas)).apply();
        }).setPositiveButton("Listo", null).show().setOnDismissListener(d -> volverAPantalla("Hecho."));
    }

    private void miPantalla() {
        if (grupo >= 0) { grupo(); return; }
        titulo("Mi pantalla", "Una pantalla de inicio ligera: tus apps y la hora, sin anuncios ni recomendaciones.");
        principal = boton("Abrir mi pantalla", true, v -> startActivity(new Intent(this, Escritorio.class)));
        final ResolveInfo inicio = inicioActual();
        String quien = inicio == null ? "" : inicio.activityInfo.packageName;
        boolean mia = getPackageName().equals(quien);
        final boolean activa = botonInicioActivo();
        boolean sola = mia && !hayOtroInicio();
        if (!sola) boton(mia ? "Volver a la de Xiaomi" : activa ? "Cancelar" : "Usarla como pantalla de inicio", false, v -> usarComoInicio(!activa));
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
        for (int i = 0; i < GRUPOS.length; i++) {
            final int n = i;
            TextView[] t = fila(GRUPOS[i][0], "›", null, v -> {
                grupo = n;
                ultimaFila = null;
                mostrar(PANTALLA);
                principal.requestFocus();
            });
            t[1].setText(Idioma.t(GRUPOS[i][1]));
            t[1].setVisibility(View.VISIBLE);
        }
        parrafo("Deja pulsado OK sobre una app para hacerla favorita, moverla, ponerle PIN, ocultarla o desinstalarla.");
    }

    /** Los ajustes de un grupo. Atrás vuelve a Mi pantalla. */
    private void grupo() {
        titulo(GRUPOS[grupo][0], "Pulsa Atrás para volver a Mi pantalla.");
        int antes = contenido.getChildCount();
        switch (grupo) {
            case 0: loQueSeVe(); break;
            case 1: desdeElMovil(); break;
            case 2: laFamilia(); break;
            default: alEncender();
        }
        principal = contenido.getChildAt(antes);
    }

    private void loQueSeVe() {
        fila("Elegir lo que se ve", "Apps, botones y entradas", null, v -> elegirVisibles());
        final String ciudad = new Tiempo(this).ciudad();
        fila("El tiempo", ciudad == null ? "Elegir ciudad" : Idioma.literal(ciudad), null, v -> elegirCiudad());
        fila("Fecha hijri", Hijri.visible(this) ? Hijri.texto(this) : "Desactivado", null, v -> hijri());
        fila("Orden de las secciones", "Cambiar", null, v -> ordenar());
        final boolean ver = Apps.verRecientes(this);
        fila("Últimas apps abiertas", ver ? "Activado" : "Desactivado", null, v -> {
            // Al quitarla se olvida también lo apuntado.
            Escritorio.prefs(this).edit().putBoolean("verRecientes", !ver).remove("recientes").apply();
            volverAPantalla(ver ? "Desactivado. La lista se ha borrado." : "Activado. Sale cuando hayas abierto dos apps.");
        });
        fila("Salvapantallas con reloj", "Elegir en Ajustes", null, v -> {
            decir("En Ajustes: Preferencias del dispositivo > Salvapantallas > elige «Reloj de Tele al Día».", ACENTO);
            abrir(new Intent(Settings.ACTION_DREAM_SETTINGS),
                    new Intent(Intent.ACTION_MAIN).setClassName("com.android.tv.settings", "com.android.tv.settings.device.display.daydream.DaydreamActivity"),
                    new Intent(Settings.ACTION_DISPLAY_SETTINGS), new Intent(Settings.ACTION_SETTINGS));
        });
    }

    private void desdeElMovil() {
        fila("Mando desde el móvil", Mando.activo(this) ? "Activado" : "Desactivado", null, v -> mando());
        fila("Escribir desde el móvil", Teclado.elegido(this) ? "Activado" : "Desactivado", null, v -> teclado());
        if (Camara.app(this) == null) fila("Cámara", "Instalar Mi Cámara", null, v -> instalarCamara());
        fila("Enlaces", String.valueOf(Enlaces.lista(this).size()), null, v -> enlaces());
        fila("Wifi para invitados", Invitados.hay(this) ? Idioma.literal(Invitados.red(this)) : "Desactivado", null, v -> invitados());
        fila("Copia de seguridad", "Guardar o recuperar", null, v -> copia());
    }

    private void laFamilia() {
        fila("Citas de la familia", String.valueOf(Citas.lista(this).size()), null, v -> citas());
        fila("Nota en la pantalla", Escritorio.nota(this).isEmpty() ? "Escribir" : "Cambiar", null, v -> nota());
        fila("Recordatorios", String.valueOf(Recordatorios.lista(this).size()), null, v -> recordatorios());
        fila("Cumpleaños", String.valueOf(Cumples.lista(this).size()), null, v -> cumples());
        fila("Horas de silencio", Silencio.activo(this) ? Idioma.cifras(Silencio.texto(this)) : "Desactivado", null, v -> silencio());
        fila("Modo niños", Ninos.activo(this) ? "Activado" : "Desactivado", null, v -> ninos());
        fila("PIN para niños", Pin.activo(this) ? "Activado" : "Desactivado", null, v -> ajustarPin());
    }

    private void alEncender() {
        final boolean pedido = Encendido.pedido(this), permitido = Encendido.permitido(this);
        TextView[] salir = fila("Salir siempre al encender la tele", !pedido ? "Desactivado" : permitido ? "Activado" : "Falta el permiso", null, v -> {
            Encendido.pedir(this, !pedido || !permitido);
            if (pedido && permitido) { volverAPantalla("Desactivado."); return; }
            if (permitido) { volverAPantalla("Listo. Saldrá Mi pantalla cada vez que enciendas la tele."); return; }
            abrir(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())),
                    new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
                    new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        });
        // El registro solo sirve para buscar un fallo: queda escondido tras una pulsación larga.
        ((View) salir[2].getParent()).setOnLongClickListener(v -> { verRegistro(); return true; });
        if (pedido && !permitido) {
            parrafo("Falta permitir a Tele al Día «Mostrar sobre otras aplicaciones» en Ajustes. Si tu tele no lo enseña, usa este comando ADB desde el móvil:");
            comando("appops set " + getPackageName() + " SYSTEM_ALERT_WINDOW allow");
        }
        final Apps.Ficha elegida = Aperturas.alEncender(this) == null ? null : Apps.buscar(this, Aperturas.alEncender(this));
        fila("Abrir una app al encender", elegida == null ? "Ninguna" : Idioma.literal(elegida.nombre), null, v -> elegirApp(elegida != null, f -> {
            Aperturas.alEncender(this, f == null ? null : f.paquete);
            volverAPantalla(f == null ? "Hecho." : pedido ? "Listo. Se abrirá al encender la tele. Si tocas el mando antes, no se abre."
                    : "Listo. Activa también «Salir siempre al encender la tele» para que funcione bien.");
        }));
        fila("Abrir apps a su hora", String.valueOf(Aperturas.lista(this).size()), null, v -> aperturas());
        ResolveInfo inicio = inicioActual();
        boolean sola = inicio != null && getPackageName().equals(inicio.activityInfo.packageName) && !hayOtroInicio();
        if (sola) {
            subtitulo("Recuperar la pantalla de Xiaomi");
            parrafo("Usa este comando ADB desde el móvil (IP de la tele: " + ip() + "). Hazlo antes de desinstalar esta app.");
            comando("pm enable " + deFabrica());
        }
    }

    private void hijri() {
        final int a = Hijri.ajuste(this);
        final boolean si = Hijri.visible(this);
        new Dialogo(this).setTitle("Fecha hijri").setItems(new String[] {"Un día antes", "Un día después", si ? "No mostrarla" : "Mostrarla"}, (d, n) -> {
            if (n == 2) Estilo.prefs(this).edit().putBoolean("hijri", !si).apply();
            else Hijri.ajustar(this, a + (n == 0 ? -1 : 1));
            volverAPantalla(Hijri.visible(this) ? "Hoy es " + Hijri.texto(this) + "." : "Hecho.");
        }).show();
    }

    private void enlaces() {
        final List<Enlaces.Enlace> l = Enlaces.lista(this);
        if (l.isEmpty()) { decir("Se añaden desde el móvil: abre «Mando desde el móvil» y toca Enviar.", ACENTO); return; }
        String[] t = new String[l.size()];
        for (int i = 0; i < t.length; i++) t[i] = Idioma.literal(l.get(i).nombre);
        new Dialogo(this).setTitle("Pulsa uno para quitarlo").setItems(t, (d, n) -> {
            Enlaces.quitar(this, l.get(n).url);
            volverAPantalla("Enlace quitado.");
        }).setNegativeButton("Cerrar", null).show();
    }

    private void citas() {
        final List<Citas.Cita> l = Citas.lista(this);
        if (l.isEmpty()) { decir("Se añaden desde el móvil: abre «Mando desde el móvil» y toca Recordatorios.", ACENTO); return; }
        String[] t = new String[l.size()];
        for (int i = 0; i < t.length; i++) t[i] = Idioma.literal(Citas.linea(l.get(i)));
        new Dialogo(this).setTitle("Pulsa una para quitarla").setItems(t, (d, n) -> {
            Citas.quitar(this, l.get(n).id);
            volverAPantalla("Cita quitada.");
        }).setNegativeButton("Cerrar", null).show();
    }

    private void nota() {
        escribir("Nota en la pantalla", Escritorio.nota(this), t -> {
            Escritorio.nota(this, t);
            volverAPantalla(t.trim().isEmpty() ? "Nota quitada." : "Guardado.");
        });
    }

    /** Solo las que se pueden abrir sin PIN. Null: ninguna. */
    private void elegirApp(final boolean hayUna, final Consumer<Apps.Ficha> listo) {
        final List<Apps.Ficha> l = Apps.listar(this);
        l.removeIf(f -> Apps.cerrada(this, f));
        String[] t = new String[l.size() + (hayUna ? 1 : 0)];
        if (hayUna) t[0] = "Ninguna";
        for (int i = 0; i < l.size(); i++) t[i + (hayUna ? 1 : 0)] = Idioma.literal(l.get(i).nombre);
        new Dialogo(this).setTitle("Elige la app").setItems(t, (d, n) -> listo.accept(hayUna && n == 0 ? null : l.get(n - (hayUna ? 1 : 0))))
                .setNegativeButton("Cancelar", null).show();
    }

    private void aperturas() {
        final List<Aperturas.Apertura> l = Aperturas.lista(this);
        final boolean cabe = l.size() < Aperturas.MAXIMO;
        final int antes = cabe ? 1 : 0;
        String[] t = new String[l.size() + antes];
        if (cabe) t[0] = "Añadir";
        for (int i = 0; i < l.size(); i++) {
            Apps.Ficha f = Apps.buscar(this, l.get(i).paquete);
            t[i + antes] = "Quitar" + "  ·  " + Idioma.cifras(l.get(i).hhmm()) + "  ·  " + Idioma.literal(f == null ? l.get(i).paquete : f.nombre)
                    + (l.get(i).diaria ? "  ·  cada día" : "");
        }
        new Dialogo(this).setTitle("Abrir apps a su hora").setItems(t, (d, n) -> {
            if (cabe && n == 0) { elegirApp(false, this::elegirHora); return; }
            Aperturas.quitar(this, l.get(n - antes).id);
            volverAPantalla("Hecho.");
        }).setNegativeButton("Cerrar", null).show();
    }

    private void elegirHora(final Apps.Ficha f) {
        String[] minutos = new String[12];
        horas(h -> {
            for (int i = 0; i < 12; i++) minutos[i] = Idioma.cifras(String.format(Locale.ROOT, "%02d:%02d", h, i * 5));
            new Dialogo(this).setTitle("¿A qué hora?").setItems(minutos, (x, m) ->
                new Dialogo(this).setTitle("¿Cuándo?").setItems(new String[] {"Cada día", "Solo una vez"}, (y, n) -> {
                    Aperturas.anadir(this, f.paquete, h, m * 5, n == 0);
                    volverAPantalla(Encendido.permitido(this) ? "Listo. La tele tiene que estar encendida a esa hora."
                            : "Para que funcione con otra app abierta, activa «Salir siempre al encender la tele».");
                }).show()).show();
        });
    }

    private void recordatorios() {
        final List<Recordatorios.Nota> l = Recordatorios.lista(this);
        if (l.isEmpty()) { decir("Se añaden desde el móvil: abre «Mando desde el móvil» y toca Recordatorios.", ACENTO); return; }
        String[] t = new String[l.size()];
        for (int i = 0; i < t.length; i++) t[i] = Idioma.cifras(l.get(i).hhmm()) + "  ·  " + Idioma.literal(l.get(i).texto) + (l.get(i).diario ? "  ·  cada día" : "");
        new Dialogo(this).setTitle("Pulsa uno para quitarlo").setItems(t, (d, n) -> {
            Recordatorios.quitar(this, l.get(n).id);
            volverAPantalla("Recordatorio quitado.");
        }).setNegativeButton("Cerrar", null).show();
    }

    /** Cada pulsación sube una sección un puesto, y la lista sigue abierta para poder repetir. */
    private void ordenar() {
        final List<String> l = Escritorio.orden(this);
        String[] t = new String[l.size()];
        for (int i = 0; i < t.length; i++) t[i] = Idioma.cifras(String.valueOf(i + 1)) + "  ·  " + l.get(i);
        new Dialogo(this).setTitle("Pulsa una para subirla").setItems(t, (d, n) -> {
            if (n > 0) Collections.swap(l, n, n - 1);
            Apps.guardar(Escritorio.prefs(this), "secciones", l);
            ordenar();
        }).setNegativeButton("Listo", null).show();
    }

    private void instalarCamara() {
        if (ocupado) { decir("Espera a que termine, o pulsa Parar.", SUAVE); return; }
        if (sinPermisoDeInstalar()) return;
        empezar();
        decir("Comprobando " + Idioma.literal(Camara.NOMBRE) + "…", SUAVE);
        hilo.execute(() -> {
            final Hallazgo h = new Hallazgo();
            h.nombre = Camara.NOMBRE;
            h.paquete = Camara.PAQUETE;
            new Buscador(this, fuentes).camara(h);
            final boolean bien = h.instalable() && una(h);
            enPantalla(() -> {
                terminar();
                if (bien) volverAPantalla("Mi Cámara instalada. La tienes en Accesos.");
                else decir(h.nota, ROJO);
            });
        });
    }

    private void silencio() {
        final boolean si = Silencio.activo(this);
        final int de = Silencio.desde(this), a = Silencio.hasta(this);
        String[] t = si ? new String[] {"Desactivarlas", "Empiezan a las " + Idioma.cifras(de + ":00"), "Acaban a las " + Idioma.cifras(a + ":00")} : new String[] {"Activarlas"};
        new Dialogo(this).setTitle("Horas de silencio").setItems(t, (d, n) -> {
            if (n == 0) {
                Silencio.poner(this, !si, de, a);
                volverAPantalla(si ? "Desactivado." : "Activado. Los avisos saldrán sin sonido. El temporizador de cocina sí suena.");
            } else horas(h -> {
                Silencio.poner(this, true, n == 1 ? h : de, n == 1 ? a : h);
                volverAPantalla("Guardado.");
            });
        }).show();
    }

    private void horas(Consumer<Integer> listo) {
        String[] t = new String[24];
        for (int i = 0; i < 24; i++) t[i] = Idioma.cifras(String.format(Locale.ROOT, "%02d:00", i));
        new Dialogo(this).setTitle("¿A qué hora?").setItems(t, (d, h) -> listo.accept(h)).setNegativeButton("Cancelar", null).show();
    }

    private void cumples() {
        final List<Cumples.Cumple> l = Cumples.lista(this);
        if (l.isEmpty()) { decir("Se añaden desde el móvil: abre «Mando desde el móvil» y toca Recordatorios.", ACENTO); return; }
        String[] t = new String[l.size()];
        for (int i = 0; i < t.length; i++) t[i] = Idioma.cifras(l.get(i).dia + "/" + l.get(i).mes) + "  ·  " + Idioma.literal(l.get(i).nombre);
        new Dialogo(this).setTitle("Pulsa uno para quitarlo").setItems(t, (d, n) -> {
            Cumples.quitar(this, l.get(n).id);
            volverAPantalla("Cumpleaños quitado.");
        }).setNegativeButton("Cerrar", null).show();
    }

    private void invitados() {
        if (!Invitados.hay(this)) { decir("Se pone desde el móvil: abre «Mando desde el móvil» y toca Enviar.", ACENTO); return; }
        new Dialogo(this).setTitle(Idioma.literal(Invitados.red(this))).setItems(new String[] {"Quitar"}, (d, n) -> {
            Invitados.quitar(this);
            volverAPantalla("Hecho.");
        }).show();
    }

    private void teclado() {
        if (Teclado.permitido(this)) { getSystemService(InputMethodManager.class).showInputMethodPicker(); return; }
        LinearLayout caja = columna();
        caja.setPadding(dp(24), dp(10), dp(24), 0);
        TextView t = texto("Tele al Día pasa a ser el teclado de la tele: escribes con el mando, como siempre, o desde el móvil. No guarda lo que escribes. Algunas apps, como YouTube, usan su propio teclado y ahí no sirve.\n\nEn la pantalla que se abre, activa «Teclado de Tele al Día». Después vuelve aquí y elígelo.\n\nSi tu tele no lo enseña, usa estos comandos ADB desde el móvil:", 15, TEXTO, false);
        t.setLineSpacing(0, 1.2f);
        caja.addView(t);
        TextView k = textoTal("ime enable " + Teclado.id(this) + "\nime set " + Teclado.id(this), 15, ACENTO, false);
        k.setTypeface(Typeface.MONOSPACE);
        k.setTextDirection(View.TEXT_DIRECTION_LTR);
        k.setPadding(0, dp(8), 0, 0);
        caja.addView(k);
        AlertDialog d = new Dialogo(this).setTitle("Escribir desde el móvil").setView(caja)
                .setPositiveButton("Abrir Ajustes", (x, n) -> abrir(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS),
                        new Intent(Intent.ACTION_MAIN).setClassName("com.android.tv.settings", "com.android.tv.settings.inputmethod.KeyboardActivity"),
                        new Intent(Settings.ACTION_SETTINGS))).setNegativeButton("Cerrar", null).create();
        d.show();
        d.getWindow().setLayout(dp(640), -2);
    }

    private void ninos() {
        if (!Pin.activo(this)) { Pin.crear(this, this::ninos); return; }
        final Set<String> suyas = Ninos.apps(this);
        final boolean si = Ninos.activo(this);
        new Dialogo(this).setTitle("Modo niños").setItems(new String[] {"Elegir sus apps (" + suyas.size() + ")", "Tiempo al día: " + cuantoTiempo(Ninos.limite(this)), si ? "Desactivarlo" : "Activarlo"}, (d, n) -> {
            if (n == 0) { elegirNinos(suyas); return; }
            if (n == 1) { tiempoNinos(); return; }
            if (!si && suyas.isEmpty()) { decir("Primero elige sus apps.", ACENTO); return; }
            Ninos.poner(this, !si);
            if (si) volverAPantalla("Modo niños desactivado.");
            else startActivity(new Intent(this, Escritorio.class));
        }).show();
    }

    private static String cuantoTiempo(int minutos) {
        return minutos == 0 ? "sin límite" : minutos == 60 ? "1 hora" : minutos == 90 ? "1 hora y media" : minutos % 60 == 0 ? minutos / 60 + " horas" : minutos + " minutos";
    }

    private void tiempoNinos() {
        String[] t = new String[Ninos.TIEMPOS.length];
        for (int i = 0; i < t.length; i++) t[i] = cuantoTiempo(Ninos.TIEMPOS[i]);
        new Dialogo(this).setTitle("Tiempo al día").setItems(t, (d, n) -> {
            Ninos.limitar(this, Ninos.TIEMPOS[n]);
            volverAPantalla(n == 0 ? "Guardado." : !Encendido.permitido(this) ? "Para que funcione con otra app abierta, activa «Salir siempre al encender la tele»."
                    : "Guardado. Cuenta solo con el modo niños activado. Al acabarse, la tele pide el PIN.");
        }).setNegativeButton("Cancelar", null).show();
    }

    private void elegirNinos(final Set<String> suyas) {
        final List<Apps.Ficha> apps = Apps.listar(this);
        String[] t = new String[apps.size()];
        boolean[] si = new boolean[apps.size()];
        for (int i = 0; i < t.length; i++) { t[i] = apps.get(i).nombre; si[i] = suyas.contains(apps.get(i).paquete); }
        new Dialogo(this).setTitle("Apps para los niños").setMultiChoiceItems(t, si, (d, n, marcada) -> {
            if (marcada) suyas.add(apps.get(n).paquete); else suyas.remove(apps.get(n).paquete);
        }).setPositiveButton("Guardar", (d, n) -> {
            Ninos.elegir(this, suyas);
            volverAPantalla("Guardado. Para empezar: Modo niños, Activarlo.");
        }).setNegativeButton("Cancelar", null).show();
    }

    private void verRegistro() {
        ResolveInfo tele = getPackageManager().resolveActivity(new Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI), 0);
        ResolveInfo inicio = inicioActual();
        String t = "Permiso: " + (Encendido.permitido(this) ? "sí" : "NO")
                + "  ·  Inicio: " + (inicio == null ? "?" : inicio.activityInfo.packageName)
                + "\nApp de canales: " + (tele == null ? "?" : tele.activityInfo.packageName) + "\n\n" + Encendido.registro();
        TextView v = texto(t, 14, TEXTO, false);
        v.setTypeface(Typeface.MONOSPACE);
        v.setTextDirection(View.TEXT_DIRECTION_LTR);
        v.setPadding(dp(24), dp(8), dp(24), dp(8));
        ScrollView s = new ScrollView(this);
        s.addView(v);
        new Dialogo(this).setTitle("Registro de encendido").setView(s).setPositiveButton("Cerrar", null).show();
    }

    private void verFallos(String[] fallos) {
        TextView v = textoTal(TextUtils.join("\n\n", fallos), 12, TEXTO, false);
        v.setTypeface(Typeface.MONOSPACE);
        v.setTextDirection(View.TEXT_DIRECTION_LTR);
        v.setPadding(dp(24), dp(8), dp(24), dp(8));
        ScrollView s = new ScrollView(this);
        s.addView(v);
        AlertDialog d = new Dialogo(this).setTitle("Registro de fallos").setView(s).setPositiveButton("Cerrar", null)
                .setNegativeButton("Borrar", (x, n) -> { Fallos.borrar(this); mostrar(ACERCA); principal.requestFocus(); }).create();
        d.getWindow().setLayout(dp(820), -2);
        d.show();
    }

    private void elegirCiudad() {
        final EditText campo = new EditText(this);
        campo.setHint(Idioma.t("Nombre de la ciudad"));
        campo.setSingleLine(true);
        campo.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        LinearLayout caja = columna();
        caja.setPadding(dp(24), dp(12), dp(24), 0);
        caja.addView(campo);
        Dialogo b = new Dialogo(this).setTitle("El tiempo").setView(caja)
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
                    for (int i = 0; i < textos.length; i++) textos[i] = Idioma.literal(lista.get(i).nombre) + "  ·  " + Idioma.literal(lista.get(i).detalle);
                    decir("", SUAVE);
                    new Dialogo(this).setTitle("¿Cuál es la tuya?").setItems(textos, (d, n) -> {
                        new Tiempo(this).elegir(lista.get(n));
                        volverAPantalla("Listo. El tiempo de " + Idioma.literal(lista.get(n).nombre) + " saldrá junto a la hora.");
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
        Pin.verificar(this, "Escribe tu PIN", () -> new Dialogo(this).setTitle("PIN para niños")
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
        v.setTextDirection(View.TEXT_DIRECTION_LTR);
        v.setPadding(dp(14), dp(9), dp(14), dp(9));
        v.setBackground(Estilo.caja(this, PANEL));
        contenido.addView(v, margen(-1, -2, 4));
    }

    private static String ip() {
        String ip = Web.ip();
        return ip == null ? "mírala en Información > Estado" : ip;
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
        titulo("Fuentes de las actualizaciones", "Añade una app que publique su APK en GitHub y la buscaremos también.");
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
        titulo("Diseño", "Elige el idioma, el color y el fondo.");
        contenido.addView(textoTal("Idioma  ·  اللغة", 19, TEXTO, true));
        LinearLayout f = hilera();
        for (int i = 0; i < Idioma.CODIGOS.length; i++) idioma(f, i);
        subtitulo("Color");
        f = hilera();
        for (int i = 0; i < Estilo.TEMAS.length; i++)
            muestra(f, Estilo.TEMAS[i], Fondos.muestra(Estilo.COLORES[i], dp(120), dp(68)), Estilo.tema(this) == i, "tema", i);
        final boolean noche = Estilo.prefs(this).getBoolean("noche", true);
        View n = (View) fila("Colores más oscuros por la noche", noche ? "De 21:00 a 7:00" : "Desactivado", null,
                v -> cambiarDiseno("noche", e -> e.putBoolean("noche", !noche)))[2].getParent();
        View letra = (View) fila("Tamaño de la letra", Estilo.letraGrande(this) ? "Grande" : "Normal", null,
                v -> cambiarDiseno("letra", e -> e.putInt("letra", Estilo.letraGrande(this) ? 0 : 1)))[2].getParent();
        final int iconos = Estilo.iconos(this);
        View tamano = (View) fila("Tamaño de los iconos", iconos == 0 ? "Pequeños" : iconos == 1 ? "Normales" : "Grandes", null,
                v -> cambiarDiseno("iconos", e -> e.putInt("iconos", (iconos + 1) % 3)))[2].getParent();
        View fiestas = (View) fila("Colores de Ramadán y los Eid", Estilo.prefs(this).getBoolean("fiestas", true) ? "Automáticos" : "Desactivado", null,
                v -> fiestas())[2].getParent();
        String enfocar = String.valueOf(getIntent().getStringExtra(ENFOCAR));
        if (enfocar.equals("noche")) principal = n;
        if (enfocar.equals("letra")) principal = letra;
        if (enfocar.equals("iconos")) principal = tamano;
        if (enfocar.equals("fiestas")) principal = fiestas;
        subtitulo("Reloj del salvapantallas");
        f = hilera();
        for (int i = 0; i < RelojVista.NOMBRES.length; i++)
            muestra(f, RelojVista.NOMBRES[i], RelojVista.muestra(this, i, dp(100), dp(56)), RelojVista.elegido(this) == i, "reloj", i);
        subtitulo("Fondo de Mi pantalla");
        f = hilera();
        int fondos = Fotos.hay(this) ? Fondos.NOMBRES.length : Fondos.NOMBRES.length - 1;
        for (int i = 0; i < fondos; i++) {
            final int tipo = i;
            muestra(f, Fondos.NOMBRES[i], null, Estilo.fondoGuardado(this) == i, "fondo", i);
            cargarEn(imagenDe(f, i), () -> Estilo.imagen(this, tipo, dp(100), dp(56), 40));
        }
        getIntent().removeExtra(ENFOCAR);
    }

    private static ImageView imagenDe(LinearLayout hilera, int n) {
        return (ImageView) ((FrameLayout) ((LinearLayout) hilera.getChildAt(n)).getChildAt(0)).getChildAt(0);
    }

    /** Las imágenes se preparan aparte, para que la pantalla salga al momento. */
    private void cargarEn(final ImageView v, final Supplier<Bitmap> imagen) {
        hiloIconos.execute(() -> {
            final Bitmap b = imagen.get();
            enPantalla(() -> v.setImageBitmap(b));
        });
    }

    private void album() {
        final File[] todo = Fotos.todo(this);
        titulo("Álbum", todo.length == 0 ? "Envía fotos y vídeos cortos desde el móvil y míralos en grande."
                : "Tienes " + todo.length + " de " + Fotos.MAXIMO + ". Pulsa una para verla, ponerle nombre o quitarla.");
        if (todo.length > 0) principal = boton("Ver el álbum", true, v -> startActivity(new Intent(this, Album.class)));
        Button enviar = boton("Enviar fotos y vídeos desde el móvil", todo.length == 0, v -> recibirFotos());
        if (principal == null) principal = enviar;
        fila("Música del álbum", String.valueOf(Musica.lista(this).length), null, v -> musica());
        LinearLayout f = null;
        for (int i = 0; i < todo.length; i++) {
            if (i % 6 == 0) f = hilera();
            final File foto = todo[i];
            final int cual = i;
            String nombre = Fotos.nombreDe(this, foto);
            marco(f, (Fotos.esVideo(foto) ? "▶ " : "") + Idioma.literal(nombre.isEmpty() ? String.valueOf(i + 1) : nombre), null, false, 100, 56, v -> foto(foto, cual));
            cargarEn(imagenDe(f, i % 6), () -> Fondos.foto(Fotos.esVideo(foto) ? Fotos.mini(foto) : foto, Estilo.COLORES[0], dp(100), dp(56), -110));
        }
    }

    private void verAlbum() {
        mostrar(ALBUM);
        principal.requestFocus();
    }

    private void foto(final File foto, final int cual) {
        new Dialogo(this).setTitle(Idioma.literal(Fotos.nombreDe(this, foto))).setItems(new String[] {"Verla en grande", "Ponerle nombre", "Quitar"}, (d, n) -> {
            if (n == 0) startActivity(new Intent(this, Album.class).putExtra(Album.DESDE, cual));
            else if (n == 1) nombrar(foto);
            else { Fotos.quitar(this, foto); verAlbum(); }
        }).show();
    }

    private void nombrar(final File foto) {
        escribir("Nombre de la foto", Fotos.nombreDe(this, foto), t -> { Fotos.nombrar(this, foto, t); verAlbum(); });
    }

    private void escribir(String titulo, String texto, Consumer<String> listo) {
        final EditText campo = new EditText(this);
        campo.setText(texto);
        campo.setSingleLine(true);
        campo.setImeOptions(EditorInfo.IME_ACTION_DONE);
        LinearLayout caja = columna();
        caja.setPadding(dp(24), dp(12), dp(24), 0);
        caja.addView(campo);
        final Runnable guardar = () -> listo.accept(campo.getText().toString());
        final AlertDialog d = new Dialogo(this).setTitle(titulo).setView(caja)
                .setPositiveButton("Guardar", (x, n) -> guardar.run()).setNegativeButton("Cancelar", null).show();
        campo.setOnEditorActionListener((v, accion, tecla) -> {
            if (accion != EditorInfo.IME_ACTION_DONE && tecla == null) return false;
            d.dismiss();
            guardar.run();
            return true;
        });
    }

    private void fiestas() {
        final boolean si = Estilo.prefs(this).getBoolean("fiestas", true);
        final long hasta = System.currentTimeMillis() + 10L * 60000;
        new Dialogo(this).setTitle("Colores de Ramadán y los Eid").setItems(new String[] {si ? "Desactivarlos" : "Activarlos",
                "Ver 10 minutos los de Ramadán", "Ver 10 minutos los de Eid al-Fitr", "Ver 10 minutos los de Eid al-Adha"}, (d, n) ->
                cambiarDiseno("fiestas", e -> {
                    if (n == 0) e.putBoolean("fiestas", !si).remove("muestraHasta");
                    else e.putInt("muestra", n).putLong("muestraHasta", hasta);
                })).show();
    }

    private void idioma(LinearLayout fila, final int n) {
        boolean elegido = Idioma.CODIGOS[n].equals(Idioma.elegido(this));
        TextView t = textoTal((elegido ? "✓ " : "") + Idioma.NOMBRES[n], 17, elegido ? ACENTO : TEXTO, elegido);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(20), dp(6), dp(20), dp(6));
        t.setFocusable(true);
        t.setBackground(fondo(FILA, FOCO, ACENTO));
        t.setOnClickListener(v -> cambiarDiseno("idioma", e -> e.putString("idioma", Idioma.CODIGOS[n])));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        if (n > 0) p.setMarginStart(dp(12));
        fila.addView(t, p);
        if (elegido) principal = t;
    }

    /** Guarda un cambio de aspecto y vuelve a dibujar la app en esta misma sección. */
    private void cambiarDiseno(String clave, Consumer<SharedPreferences.Editor> cambio) {
        if (ocupado) { decir("Espera a que termine, o pulsa Parar.", SUAVE); return; }
        SharedPreferences.Editor e = Estilo.prefs(this).edit();
        cambio.accept(e);
        e.apply();
        getIntent().putExtra(SECCION, DISENO).putExtra(ENFOCAR, clave);
        recreate();
    }

    // ---------- Desde el móvil ----------

    /** Ventana con el código QR. El texto se puede cambiar mientras está abierta. */
    private AlertDialog ventanaQr(String titulo, String pasos, String direccion, String cerrar, TextView[] texto, Runnable alCerrar) {
        LinearLayout caja = new LinearLayout(this);
        caja.setGravity(Gravity.CENTER_VERTICAL);
        caja.setPadding(dp(24), dp(16), dp(24), dp(8));
        ImageView qr = new ImageView(this);
        qr.setImageBitmap(dibujarQr(direccion));
        qr.setContentDescription(Idioma.t("Código QR"));
        caja.addView(qr, new LinearLayout.LayoutParams(dp(190), dp(190)));
        LinearLayout lado = columna();
        lado.setPaddingRelative(dp(24), 0, 0, 0);
        TextView t = texto(pasos, 16, TEXTO, false);
        t.setLineSpacing(0, 1.2f);
        lado.addView(t);
        TextView otra = texto("Sin cámara, escribe en el navegador:", 14, SUAVE, false);
        otra.setPadding(0, dp(12), 0, dp(2));
        lado.addView(otra);
        TextView enlace = textoTal(direccion, 15, ACENTO, false);
        enlace.setTextDirection(View.TEXT_DIRECTION_LTR);
        lado.addView(enlace);
        caja.addView(lado, new LinearLayout.LayoutParams(dp(340), -2));
        if (texto != null) texto[0] = t;
        AlertDialog d = new Dialogo(this).setTitle(titulo).setView(caja).setNegativeButton(cerrar, null).create();
        ventanaQr = d;
        d.setOnDismissListener(x -> { ventanaQr = null; alCerrar.run(); });
        d.show();
        d.getWindow().setLayout(dp(630), -2);
        return d;
    }

    private boolean sinWifi() {
        if (Web.ip() != null) return false;
        decir("La tele no está conectada a tu wifi.", ROJO);
        return true;
    }

    private void recibirFotos() {
        if (sinWifi()) return;
        if (Fotos.todo(this).length >= Fotos.MAXIMO) { decir("El álbum está lleno. Quita alguna foto para añadir otra.", ROJO); return; }
        final String pasos = "1. Conecta el móvil al mismo wifi.\n2. Lee el código con la cámara.\n3. Elige fotos o vídeos cortos y envíalos.";
        final AlertDialog[] ventana = new AlertDialog[1];
        final TextView[] texto = new TextView[1];
        final AtomicInteger recibidas = new AtomicInteger();
        final boolean habia = Fotos.hay(this);
        final Web web;
        try {
            web = new Web(8099, Web.clave(6), false, p -> {
                if (p.metodo.equals("GET")) return Web.pagina(this, "enviar.html");
                if (p.ruta.equals("/fin")) {
                    enPantalla(() -> { if (ventana[0] != null) ventana[0].dismiss(); });
                    return Web.Respuesta.texto("bien");
                }
                boolean video = p.datos.containsKey("v");
                if (Fotos.todo(this).length >= Fotos.MAXIMO || (video && Fotos.videos(this) >= Fotos.MAX_VIDEOS)) return Web.Respuesta.error("lleno");
                if (video && p.largo + (500L << 20) > getCacheDir().getUsableSpace()) return Web.Respuesta.error("espacio");
                File temporal = File.createTempFile("foto", ".tmp", getCacheDir());
                try {
                    if (!p.guardar(temporal, video ? 200 << 20 : 15 << 20)) return Web.Respuesta.error("grande");
                    if (!(video ? Fotos.anadirVideo(this, temporal, p.datos.get("n")) : Fotos.anadir(this, temporal, p.datos.get("n")))) return Web.Respuesta.error("mal");
                } finally { temporal.delete(); }
                final int n = recibidas.incrementAndGet();
                enPantalla(() -> texto[0].setText(Idioma.t(pasos) + "\n\n" + Idioma.t("Recibidas: " + n)));
                return Web.Respuesta.texto("bien");
            });
        } catch (IOException e) { decir("No se pudo preparar el envío. Prueba otra vez.", ROJO); return; }
        ventana[0] = ventanaQr("Fotos y vídeos", pasos, web.direccion(), "Cerrar", texto, () -> {
            web.cerrar();
            if (recibidas.get() == 0 || isDestroyed()) return;
            // Con las primeras fotos, el fondo pasa a ser el álbum. Después se respeta lo que haya elegido.
            if (!habia && Fotos.hay(this)) Estilo.prefs(this).edit().putInt("fondo", Fondos.FOTO).apply();
            diseno = Estilo.marca(this);
            verAlbum();
        });
    }

    private void musica() {
        final File[] l = Musica.lista(this);
        final boolean cabe = l.length < Musica.MAXIMO;
        String[] t = new String[l.length + (cabe ? 1 : 0)];
        for (int i = 0; i < l.length; i++) t[i] = "Quitar «" + Idioma.literal(Musica.nombreDe(this, l[i])) + "»";
        if (cabe) t[l.length] = "Enviar canciones desde el móvil";
        new Dialogo(this).setTitle("Música del álbum").setItems(t, (d, n) -> {
            if (n == l.length) { recibirMusica(); return; }
            Musica.quitar(this, l[n]);
            verAlbum();
        }).setNegativeButton("Cerrar", null).show();
    }

    private void recibirMusica() {
        if (sinWifi()) return;
        final AlertDialog[] ventana = new AlertDialog[1];
        final AtomicInteger recibidas = new AtomicInteger();
        final Web web;
        try {
            web = new Web(8099, Web.clave(6), false, p -> {
                if (p.metodo.equals("GET")) return Web.pagina(this, "musica.html");
                if (p.ruta.equals("/fin")) {
                    enPantalla(() -> { if (ventana[0] != null) ventana[0].dismiss(); });
                    return Web.Respuesta.texto("bien");
                }
                if (Musica.lista(this).length >= Musica.MAXIMO) return Web.Respuesta.error("lleno");
                if (p.largo + (500L << 20) > getCacheDir().getUsableSpace()) return Web.Respuesta.error("espacio");
                File temporal = File.createTempFile("cancion", ".tmp", getCacheDir());
                try {
                    if (!p.guardar(temporal, 40 << 20)) return Web.Respuesta.error("grande");
                    if (!Musica.anadir(this, temporal, p.datos.get("n"))) return Web.Respuesta.error("mal");
                } finally { temporal.delete(); }
                recibidas.incrementAndGet();
                return Web.Respuesta.texto("bien");
            });
        } catch (IOException e) { decir("No se pudo preparar el envío. Prueba otra vez.", ROJO); return; }
        ventana[0] = ventanaQr("Música del álbum", "1. Conecta el móvil al mismo wifi.\n2. Lee el código con la cámara.\n3. Elige las canciones y envíalas.", web.direccion(), "Cerrar", null, () -> {
            web.cerrar();
            if (recibidas.get() > 0 && !isDestroyed()) verAlbum();
        });
    }

    private void copia() {
        final File[] l = Copia.automaticas(this);
        String[] t = new String[l.length + 1];
        t[0] = "Guardar o recuperar desde el móvil";
        for (int i = 0; i < l.length; i++) t[i + 1] = "Volver a la copia del " + Idioma.cifras(new java.text.SimpleDateFormat("d/M/yyyy", Locale.ROOT).format(new java.util.Date(Copia.cuando(l[i]))));
        new Dialogo(this).setTitle("Copia de seguridad").setItems(t, (d, n) -> {
            if (n == 0) copiaDesdeElMovil(); else volverA(l[n - 1], t[n]);
        }).setNegativeButton("Cerrar", null).show();
    }

    private void volverA(final File copia, String cual) {
        TextView t = texto("Se cambian los ajustes y las fotos de ahora por los de esa copia.", 17, TEXTO, false);
        t.setPadding(dp(26), dp(8), dp(26), dp(8));
        new Dialogo(this).setTitle(cual).setView(t).setPositiveButton("Recuperar", (d, n) -> {
            decir("Recuperando…", SUAVE);
            hilo.execute(() -> {
                final boolean bien = Copia.recuperar(this, copia);
                enPantalla(() -> { if (bien) copiaRecuperada(); else decir("Esa copia no se puede leer. No se ha cambiado nada.", ROJO); });
            });
        }).setNegativeButton("Cancelar", null).show();
    }

    private void copiaRecuperada() {
        getIntent().putExtra(SECCION, PANTALLA).putExtra(GRUPO, 1).putExtra(MENSAJE, "Copia recuperada. El PIN no va en la copia: sigue como estaba.");
        recreate();
    }

    private void copiaDesdeElMovil() {
        if (sinWifi()) return;
        final AlertDialog[] ventana = new AlertDialog[1];
        final Web web;
        try {
            web = new Web(8099, Web.clave(6), false, p -> {
                if (p.metodo.equals("GET") && p.ruta.equals("/copia.zip")) {
                    File f = new File(getCacheDir(), "copia.zip");
                    Copia.guardar(this, f);
                    Web.Respuesta r = Web.Respuesta.datos("application/zip", null);
                    r.archivo = f;
                    r.descarga = "tele-al-dia-" + LocalDate.now() + ".zip";
                    return r;
                }
                if (p.metodo.equals("GET")) return Web.pagina(this, "copia.html");
                File f = new File(getCacheDir(), "vuelta.zip");
                try {
                    if (!p.guardar(f, 200 << 20) || !Copia.recuperar(this, f)) return Web.Respuesta.error("mal");
                } finally { f.delete(); }
                enPantalla(() -> {
                    if (ventana[0] != null) ventana[0].dismiss();
                    copiaRecuperada();
                });
                return Web.Respuesta.texto("bien");
            });
        } catch (IOException e) { decir("No se pudo preparar el envío. Prueba otra vez.", ROJO); return; }
        ventana[0] = ventanaQr("Copia de seguridad", "1. Conecta el móvil al mismo wifi.\n2. Lee el código con la cámara.\n3. Guarda una copia en el móvil o recupera la que tengas.\n\nLleva favoritas, orden, diseño, ciudad, cumpleaños y fotos. No lleva vídeos, música, la clave del wifi ni el PIN.",
                web.direccion(), "Cerrar", null, () -> {
                    web.cerrar();
                    new File(getCacheDir(), "copia.zip").delete();
                });
    }

    private void mando() {
        if (!Mando.activo(this)) { if (!sinWifi()) { Mando.activar(this, true); verMando(); } return; }
        new Dialogo(this).setTitle("Mando desde el móvil").setItems(new String[] {"Ver el código QR", "Apagarlo"}, (d, n) -> {
            if (n == 0) { if (!sinWifi()) verMando(); return; }
            Mando.activar(this, false);
            volverAPantalla("Apagado. Los enlaces guardados en los móviles ya no sirven.");
        }).show();
    }

    private void verMando() {
        String direccion = Mando.direccion(this);
        if (direccion == null) { decir("No se pudo preparar el envío. Prueba otra vez.", ROJO); return; }
        ventanaQr("Mando desde el móvil", "1. Conecta el móvil al mismo wifi.\n2. Lee el código con la cámara.\n3. Abre apps y enlaces, envía mensajes y pon recordatorios.\n\nGuarda la página en la pantalla de inicio del móvil. Si un día no abre, vuelve a leer el código.",
                direccion, "Cerrar", null, () -> { if (!isDestroyed()) volverAPantalla(Encendido.permitido(this) ? "Listo. El móvil ya puede abrir tus apps."
                        : "Listo. Para que funcione también con otra app abierta, activa «Salir siempre al encender la tele»."); });
    }

    static Bitmap dibujarQr(String texto) {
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
        boolean color = clave.equals("tema");
        View caja = marco(fila, nombre, imagen, elegida, color ? 120 : 100, color ? 68 : 56, v -> cambiarDiseno(clave, e -> e.putInt(clave, n)));
        if (elegida && clave.equals(getIntent().getStringExtra(ENFOCAR))) principal = caja;
    }

    /** Una imagen pequeña que se puede elegir, con su nombre debajo. */
    private View marco(LinearLayout fila, String nombre, Bitmap imagen, boolean elegida, int ancho, int alto, View.OnClickListener accion) {
        nombre = Idioma.t(nombre);
        LinearLayout todo = columna();
        FrameLayout caja = new FrameLayout(this);
        caja.setBackground(Estilo.caja(this, FILA));
        caja.setForeground(fondo(Color.TRANSPARENT, Color.TRANSPARENT, ACENTO));
        caja.setClipToOutline(true);
        caja.setFocusable(true);
        caja.setContentDescription(nombre + (elegida ? Idioma.t(", elegido") : ""));
        ImageView im = new ImageView(this);
        im.setImageBitmap(imagen);
        im.setScaleType(ImageView.ScaleType.CENTER_CROP);
        caja.addView(im, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        View borde = new View(this);
        GradientDrawable linea = Estilo.caja(this, Color.TRANSPARENT);
        linea.setStroke(dp(1), FOCO);
        borde.setBackground(linea);
        caja.addView(borde, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        caja.setOnClickListener(accion);
        todo.addView(caja, new LinearLayout.LayoutParams(-1, dp(alto)));
        TextView t = textoTal(elegida ? "✓ " + nombre : nombre, 14, elegida ? ACENTO : SUAVE, elegida);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setPadding(0, dp(6), 0, 0);
        todo.addView(t);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(ancho), -2);
        if (fila.getChildCount() > 0) p.setMarginStart(dp(12));
        fila.addView(todo, p);
        return caja;
    }

    private void acerca() {
        titulo("Acerca de", "Tele al Día " + BuildConfig.VERSION_NAME);
        principal = boton("Buscar una versión nueva", true, v -> {
            if (ocupado) { decir("Ya se está buscando.", SUAVE); return; }
            mostrar(ACTUALIZAR);
            principal.requestFocus();
            buscar(false);
        });
        boton("Qué hay de nuevo", false, v -> Novedades.mostrar(this));
        subtitulo("El Android de la tele");
        parrafo("Tienes Android " + Build.VERSION.RELEASE + ", con parche de seguridad " + parche() + ". Solo lo puede actualizar Xiaomi, porque va firmado con su clave. Si hay una versión nueva para tu modelo, saldrá en su buscador.");
        boton("Buscar en Xiaomi", false, v -> abrir(
                new Intent("android.settings.SYSTEM_UPDATE_SETTINGS"),
                new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
                new Intent(Settings.ACTION_SETTINGS)));
        boton("Abrir Ajustes", false, v -> abrir(new Intent(Settings.ACTION_SETTINGS)));
        parrafo("Compilación: " + Build.DISPLAY);
        subtitulo("Qué permisos usa");
        parrafo("Internet y estado de la red: para buscar y descargar actualizaciones.\nInstalar apps: para actualizar. Android te pide confirmar cada una.\nMostrar sobre otras aplicaciones: opcional, solo para que salga Mi pantalla al encender y para que el móvil abra apps. No dibuja nada encima de otras apps.\nUso de apps y ajustes protegidos: opcionales, solo si activas la limpieza. Sirven para ver cuánto ocupa cada app y para encender la depuración mientras limpias.");
        subtitulo("Privacidad");
        parrafo("Sin cuentas, anuncios ni estadísticas. Para saber si hay versiones nuevas, pregunta a GitHub y a F-Droid por las apps que no son de Google Play. A F-Droid le llega el nombre de cada una.\nSi pones el tiempo, Open-Meteo recibe las coordenadas aproximadas de la ciudad que elijas, no las de la tele. Lo que envías desde el móvil llega a la tele por tu wifi, sin salir a internet. El teclado no guarda lo que escribes.");
        final String[] fallos = Fallos.leer(this);
        subtitulo("Registro de fallos");
        parrafo(fallos.length == 0 ? "Ninguno. Si la app se cierra por un error, aquí quedará el motivo. No se envía a nadie."
                : "Si vuelve a pasar, haz una foto de esta lista. No se envía a nadie.");
        if (fallos.length > 0) boton("Ver los fallos (" + fallos.length + ")", false, v -> verFallos(fallos));
        subtitulo("Letra");
        parrafo("IBM Plex Sans Arabic, con licencia SIL Open Font 1.1.");
        subtitulo("Datos del tiempo");
        parrafo("Open-Meteo.com, con licencia CC BY 4.0.");
        subtitulo("Fuentes de las actualizaciones");
        boton("Añadir o quitar fuentes", false, v -> { mostrar(FUENTES); principal.requestFocus(); });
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
        if (sinPermisoDeInstalar()) return;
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

    // ---------- APK desde el móvil ----------

    private boolean sinPermisoDeInstalar() {
        if (getPackageManager().canRequestPackageInstalls()) return false;
        abrir(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())),
                new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES),
                new Intent(Settings.ACTION_SECURITY_SETTINGS));
        decir("Permite a «Tele al Día» instalar apps, vuelve aquí y repite.", ACENTO);
        return true;
    }

    private void recibirApk() {
        if (ocupado) { decir("Espera a que termine, o pulsa Parar.", SUAVE); return; }
        if (sinWifi() || sinPermisoDeInstalar()) return;
        final File apk = new File(getCacheDir(), "recibida.apk");
        final AlertDialog[] ventana = new AlertDialog[1];
        final AtomicBoolean llega = new AtomicBoolean();
        final Web web;
        try {
            web = new Web(8099, Web.clave(6), false, p -> {
                if (p.metodo.equals("GET")) return Web.pagina(this, "apk.html");
                if (p.largo * 2L + (100L << 20) > getCacheDir().getUsableSpace()) return Web.Respuesta.error("espacio");
                if (!llega.compareAndSet(false, true)) return Web.Respuesta.error("no");
                if (!p.guardar(apk, 1 << 30)) { apk.delete(); llega.set(false); return Web.Respuesta.error("no"); }
                enPantalla(() -> { if (ventana[0] != null) ventana[0].dismiss(); revisarRecibida(apk); });
                return Web.Respuesta.texto("bien");
            });
        } catch (IOException e) { decir("No se pudo preparar el envío. Prueba otra vez.", ROJO); return; }
        ventana[0] = ventanaQr("Instalar un APK desde el móvil", "1. Conecta el móvil al mismo wifi.\n2. Lee el código con la cámara.\n3. Elige el archivo APK y envíalo.\n\nInstala solo apps de quien te fíes.",
                web.direccion(), "Cerrar", null, web::cerrar);
    }

    /** Dice qué app es y si sirve; no se instala nada sin confirmarlo aquí y en la ventana de Android. */
    private void revisarRecibida(final File apk) {
        decir("Comprobando el archivo…", SUAVE);
        empezar();
        hilo.execute(() -> {
            final Hallazgo h = new Hallazgo();
            h.porFecha = true;   // se puede volver a instalar la misma versión
            final Verificador v = Verificador.revisar(this, apk, h);
            PackageInfo i = getPackageManager().getPackageArchiveInfo(apk.getPath(), 0);
            if (i != null && i.applicationInfo != null) {
                i.applicationInfo.sourceDir = i.applicationInfo.publicSourceDir = apk.getPath();
                h.nombre = String.valueOf(i.applicationInfo.loadLabel(getPackageManager()));
                h.versionNueva = i.versionName == null ? "?" : i.versionName;
            }
            enPantalla(() -> {
                terminar();
                decir("", SUAVE);
                if (v.resultado != Verificador.Resultado.VALE) {
                    apk.delete();
                    decir(v.resultado == Verificador.Resultado.YA_AL_DIA ? "Ya tienes una versión más nueva de esa app."
                            : v.motivo, v.resultado == Verificador.Resultado.YA_AL_DIA ? SUAVE : ROJO);
                    return;
                }
                TextView t = texto("Versión " + h.versionNueva + "\n" + v.paquete + "\n" + "Sirve para esta tele.", 16, TEXTO, false);
                t.setLineSpacing(0, 1.3f);
                t.setPadding(dp(24), dp(12), dp(24), 0);
                AlertDialog d = new Dialogo(this).setTitle("¿Instalar " + Idioma.literal(h.nombre) + "?").setView(t)
                        .setPositiveButton("Instalar", (x, n) -> instalarRecibida(h, apk, v)).setNegativeButton("Cancelar", null).create();
                d.show();
            });
        });
    }

    private void instalarRecibida(final Hallazgo h, final File apk, final Verificador v) {
        empezar();
        hilo.execute(() -> {
            final boolean bien = instalar(h, apk, v);
            apk.delete();
            enPantalla(() -> {
                terminar();
                if (bien) decir(Idioma.literal(h.nombre) + " instalada.", VERDE);
                else if (h.enSistema) decir("En la ventana de Android: pulsa Instalar y, al terminar, Abrir.", ACENTO);
                else decir(h.nota, ROJO);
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
                    decir("Descargando " + Idioma.literal(h.nombre) + ": " + Logica.tamano(hechos)
                            + (total > 0 ? " de " + Logica.tamano(total) : ""), SUAVE);
                    barra.setProgress(total > 0 ? (int) (hechos * 1000 / total) : 0);
                }));
                enPantalla(() -> decir("Comprobando que " + Idioma.literal(h.nombre) + " sirve para esta tele…", SUAVE));
                v = Verificador.revisar(this, apk, h);
                if (v.resultado != Verificador.Resultado.OTRO_PROCESADOR) break;
            }
            return v != null && instalar(h, apk, v);
        } catch (IOException | RuntimeException e) {
            h.nota = e instanceof Red.ErrorHttp ? "No se pudo descargar (" + e.getMessage() + ")"
                    : e.getMessage() == null ? "Algo falló al instalar" : e.getMessage();
            return false;
        } finally {
            apk.delete();
        }
    }

    /** Instala un archivo ya revisado. Va en el hilo de trabajo. */
    private boolean instalar(Hallazgo h, File apk, Verificador v) {
        try {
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
                if (h.marca != null && !firma && !Verificador.MSG_DANADO.equals(v.motivo)) fuentes.descartar(h.marca, v.motivo);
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
            enPantalla(() -> decir("Confirma la instalación de " + Idioma.literal(h.nombre) + " en la ventana de Android.", ACENTO));
            String error = Instalador.instalar(getApplicationContext(), apk, cancelar);
            if (error != null) { h.nota = error; return false; }
            h.paquete = v.paquete;
            h.versionActual = h.versionNueva;
            h.estado = Hallazgo.Estado.AL_DIA;
            h.nota = "Recién instalada";
            return true;
        } catch (IOException | RuntimeException e) {
            h.nota = e.getMessage() == null ? "Algo falló al instalar" : e.getMessage();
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
        if (seccion <= ACTUALIZAR) ((Button) principal).setText(Idioma.t(textoPrincipal()));
    }

    private void terminar() {
        ocupado = false;
        barra.setVisibility(View.INVISIBLE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (seccion <= ACTUALIZAR) ((Button) principal).setText(Idioma.t(textoPrincipal()));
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

    private static String parche() {
        String p = Build.VERSION.SECURITY_PATCH;
        try {
            LocalDate d = LocalDate.parse(p);
            long meses = ChronoUnit.MONTHS.between(d, LocalDate.now());
            String f = String.format("%02d/%d", d.getMonthValue(), d.getYear());
            return meses < 1 ? f : meses < 24 ? f + " (hace " + meses + (meses == 1 ? " mes)" : " meses)") : f + " (hace " + meses / 12 + " años)";
        } catch (RuntimeException e) { return TextUtils.isEmpty(p) ? "desconocido" : p; }
    }

    private void borrarDescargas() { new File(getCacheDir(), "descarga.apk").delete(); new File(getCacheDir(), "recibida.apk").delete(); }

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
        t[1].setText(Idioma.t(detalle));
        t[1].setVisibility(View.VISIBLE);
        t[2].setText(Idioma.t(derecha));
        t[2].setTextColor(color);
    }

    private void decir(String t, int color) { estado.setText(Idioma.t(t)); estado.setTextColor(color); }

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
        b.setText(Idioma.t(t));
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTextColor(fuerte ? FONDO : TEXTO);
        b.setTypeface(Estilo.letra(this, fuerte));
        b.setStateListAnimator(null);
        b.setPadding(dp(20), dp(6), dp(20), dp(6));
        b.setBackground(fuerte ? fondo(ACENTO, ACENTO, Color.WHITE) : fondo(FILA, FOCO, ACENTO));
        b.setOnClickListener(accion);
        contenido.addView(b, margen(-2, -2, 8));
        return b;
    }

    private TextView[] fila(final String nombre, String derecha, final String paquete, View.OnClickListener accion) {
        LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setFocusable(true);
        f.setPadding(dp(16), dp(7), dp(16), dp(7));
        f.setBackground(fondo(FILA, FOCO, ACENTO));
        f.setTag(nombre);
        f.setOnClickListener(v -> { ultimaFila = nombre; accion.onClick(v); });
        if (paquete != null) {
            final ImageView icono = new ImageView(this);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(34), dp(34));
            p.setMarginEnd(dp(14));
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
        r.setPaddingRelative(dp(16), 0, 0, 0);
        f.addView(r);
        contenido.addView(f, margen(-1, -2, 6));
        return new TextView[] {a, d, r};
    }

    private TextView texto(String t, int sp, int color, boolean negrita) { return textoTal(Idioma.t(t), sp, color, negrita); }

    /** Sin traducir. */
    private TextView textoTal(String t, int sp, int color, boolean negrita) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        if (negrita) v.setTypeface(Estilo.letra(this, true));
        return v;
    }

    /** Columna de la que el mando solo sale hacia la otra: el menú está a la izquierda, o a la derecha en árabe. */
    private LinearLayout zona(final boolean esMenu) {
        final int salida = esMenu != Idioma.derechaAIzquierda() ? View.FOCUS_RIGHT : View.FOCUS_LEFT;
        LinearLayout l = new LinearLayout(this) {
            @Override public View focusSearch(View actual, int direccion) {
                View v = super.focusSearch(actual, direccion);
                if (v != null && dentro(v)) return v;
                if (direccion != salida) return actual;
                return esMenu ? principal : menu.getChildAt(Math.min(seccion, ACERCA) + 1);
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
