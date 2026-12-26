package es.telealdia.app;

import android.Manifest;
import android.app.AppOpsManager;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Process;
import android.os.storage.StorageManager;
import android.provider.Settings;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Cuánto ocupa cada app y las órdenes para limpiarla. Las órdenes son fijas: lo único que cambia es el
 * nombre del paquete, que sale de las apps instaladas y nunca de fuera. Nada de esto se alcanza desde el móvil.
 */
final class Limpieza {
    private Limpieza() {}

    static final class App {
        String paquete, nombre;
        /** Vino con la tele: su copia de fábrica no se toca, así que siempre se puede recuperar. */
        boolean deLaTele, apagada, puestaAlDia;
        /** Bytes; el temporal también está dentro de los datos. Memoria y última vez, -1 si no se saben. */
        long programa, datos, temporal, memoria = -1, ultima = -1;

        long todo() { return programa + datos; }
    }

    /** Sin esto la tele deja de funcionar bien, o no habría forma de volver atrás. */
    private static final Set<String> INTOCABLES = new HashSet<>(Arrays.asList("com.android.vending", "com.google.android.gms",
            "com.android.settings", "com.android.tv.settings", "com.mediatek.wwtv.tvcenter", "com.mediatek.wwtv.mediaplayer",
            "com.android.packageinstaller", "com.google.android.packageinstaller", "com.android.permissioncontroller", "com.google.android.permissioncontroller",
            "com.android.systemui", "com.android.providers.settings", "com.android.bluetooth"));

    private static Adb consola;
    /** La depuración la encendió esta app: al salir de la limpieza, la apaga. */
    private static boolean encendidaAqui;

    // ---------- El enlace ----------

