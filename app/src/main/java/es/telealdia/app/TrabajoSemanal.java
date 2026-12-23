package es.telealdia.app;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** Busca sola una vez por semana. Solo busca: nunca descarga ni instala sin que lo pidas. */
public class TrabajoSemanal extends JobService {
    private static final int ID = 7;
    private final AtomicBoolean cancelar = new AtomicBoolean();

    static void programar(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js.getPendingJob(ID) != null) return;
        js.schedule(new JobInfo.Builder(ID, new ComponentName(c, TrabajoSemanal.class))
                .setPeriodic(Historial.SEMANA)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build());
    }

    @Override public boolean onStartJob(final JobParameters p) {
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
