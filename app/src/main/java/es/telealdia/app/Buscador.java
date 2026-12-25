package es.telealdia.app;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Recorre las apps instaladas y pregunta por su última versión. */
final class Buscador {
    interface Aviso { void texto(String t); }

    private static final String PLAY = "com.android.vending";
    private final PackageManager pm;
    private final Fuentes fuentes;

    Buscador(Context c, Fuentes f) { pm = c.getPackageManager(); fuentes = f; }

    @SuppressWarnings("deprecation")
    static long codigo(PackageInfo p) {
        return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
    }

    @SuppressWarnings("deprecation")
    private String instalador(String paquete) {
        try { return pm.getInstallerPackageName(paquete); } catch (IllegalArgumentException e) { return null; }
    }

    private Hallazgo deInstalada(PackageInfo p) {
        Hallazgo h = new Hallazgo();
        h.paquete = p.packageName;
        h.nombre = String.valueOf(pm.getApplicationLabel(p.applicationInfo));
        h.versionActual = p.versionName == null ? "?" : p.versionName;
        h.codigoActual = codigo(p);
        return h;
    }

    List<Hallazgo> buscar(AtomicBoolean cancelar, Aviso aviso) {
        List<Hallazgo> lista = new ArrayList<>();
        Map<String, String> repoDe = Fuentes.catalogo();
        Set<String> anadidos = new HashSet<>();
        Set<String> pendientes = fuentes.repos();
        for (String repo : fuentes.repos()) {
            String paquete = fuentes.paqueteDe(repo);
            if (paquete != null) { repoDe.put(paquete, repo); anadidos.add(paquete); }
        }
        for (PackageInfo p : pm.getInstalledPackages(0)) {
            if (cancelar.get()) return lista;
            if (p.applicationInfo == null || (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            Hallazgo h = deInstalada(p);
            aviso.texto("Comprobando " + Idioma.literal(h.nombre) + "…");
            String repo = repoDe.get(h.paquete);
            boolean dePlay = PLAY.equals(instalador(h.paquete));
            if (Camara.PAQUETE.equals(h.paquete) && !dePlay) {
                camara(h);
            } else if (repo != null && (!dePlay || anadidos.contains(h.paquete))) {
                pendientes.remove(repo);
                github(h, repo, p.lastUpdateTime);
            } else if (dePlay) {
                h.estado = Hallazgo.Estado.PLAY;
                h.nota = "La actualiza Google Play";
            } else {
                fdroid(h);
            }
            lista.add(h);
        }
        // Repositorios añadidos a mano cuya app todavía no está instalada.
        for (String repo : pendientes) {
            if (cancelar.get()) return lista;
            aviso.texto("Comprobando " + repo + "…");
            Hallazgo h = new Hallazgo();
            h.nombre = repo.substring(repo.indexOf('/') + 1);
            github(h, repo, 0);
            lista.add(h);
        }
        lista.sort((a, b) -> a.estado != b.estado
                ? a.estado.compareTo(b.estado) : a.nombre.compareToIgnoreCase(b.nombre));
        return lista;
    }

    private void github(Hallazgo h, String repo, long instaladaEl) {
        h.repo = repo;
        try {
            JSONObject r = new JSONObject(Red.texto("https://api.github.com/repos/" + repo + "/releases/latest"));
            JSONArray archivos = r.getJSONArray("assets");
            List<String> nombres = new ArrayList<>();
            for (int i = 0; i < archivos.length(); i++) nombres.add(archivos.getJSONObject(i).getString("name"));
            List<Integer> orden = Logica.ordenarApks(nombres, Build.SUPPORTED_ABIS);
            if (orden.isEmpty()) {
                h.estado = Hallazgo.Estado.NO_COMPATIBLE;
                h.nota = "El autor no publica un APK para el procesador de esta tele";
                return;
            }
            JSONObject mejor = archivos.getJSONObject(orden.get(0));
            for (int i = 0; i < Math.min(3, orden.size()); i++)
                h.enlaces.add(archivos.getJSONObject(orden.get(i)).getString("browser_download_url"));
            h.marca = "gh:" + mejor.getLong("id");
            String etiqueta = r.getString("tag_name");
            // Esta app publica siempre en la misma etiqueta: su número va en el título.
            if (BuildConfig.REPO.equals(repo) && Logica.numero(r.optString("name")) != null)
                etiqueta = Logica.numero(r.optString("name"));
            h.versionNueva = Logica.numero(etiqueta) != null ? etiqueta : "última publicada";
            if (h.versionActual == null) {
                h.estado = Hallazgo.Estado.NUEVA;
                h.nota = "Lista para instalar";
            } else {
                Integer c = Logica.comparar(h.versionActual, etiqueta);
                boolean hay;
                if (c == null) {
                    h.porFecha = true;
                    hay = Instant.parse(mejor.getString("updated_at")).toEpochMilli() > instaladaEl;
                } else hay = c < 0;
                h.estado = hay ? Hallazgo.Estado.ACTUALIZAR : Hallazgo.Estado.AL_DIA;
            }
            aplicarDescarte(h);
        } catch (Red.ErrorHttp e) {
            h.estado = Hallazgo.Estado.ERROR;
            h.nota = e.codigo == 404 ? "Repositorio privado o sin APK publicado en Releases"
                    : e.codigo == 403 || e.codigo == 429 ? "GitHub pide esperar; prueba dentro de una hora"
                    : "GitHub respondió con error " + e.codigo;
        } catch (IOException | JSONException | RuntimeException e) {
            h.estado = Hallazgo.Estado.ERROR;
            h.nota = Red.motivo(e);
        }
    }

    /** Mi Cámara se publica en su propia página, con un archivo que dice cuál es la última. */
    void camara(Hallazgo h) {
        try {
            JSONObject v = new JSONObject(Red.texto(Camara.VERSION + "version.json"));
            h.versionNueva = v.getString("nombre");
            h.enlaces.add(Camara.VERSION + v.getString("archivo"));
            h.marca = "camara:" + v.getLong("codigo");
            h.estado = h.versionActual == null ? Hallazgo.Estado.NUEVA
                    : v.getLong("codigo") > h.codigoActual ? Hallazgo.Estado.ACTUALIZAR : Hallazgo.Estado.AL_DIA;
            aplicarDescarte(h);
        } catch (IOException | JSONException | RuntimeException e) {
            h.estado = Hallazgo.Estado.ERROR;
            h.nota = Red.motivo(e);
        }
    }

    private void fdroid(Hallazgo h) {
        try {
            JSONObject r = new JSONObject(Red.texto("https://f-droid.org/api/v1/packages/" + h.paquete));
            long sugerida = r.getLong("suggestedVersionCode");
            JSONArray versiones = r.getJSONArray("packages");
            for (int i = 0; i < versiones.length(); i++)
                if (versiones.getJSONObject(i).getLong("versionCode") == sugerida)
                    h.versionNueva = versiones.getJSONObject(i).getString("versionName");
            if (sugerida <= h.codigoActual || h.versionNueva == null) {
                h.estado = Hallazgo.Estado.AL_DIA;
                return;
            }
            // La misma versión puede tener un APK por procesador, con códigos distintos.
            String base = "https://f-droid.org/repo/" + h.paquete + "_";
            h.enlaces.add(base + sugerida + ".apk");
            for (int i = 0; i < versiones.length() && h.enlaces.size() < 4; i++) {
                JSONObject v = versiones.getJSONObject(i);
                long codigo = v.getLong("versionCode");
                if (codigo != sugerida && codigo > h.codigoActual && h.versionNueva.equals(v.getString("versionName")))
                    h.enlaces.add(base + codigo + ".apk");
            }
            h.marca = "fd:" + h.paquete + ":" + sugerida;
            h.estado = Hallazgo.Estado.ACTUALIZAR;
            aplicarDescarte(h);
        } catch (Red.ErrorHttp e) {
            boolean noEsta = e.codigo == 404;
            h.estado = noEsta ? Hallazgo.Estado.SIN_FUENTE : Hallazgo.Estado.ERROR;
            h.nota = noEsta ? "Sin fuente conocida. Si está en GitHub, añádela en Acerca de > Fuentes"
                    : "F-Droid respondió con error " + e.codigo;
        } catch (IOException | JSONException | RuntimeException e) {
            h.estado = Hallazgo.Estado.ERROR;
            h.nota = Red.motivo(e);
        }
    }

    private void aplicarDescarte(Hallazgo h) {
        String motivo = h.marca == null ? null : fuentes.descarte(h.marca);
        if (motivo == null || !h.instalable()) return;
        h.estado = Hallazgo.Estado.NO_COMPATIBLE;
        h.nota = motivo;
    }
}
