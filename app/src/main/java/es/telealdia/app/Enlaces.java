package es.telealdia.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Canales y páginas que se abren con un botón de Mi pantalla o desde el móvil. */
final class Enlaces {
    private Enlaces() {}

    static final int MAXIMO = 12;
    private static final String YOUTUBE = "com.google.android.youtube.tv";

    static final class Enlace {
        final String nombre, url;
        Enlace(String nombre, String url) { this.nombre = nombre; this.url = url; }
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("enlaces", Context.MODE_PRIVATE); }

    static synchronized List<Enlace> lista(Context c) {
        List<Enlace> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("lista", "[]"));
            for (int i = 0; i < a.length() && l.size() < MAXIMO; i++) {
                JSONObject o = a.getJSONObject(i);
                String u = limpiar(o.getString("u"));
                if (u != null) l.add(new Enlace(o.getString("n"), u));
            }
        } catch (JSONException e) { /* se empieza de cero */ }
        return l;
    }

    private static void guardar(Context c, List<Enlace> l) {
        JSONArray a = new JSONArray();
        try { for (Enlace e : l) a.put(new JSONObject().put("n", e.nombre).put("u", e.url)); }
        catch (JSONException e) { return; }
        prefs(c).edit().putString("lista", a.toString()).apply();
    }

    static synchronized boolean anadir(Context c, String nombre, String url) {
        List<Enlace> l = lista(c);
        l.removeIf(e -> e.url.equals(url));
        if (l.size() >= MAXIMO) return false;
        nombre = nombre == null ? "" : nombre.trim();
        if (nombre.isEmpty()) nombre = Uri.parse(url).getHost().replaceFirst("^(www|m)\\.", "");
        l.add(new Enlace(nombre.substring(0, Math.min(40, nombre.length())), url));
        guardar(c, l);
        return true;
    }

    static synchronized void quitar(Context c, String url) {
        List<Enlace> l = lista(c);
        l.removeIf(e -> e.url.equals(url));
        guardar(c, l);
    }

    /** Deja un enlace https válido, o null. Acepta el texto que comparten las apps, con el enlace dentro. */
    static String limpiar(String t) {
        if (t == null) return null;
        t = t.trim();
        int i = t.toLowerCase(Locale.ROOT).indexOf("http");
        if (i > 0) t = t.substring(i);
        t = t.split("\\s")[0];
        if (t.regionMatches(true, 0, "http://", 0, 7)) t = "https://" + t.substring(7);
        else if (!t.regionMatches(true, 0, "https://", 0, 8)) {
            if (t.contains("://")) return null;
            t = "https://" + t;
        }
        try {
            URI u = new URI(t);
            String h = u.getHost();
            return h == null || !h.contains(".") || u.getUserInfo() != null || t.length() > 1500 ? null : t;
        } catch (URISyntaxException e) { return null; }
    }

    /** La app que lo abrirá, o null si se abre en la página sencilla de Tele al Día. */
    static String app(Context c, String url) {
        PackageManager pm = c.getPackageManager();
        String h = String.valueOf(Uri.parse(url).getHost()).toLowerCase(Locale.ROOT);
        if (h.equals("youtu.be") || h.equals("youtube.com") || h.endsWith(".youtube.com")) {
            if (pm.resolveActivity(ver(url).setPackage(YOUTUBE), 0) != null) return YOUTUBE;
        }
        ResolveInfo r = pm.resolveActivity(ver(url), PackageManager.MATCH_DEFAULT_ONLY);
        String p = r == null ? "" : r.activityInfo.packageName;
        // La tele trae una app vacía que solo dice «no se puede abrir».
        return p.isEmpty() || p.contains("stub") || p.equals(c.getPackageName()) ? null : p.equals("android") ? "" : p;
    }

    private static Intent ver(String url) {
        return new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE);
    }

    static Intent abrir(Context c, String url) {
        String p = app(c, url);
        Intent i = p == null ? new Intent(c, Navegador.class).setData(Uri.parse(url)) : ver(url);
        if (YOUTUBE.equals(p)) i.setPackage(p);
        return i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /** ¿Hace falta el PIN para abrirlo? Un enlace de YouTube no debe saltarse el PIN de YouTube. */
    static boolean protegido(Context c, String url) {
        if (Ninos.activo(c)) return true;
        String p = app(c, url);
        return p != null && Pin.protegidas(c).contains(p);
    }
}
