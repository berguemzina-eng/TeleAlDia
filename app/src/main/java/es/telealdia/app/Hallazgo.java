package es.telealdia.app;

import java.util.ArrayList;
import java.util.List;

/** Una app y lo que se sabe de su actualización. */
final class Hallazgo {
    enum Estado { ACTUALIZAR, NUEVA, AL_DIA, PLAY, SIN_FUENTE, OTRA_FIRMA, NO_COMPATIBLE, ERROR }

    String nombre;
    String paquete;          // null si aún no se sabe (repositorio recién añadido)
    String versionActual;    // null si no está instalada
    long codigoActual;
    String versionNueva;
    String repo;             // solo si viene de GitHub
    boolean porFecha;        // detectada por fecha, no por número de versión
    final List<String> enlaces = new ArrayList<>();
    String marca;            // identifica esta descarga concreta
    Estado estado = Estado.SIN_FUENTE;
    String nota = "";
    boolean enSistema;       // la está instalando la ventana de Android, no esta app

    boolean instalable() {
        return (estado == Estado.ACTUALIZAR || estado == Estado.NUEVA) && !enlaces.isEmpty();
    }
}
