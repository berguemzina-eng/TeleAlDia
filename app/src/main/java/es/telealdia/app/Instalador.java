package es.telealdia.app;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Entrega el APK al instalador de Android y espera la respuesta. */
final class Instalador {
    private Instalador() {}

    static final String SESION = "sesion";
    private static volatile int activa = -1;
    private static final LinkedBlockingQueue<String> RESPUESTA = new LinkedBlockingQueue<>();

    /** La llama el receptor. Texto vacío: instalada. */
    static void responder(int sesion, String error) {
        if (sesion == activa) RESPUESTA.offer(error);
    }

    /** Devuelve null si se instaló, o el motivo del fallo. No llamar desde el hilo principal. */
    static String instalar(Context c, File apk, AtomicBoolean cancelar) throws IOException, InterruptedException {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setSize(apk.length());
        int id = pi.createSession(params);
        RESPUESTA.clear();
        activa = id;
        boolean entregada = false;
        try {
            try (PackageInstaller.Session s = pi.openSession(id)) {
                try (InputStream in = new FileInputStream(apk);
                     OutputStream out = s.openWrite("base.apk", 0, apk.length())) {
                    byte[] b = new byte[65536];
                    int n;
                    while ((n = in.read(b)) > 0) out.write(b, 0, n);
                    s.fsync(out);
                }
                Intent i = new Intent(c, ReceptorInstalacion.class).putExtra(SESION, id);
                int f = PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                s.commit(PendingIntent.getBroadcast(c, id, i, f).getIntentSender());
                entregada = true;
            }
            for (int seg = 0; seg < 600 && !cancelar.get(); seg++) {
                String r = RESPUESTA.poll(1, TimeUnit.SECONDS);
                if (r != null) return r.isEmpty() ? null : r;
            }
            abandonar(pi, id);
            return cancelar.get() ? "Cancelado" : "El instalador no respondió";
        } finally {
            if (!entregada) abandonar(pi, id);
            activa = -1;
        }
    }

    private static void abandonar(PackageInstaller pi, int id) {
        try { pi.abandonSession(id); } catch (RuntimeException ignorada) { /* ya estaba cerrada */ }
    }
}
