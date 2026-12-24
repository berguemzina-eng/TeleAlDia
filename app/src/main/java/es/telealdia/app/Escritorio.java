package es.telealdia.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.os.Bundle;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Pantalla de inicio ligera: tus apps, la hora y nada más. */
public class Escritorio extends Activity {
    private static final int COLUMNAS = 5;

    private static final class Ficha {
        String paquete, clase, nombre;
        Drawable imagen;
        boolean cartel;
        Intent abrir;
    }

    private final ExecutorService hilo = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private LinearLayout rejilla;
    private ScrollView desplaza;
    private TextView avisos;
    private String pintado = "";
    private int diseno;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("escritorio", Context.MODE_PRIVATE); }

    static Set<String> ocultas(SharedPreferences p) { return new TreeSet<>(p.getStringSet("ocultas", new TreeSet<>())); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Estilo.cargar(this);
        diseno = Estilo.marca(this);
        prefs = prefs(this);
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackground(new BitmapDrawable(getResources(),
                Fondos.crear(Estilo.fondoElegido(this), Estilo.COLORES[Estilo.tema(this)], 960, 540)));
        raiz.setClipChildren(false);

        LinearLayout cabecera = new LinearLayout(this);
        cabecera.setGravity(Gravity.CENTER_VERTICAL);
        cabecera.setPadding(dp(48), dp(27), dp(48), dp(6));
        cabecera.addView(reloj("HH:mm", 34, Estilo.TEXTO));
        TextClock fecha = reloj("EEEE, d 'de' MMMM", 16, Estilo.SUAVE);
        fecha.setPadding(dp(16), 0, 0, 0);
        cabecera.addView(fecha, new LinearLayout.LayoutParams(0, -2, 1));
        avisos = ficha("Tele al Día", v -> startActivity(new Intent(this, MainActivity.class)
                .putExtra(MainActivity.SECCION, MainActivity.ACTUALIZAR)));
        cabecera.addView(avisos);
        final List<TvInputInfo> entradas = entradas();
        if (!entradas.isEmpty()) {
            LinearLayout.LayoutParams e = new LinearLayout.LayoutParams(-2, -2);
            e.leftMargin = dp(12);
            cabecera.addView(ficha("Entradas", v -> elegirEntrada(entradas)), e);
        }
        TextView ajustes = ficha("Ajustes", v -> abrir(new Intent(Settings.ACTION_SETTINGS)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.leftMargin = dp(12);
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
    }

    @Override protected void onResume() {
        super.onResume();
        // Como pantalla de inicio se abre al encender la tele: así la búsqueda diaria nunca se pierde.
        TrabajoDiario.programar(this);
        if (diseno != Estilo.marca(this)) { recreate(); return; }
        cargar();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        desplaza.smoothScrollTo(0, 0);
        enfocarPrimera();
    }

    @Override protected void onDestroy() {
        hilo.shutdown();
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
            final List<Ficha> apps = listar();
            StringBuilder s = new StringBuilder();
            for (Ficha f : apps) s.append(f.paquete).append('/').append(f.clase).append('|');
            final String clave = s.toString();
            final boolean cambia = !clave.equals(pintado);
            if (cambia) for (Ficha f : apps) ponerImagen(f);
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                avisos.setText(nuevas == 0 ? "Tele al Día" : nuevas == 1 ? "1 actualización" : nuevas + " actualizaciones");
                avisos.setTextColor(nuevas == 0 ? Estilo.TEXTO : Estilo.ACENTO);
                if (cambia) { pintado = clave; pintar(apps); }
            });
        });
    }

    private List<Ficha> listar() {
        PackageManager pm = getPackageManager();
        Set<String> vistas = new HashSet<>(ocultas(prefs));
        vistas.add(getPackageName());
        List<Ficha> lista = new ArrayList<>();
        // Primero las hechas para tele; después, las de móvil que hayas instalado tú.
        for (String categoria : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Set<String> ronda = new HashSet<>();
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(categoria), 0)) {
                ActivityInfo a = r.activityInfo;
                if (vistas.contains(a.packageName)) continue;
                boolean sistema = (a.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                if (sistema && categoria.equals(Intent.CATEGORY_LAUNCHER)) continue;
                Ficha f = new Ficha();
                f.paquete = a.packageName;
                f.clase = a.name;
                f.nombre = String.valueOf(r.loadLabel(pm));
                f.abrir = new Intent(Intent.ACTION_MAIN).addCategory(categoria).setClassName(a.packageName, a.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                lista.add(f);
                ronda.add(a.packageName);
            }
            vistas.addAll(ronda);
        }
        final List<String> orden = orden();
        lista.sort((x, y) -> {
            int i = orden.indexOf(x.paquete), j = orden.indexOf(y.paquete);
            if (i != j) return i < 0 ? 1 : j < 0 ? -1 : i - j;
            return x.nombre.compareToIgnoreCase(y.nombre);
        });
        return lista;
    }

    private void ponerImagen(Ficha f) {
        PackageManager pm = getPackageManager();
        try {
            ActivityInfo a = pm.getActivityInfo(f.abrir.getComponent(), 0);
            f.imagen = a.loadBanner(pm);
            f.cartel = f.imagen != null;
            if (!f.cartel) f.imagen = a.loadIcon(pm);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) { /* se queda solo el nombre */ }
    }

    private List<String> orden() {
        String t = prefs.getString("orden", "");
        return t.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(t.split(",")));
    }

    private void opciones(final Ficha f) {
        new AlertDialog.Builder(this).setTitle(f.nombre)
                .setItems(new String[] {"Mover al principio", "Ocultar", "Información y desinstalar"}, (d, n) -> {
                    if (n == 0) {
                        List<String> o = orden();
                        o.remove(f.paquete);
                        o.add(0, f.paquete);
                        prefs.edit().putString("orden", TextUtils.join(",", o)).apply();
                        cargar();
                    } else if (n == 1) {
                        Set<String> s = ocultas(prefs);
                        s.add(f.paquete);
                        prefs.edit().putStringSet("ocultas", s).apply();
                        Toast.makeText(this, "Para recuperarla: Tele al Día, Mi pantalla", Toast.LENGTH_LONG).show();
                        cargar();
                    } else abrir(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + f.paquete)));
                }).show();
    }

    private void abrir(Intent i) {
        try { startActivity(i); }
        catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "No se puede abrir", Toast.LENGTH_SHORT).show();
        }
    }

    // ---------- HDMI y antena ----------

    private List<TvInputInfo> entradas() {
        List<TvInputInfo> lista = new ArrayList<>();
        try {
            TvInputManager m = (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
            if (m != null) for (TvInputInfo i : m.getTvInputList())
                if (i.getParentId() == null && !i.isHidden(this)) lista.add(i);
        } catch (RuntimeException e) { /* esta tele no deja consultarlas */ }
        return lista;
    }

    private void elegirEntrada(final List<TvInputInfo> entradas) {
        String[] nombres = new String[entradas.size()];
        for (int k = 0; k < nombres.length; k++) nombres[k] = String.valueOf(entradas.get(k).loadLabel(this));
        new AlertDialog.Builder(this).setTitle("Entradas").setItems(nombres, (d, n) -> {
            TvInputInfo i = entradas.get(n);
            abrir(new Intent(Intent.ACTION_VIEW, i.isPassthroughInput()
                    ? TvContract.buildChannelUriForPassthroughInput(i.getId()) : TvContract.Channels.CONTENT_URI));
        }).show();
    }

    // ---------- Dibujo ----------

    private void pintar(List<Ficha> apps) {
        rejilla.removeAllViews();
        LinearLayout fila = null;
        for (int i = 0; i < apps.size(); i++) {
            if (i % COLUMNAS == 0) {
                fila = new LinearLayout(this);
                fila.setClipChildren(false);
                fila.setClipToPadding(false);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
                p.bottomMargin = dp(14);
                rejilla.addView(fila, p);
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(160), -2);
            if (i % COLUMNAS > 0) p.leftMargin = dp(16);
            fila.addView(cartel(apps.get(i)), p);
        }
        enfocarPrimera();
    }

    private void enfocarPrimera() {
        if (rejilla.getChildCount() > 0) ((LinearLayout) ((LinearLayout) rejilla.getChildAt(0)).getChildAt(0)).getChildAt(0).requestFocus();
        else avisos.requestFocus();
    }

    private View cartel(final Ficha f) {
        LinearLayout todo = new LinearLayout(this);
        todo.setOrientation(LinearLayout.VERTICAL);
        todo.setClipChildren(false);
        final FrameLayout caja = new FrameLayout(this);
        caja.setBackground(Estilo.fondo(this, Estilo.FILA, Estilo.FOCO, Estilo.ACENTO));
        caja.setForeground(Estilo.fondo(this, Color.TRANSPARENT, Color.TRANSPARENT, Estilo.ACENTO));
        caja.setClipToOutline(true);
        caja.setFocusable(true);
        caja.setContentDescription(f.nombre);
        if (f.imagen != null) {
            ImageView im = new ImageView(this);
            im.setImageDrawable(f.imagen);
            im.setScaleType(f.cartel ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
            int lado = f.cartel ? -1 : dp(52);
            caja.addView(im, new FrameLayout.LayoutParams(lado, lado, Gravity.CENTER));
        }
        final TextView nombre = new TextView(this);
        nombre.setText(f.nombre);
        nombre.setTextSize(13);
        nombre.setTextColor(Estilo.SUAVE);
        nombre.setSingleLine(true);
        nombre.setEllipsize(TextUtils.TruncateAt.END);
        nombre.setGravity(Gravity.CENTER_HORIZONTAL);
        nombre.setPadding(0, dp(7), 0, 0);
        caja.setOnFocusChangeListener((v, si) -> {
            float t = si ? 1.06f : 1f;
            v.animate().scaleX(t).scaleY(t).setDuration(110).start();
            nombre.setTextColor(si ? Estilo.TEXTO : Estilo.SUAVE);
        });
        caja.setOnClickListener(v -> abrir(f.abrir));
        caja.setOnLongClickListener(v -> { opciones(f); return true; });
        todo.addView(caja, new LinearLayout.LayoutParams(-1, dp(90)));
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
        t.setText(texto);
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
