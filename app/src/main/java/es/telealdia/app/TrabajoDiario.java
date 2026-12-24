package es.telealdia.app;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** Busca sola una vez al día. Solo busca: nunca descarga ni instala sin que lo pidas. */
public class TrabajoDiario extends JobService {
    private static final int ID = 7;
    private final AtomicBoolean cancelar = new AtomicBoolean();

    static void programar(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        ComponentName yo = new ComponentName(c, TrabajoDiario.class);
        JobInfo puesto = js.getPendingJob(ID);
        if (puesto != null && puesto.getIntervalMillis() == Historial.DIA && yo.equals(puesto.getService())) return;
        js.schedule(new JobInfo.Builder(ID, yo)
                .setPeriodic(Historial.DIA)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build());
    }

    @Override public boolean onStartJob(final JobParameters p) {
        // Al encender la tele se programa otra vez: si ya buscó hace poco, no hace falta repetir.
        if (!new Historial(this).caducado()) return false;
        new Thread(() -> {
            boolean bien = false;
            try {
                long inicio = System.currentTimeMillis();
                List<Hallazgo> r = new Buscador(this, new Fuentes(this)).buscar(cancelar, t -> { });
                bien = !cancelar.get() && Historial.util(r);
                if (bien) new Historial(this).guardar(r, inicio);
            } finally {
                if (!cancelar.get()) jobFinished(p, !bien);
            }
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) {
        cancelar.set(true);
        return true;
    }
}
