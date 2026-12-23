package es.telealdia.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

public class ReceptorInstalacion extends BroadcastReceiver {
    @SuppressWarnings("deprecation")
    @Override public void onReceive(Context c, Intent i) {
        int estado = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        int sesion = i.getIntExtra(Instalador.SESION, -1);
        if (estado == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmar = i.getParcelableExtra(Intent.EXTRA_INTENT);
            try {
                if (confirmar != null) { c.startActivity(confirmar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
            } catch (RuntimeException e) { /* se informa abajo */ }
            Instalador.responder(sesion, "La tele no dejó abrir el instalador");
            return;
        }
        Instalador.responder(sesion, mensaje(estado));
    }

    private static String mensaje(int estado) {
        switch (estado) {
            case PackageInstaller.STATUS_SUCCESS: return "";
            case PackageInstaller.STATUS_FAILURE_ABORTED: return "Cancelada en el instalador";
            case PackageInstaller.STATUS_FAILURE_BLOCKED: return "La tele bloqueó la instalación";
            case PackageInstaller.STATUS_FAILURE_CONFLICT: return Verificador.MSG_FIRMA;
            case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE: return "No es compatible con esta tele";
            case PackageInstaller.STATUS_FAILURE_STORAGE: return "Falta espacio en la tele";
            case PackageInstaller.STATUS_FAILURE_INVALID: return "El archivo no es válido";
            default: return "No se pudo instalar";
        }
    }
}
