package es.telealdia.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Las apps que se pueden abrir, tal como las ve Mi pantalla. */
final class Apps {
    private Apps() {}

    static final class Ficha {
        String paquete, clase, nombre;
        Drawable imagen;
        boolean cartel, favorita, protegida;
        Intent abrir;
    }

    static List<String> lista(SharedPreferences prefs, String clave) {
        String t = prefs.getString(clave, "");
        return t.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(t.split(",")));
    }

    static void guardar(SharedPreferences prefs, String clave, List<String> l) {
        prefs.edit().putString(clave, TextUtils.join(",", l)).apply();
    }

    static List<Ficha> listar(Context c) { return listar(c, false); }

    static List<Ficha> listar(Context c, boolean ocultasTambien) {
        PackageManager pm = c.getPackageManager();
        SharedPreferences prefs = Escritorio.prefs(c);
        Set<String> vistas = ocultasTambien ? new HashSet<>() : new HashSet<>(Escritorio.ocultas(prefs));
        vistas.add(c.getPackageName());
        final List<String> favoritas = lista(prefs, "favoritas"), orden = lista(prefs, "orden");
        Set<String> protegidas = Pin.protegidas(c);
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
                f.favorita = favoritas.contains(f.paquete);
                f.protegida = protegidas.contains(f.paquete);
                lista.add(f);
                ronda.add(a.packageName);
            }
            vistas.addAll(ronda);
        }
        lista.sort((x, y) -> {
            if (x.favorita != y.favorita) return x.favorita ? -1 : 1;
            List<String> l = x.favorita ? favoritas : orden;
            int i = l.indexOf(x.paquete), j = l.indexOf(y.paquete);
            if (i != j) return i < 0 ? 1 : j < 0 ? -1 : i - j;
            return x.nombre.compareToIgnoreCase(y.nombre);
        });
        return lista;
    }

    static Ficha buscar(Context c, String paquete) {
        for (Ficha f : listar(c)) if (f.paquete.equals(paquete)) return f;
        return null;
    }

    /** En el modo niños, lo que no está en su lista también pide el PIN. */
    static boolean cerrada(Context c, Ficha f) {
        return f.protegida || Ninos.agotado(c) || (Ninos.activo(c) && !Ninos.apps(c).contains(f.paquete));
    }

    static boolean verRecientes(Context c) { return Escritorio.prefs(c).getBoolean("verRecientes", true); }

    /** Apunta la app como la última abierta. Lo de los niños no se mezcla con lo de los demás. */
    static void abierta(Context c, String paquete) {
        if (Ninos.activo(c) || !verRecientes(c)) return;
        List<String> l = lista(Escritorio.prefs(c), "recientes");
        l.remove(paquete);
        l.add(0, paquete);
        guardar(Escritorio.prefs(c), "recientes", l.subList(0, Math.min(6, l.size())));
    }

    static void ponerImagen(Context c, Ficha f) {
        PackageManager pm = c.getPackageManager();
        try {
            ActivityInfo a = pm.getActivityInfo(f.abrir.getComponent(), 0);
            f.imagen = a.loadBanner(pm);
            f.cartel = f.imagen != null;
            if (!f.cartel) f.imagen = a.loadIcon(pm);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) { /* se queda solo el nombre */ }
    }

    /** El cartel de la app en PNG, para el móvil. */
    static byte[] png(Context c, Ficha f) {
        ponerImagen(c, f);
        Bitmap b = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888);
        if (f.imagen != null) {
            if (f.cartel) f.imagen.setBounds(0, 0, 320, 180); else f.imagen.setBounds(105, 35, 215, 145);
            f.imagen.draw(new Canvas(b));
        }
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        return o.toByteArray();
    }
}