    private static KeyPair llave(Context c) throws IOException, GeneralSecurityException {
        File f = new File(c.getFilesDir(), "consola.llave");
        if (f.exists()) try {
            KeyFactory k = KeyFactory.getInstance("RSA");
            RSAPrivateCrtKey p = (RSAPrivateCrtKey) k.generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(f.toPath())));
            return new KeyPair(k.generatePublic(new RSAPublicKeySpec(p.getModulus(), p.getPublicExponent())), p);
        } catch (GeneralSecurityException | ClassCastException e) { /* se hace otra */ }
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        KeyPair p = g.generateKeyPair();
        Files.write(f.toPath(), p.getPrivate().getEncoded());
        return p;
    }

    private static android.content.SharedPreferences prefs(Context c) { return c.getSharedPreferences("limpieza", Context.MODE_PRIVATE); }

    private static boolean puedeEncender(Context c) {
        return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED;
    }

    /** Alguien la aceptó alguna vez: ya no hay que volver a preguntar. */
    static boolean activada(Context c) { return puedeEncender(c); }

    static boolean depuracion(Context c) { return Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1; }

    /** Se conecta si puede. Con «pedir», la tele pregunta en pantalla. No llamar desde el hilo principal. */
    static synchronized void enlazar(Context c, boolean pedir) throws IOException {
        if (consola != null) try { consola.orden("true", 5); return; } catch (IOException e) { soltar(); }
        if (!depuracion(c) && puedeEncender(c)) {
            Settings.Global.putInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 1);
            encendidaAqui = true;
        }
        if (!depuracion(c)) throw new IOException("Depuración apagada");
        KeyPair k;
        try { k = llave(c); } catch (GeneralSecurityException e) { throw new IOException(e); }
        for (int vez = 0; ; vez++) try {
            consola = Adb.abrir("127.0.0.1", 5555, k, pedir, 60000);
            break;
        } catch (Adb.SinPermiso e) { throw e; }
        catch (IOException e) {
            if (BuildConfig.DEMO) android.util.Log.i("TeleAlDia", "Consola, intento " + vez + ": " + e);
            // Recién encendida tarda unos segundos en contestar.
            if (vez >= (encendidaAqui ? 10 : 1)) {
                // Hay teles que solo abren el puerto si la enciende una persona: en esas, no se vuelve a apagar.
                if (encendidaAqui) prefs(c).edit().putBoolean("dejar", true).apply();
                throw e;
            }
            try { Thread.sleep(800); } catch (InterruptedException i) { Thread.currentThread().interrupt(); throw e; }
        }
        // Con estos dos permisos ya no hay que volver a Ajustes: ver tamaños y encender la depuración solo al limpiar.
        if (!puedeEncender(c)) consola.orden("pm grant " + c.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS", 15);
        if (!puedeMedir(c)) consola.orden("appops set " + c.getPackageName() + " GET_USAGE_STATS allow", 15);
        if (puedeEncender(c)) encendidaAqui = !prefs(c).getBoolean("dejar", false);
    }

    static synchronized boolean enlazada() { return consola != null; }

    /** Al salir: cierra la conexión y apaga la depuración, que encendida es una puerta más en el wifi. */
    static synchronized void soltar(Context c) {
        soltar();
        if (!encendidaAqui || !puedeEncender(c)) return;
        encendidaAqui = false;
        if (prefs(c).getBoolean("dejar", false)) return;
        // La tele de prueba se maneja por aquí mismo: apagarla la dejaría sin mando.
        if (BuildConfig.DEMO && Settings.Global.getInt(c.getContentResolver(), "telealdia_apagar", 0) == 0) return;
        Settings.Global.putInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0);
    }

    private static void soltar() {
        if (consola != null) consola.close();
        consola = null;
    }

    private static synchronized String orden(String que, int segundos) throws IOException {
        if (consola == null) throw new IOException("Sin enlace");
        try { return consola.orden(que, segundos).trim(); }
        catch (IOException e) { soltar(); throw e; }
    }

    private static String de(App a) throws IOException {
        if (!a.paquete.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) throw new IOException("Nombre raro");
        return a.paquete;
    }

    // ---------- Órdenes ----------

    static boolean desinstalar(App a) throws IOException {
        if (!a.deLaTele) return orden("pm uninstall " + de(a), 60).contains("Success");
        // Primero sus actualizaciones, que son lo que ocupa sitio; después se quita la de fábrica, que queda guardada en el sistema.
        if (a.puestaAlDia) orden("pm uninstall " + de(a), 60);
        return orden("pm uninstall --user 0 " + de(a), 60).contains("Success");
    }

    static boolean recuperar(App a) throws IOException {
        if (!orden("cmd package install-existing --user 0 " + de(a), 60).contains("installed for user")) return false;
        orden("pm enable " + de(a), 30);
        return true;
    }

    static boolean borrarDatos(App a) throws IOException { return orden("pm clear " + de(a), 60).contains("Success"); }

    static void cerrar(App a) throws IOException { orden("am force-stop " + de(a), 20); }

    static boolean apagar(App a, boolean si) throws IOException {
        return orden(si ? "pm disable-user --user 0 " + de(a) : "pm enable " + de(a), 30).contains("new state: " + (si ? "disabled-user" : "enabled"));
    }

    /** Pide más sitio del que cabe: Android borra todos los archivos temporales para intentarlo, y nada más. */
    static void borrarTemporales() throws IOException { orden("pm trim-caches 999999999999", 120); }

    static void cerrarSegundoPlano() throws IOException { orden("am kill-all", 30); }

    static float animaciones(Context c) { return Settings.Global.getFloat(c.getContentResolver(), Settings.Global.WINDOW_ANIMATION_SCALE, 1f); }

    static boolean animar(Context c, float cuanto) {
        if (!puedeEncender(c)) return false;
        for (String k : new String[] {Settings.Global.WINDOW_ANIMATION_SCALE, Settings.Global.TRANSITION_ANIMATION_SCALE, Settings.Global.ANIMATOR_DURATION_SCALE})
            Settings.Global.putFloat(c.getContentResolver(), k, cuanto);
        return true;
    }

    // ---------- Medir ----------

    @SuppressWarnings("deprecation")
    static boolean puedeMedir(Context c) {
        return c.getSystemService(AppOpsManager.class).checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    /** Las que has instalado y las de la tele que se pueden abrir. */
    static List<App> medir(Context c) {
        PackageManager pm = c.getPackageManager();
        Set<String> abribles = new HashSet<>(), fuera = new HashSet<>();
        for (String k : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER})
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(k), PackageManager.MATCH_DISABLED_COMPONENTS)) abribles.add(r.activityInfo.packageName);
        // Las pantallas de inicio tienen su propio botón en Mi pantalla.
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DISABLED_COMPONENTS)) fuera.add(r.activityInfo.packageName);
        // Sin teclado no se podría escribir ni para arreglarlo.
        for (android.view.inputmethod.InputMethodInfo i : c.getSystemService(android.view.inputmethod.InputMethodManager.class).getInputMethodList()) fuera.add(i.getPackageName());
        // Las que llevan el HDMI y las demás entradas.
        android.media.tv.TvInputManager tv = c.getSystemService(android.media.tv.TvInputManager.class);
        if (tv != null) for (android.media.tv.TvInputInfo i : tv.getTvInputList()) if (i.isPassthroughInput()) fuera.add(i.getServiceInfo().packageName);
        boolean mide = puedeMedir(c);
        Map<String, UsageStats> usos = new HashMap<>();
        long ahora = System.currentTimeMillis();
        if (mide) usos = c.getSystemService(UsageStatsManager.class).queryAndAggregateUsageStats(ahora - 365L * 86_400_000, ahora);
        Map<String, Long> memoria = Collections.emptyMap();
        if (enlazada()) try { memoria = leerMemoria(orden("dumpsys -t 40 meminfo -c", 50)); } catch (IOException e) { /* se queda sin ese dato */ }
        List<App> l = new ArrayList<>();
        for (ApplicationInfo i : pm.getInstalledApplications(0)) {
            App a = new App();
            a.paquete = i.packageName;
            a.deLaTele = (i.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            a.puestaAlDia = (i.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
            a.apagada = !i.enabled;
            if (a.paquete.equals(c.getPackageName()) || INTOCABLES.contains(a.paquete) || fuera.contains(a.paquete)) continue;
            if (a.deLaTele && !abribles.contains(a.paquete)) continue;
            a.nombre = String.valueOf(pm.getApplicationLabel(i));
            a.programa = peso(i);
            if (mide) try {
                StorageStats s = c.getSystemService(StorageStatsManager.class).queryStatsForPackage(StorageManager.UUID_DEFAULT, a.paquete, Process.myUserHandle());
                a.programa = s.getAppBytes();
                a.datos = s.getDataBytes();
                a.temporal = s.getCacheBytes();
            } catch (IOException | PackageManager.NameNotFoundException | RuntimeException e) { /* queda lo que pesa el programa */ }
            Long m = memoria.get(a.paquete);
            if (enlazada() && !memoria.isEmpty()) a.memoria = m == null ? 0 : m;
            UsageStats u = usos.get(a.paquete);
            if (mide) a.ultima = u == null || u.getLastTimeUsed() < 86_400_000L ? 0 : u.getLastTimeUsed();
            l.add(a);
        }
        return l;
    }

    /** Las de la tele que se han borrado: el sistema las sigue conociendo, y de ahí se recuperan. */
    static List<App> borradas(Context c) {
        PackageManager pm = c.getPackageManager();
        List<App> l = new ArrayList<>();
        for (ApplicationInfo i : pm.getInstalledApplications(PackageManager.MATCH_UNINSTALLED_PACKAGES)) {
            if ((i.flags & ApplicationInfo.FLAG_SYSTEM) == 0 || (i.flags & ApplicationInfo.FLAG_INSTALLED) != 0) continue;
            App a = new App();
            a.paquete = i.packageName;
            a.deLaTele = true;
            a.nombre = String.valueOf(pm.getApplicationLabel(i));
            l.add(a);
        }
        l.sort((a, b) -> a.nombre.compareToIgnoreCase(b.nombre));
        return l;
    }

    static long peso(ApplicationInfo a) {
        long t = a.sourceDir == null ? 0 : new File(a.sourceDir).length();
        if (a.splitSourceDirs != null) for (String s : a.splitSourceDirs) t += new File(s).length();
        return t;
    }

    /** De «proc,cached,com.app:servicio,1234,56789,…» saca los bytes de cada app, sumando sus procesos. */
    static Map<String, Long> leerMemoria(String t) {
        Map<String, Long> r = new HashMap<>();
        for (String linea : t.split("\n")) {
            String[] p = linea.trim().split(",");
            if (p.length < 5 || !p[0].equals("proc")) continue;
            try { r.merge(p[2].split(":")[0], Long.parseLong(p[4]) << 10, Long::sum); }
            catch (NumberFormatException e) { /* línea rara */ }
        }
        return r;
    }

    /** 0, lo que más ocupa; 1, lo que más memoria usa; 2, lo que hace más que no se abre. */
    static void ordenar(List<App> l, int como) {
        l.sort((a, b) -> {
            int r = como == 1 ? Long.compare(b.memoria, a.memoria) : como == 2 ? Long.compare(a.ultima, b.ultima) : 0;
            if (r == 0) r = Long.compare(b.todo(), a.todo());
            return r != 0 ? r : a.nombre.compareToIgnoreCase(b.nombre);
        });
    }
}
