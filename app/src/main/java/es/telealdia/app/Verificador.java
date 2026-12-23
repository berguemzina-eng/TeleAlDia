package es.telealdia.app;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Comprueba un APK ya descargado antes de ofrecerlo al instalador. */
final class Verificador {
    static final String MSG_FIRMA = "Firmada por otro autor: habría que desinstalar la actual primero";

    static final String MSG_DANADO = "El archivo descargado está dañado";

    enum Resultado { VALE, OTRO_PROCESADOR, YA_AL_DIA, RECHAZADA }

    Resultado resultado = Resultado.RECHAZADA;
    String motivo = "";
    String paquete;

    @SuppressWarnings("deprecation")
    static Verificador revisar(Context c, File apk, Hallazgo h) {
        Verificador v = new Verificador();
        PackageManager pm = c.getPackageManager();
        List<String> rutas = new ArrayList<>();
        try (ZipFile z = new ZipFile(apk)) {
            for (ZipEntry e : Collections.list(z.entries())) rutas.add(e.getName());
        } catch (IOException e) {
            v.motivo = MSG_DANADO;
            return v;
        }
        if (!Logica.abiCompatible(rutas, Build.SUPPORTED_ABIS)) {
            v.resultado = Resultado.OTRO_PROCESADOR;
            v.motivo = "Es para otro procesador, no para el de esta tele";
            return v;
        }
        PackageInfo nueva = pm.getPackageArchiveInfo(apk.getPath(), PackageManager.GET_SIGNATURES);
        if (nueva == null || (nueva.applicationInfo != null
                && nueva.applicationInfo.minSdkVersion > Build.VERSION.SDK_INT)) {
            v.motivo = "Necesita un Android más nuevo que el " + Build.VERSION.RELEASE;
            return v;
        }
        v.paquete = nueva.packageName;
        if (h.paquete != null && !h.paquete.equals(v.paquete)) {
            v.motivo = "El archivo es de otra app (" + v.paquete + ")";
            return v;
        }
        PackageInfo actual;
        try {
            actual = pm.getPackageInfo(v.paquete, PackageManager.GET_SIGNATURES);
        } catch (PackageManager.NameNotFoundException e) {
            v.resultado = Resultado.VALE;
            return v;
        }
        // Si Android no pudo leer la firma, decide el propio instalador del sistema.
        Signature[] a = actual.signatures, b = nueva.signatures;
        if (a != null && b != null && b.length > 0
                && !new HashSet<>(Arrays.asList(a)).equals(new HashSet<>(Arrays.asList(b)))) {
            v.motivo = MSG_FIRMA;
            return v;
        }
        long cn = Buscador.codigo(nueva), ca = Buscador.codigo(actual);
        if (cn < ca || (cn == ca && !h.porFecha)) {
            v.resultado = Resultado.YA_AL_DIA;
            return v;
        }
        v.resultado = Resultado.VALE;
        return v;
    }
}
