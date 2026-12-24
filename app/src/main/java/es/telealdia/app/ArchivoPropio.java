package es.telealdia.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

/**
 * Entrega al instalador de Android la versión nueva de esta misma app. Así la ventana de instalación
 * es del sistema y sigue a la vista mientras Android cierra y cambia Tele al Día.
 */
public class ArchivoPropio extends ContentProvider {
    private static final String TIPO = "application/vnd.android.package-archive";

    static File archivo(Context c) { return new File(c.getCacheDir(), "propia.apk"); }

    static Intent instalar() {
        return new Intent(Intent.ACTION_VIEW)
                .setDataAndType(Uri.parse("content://" + BuildConfig.APPLICATION_ID + ".propia/TeleAlDia.apk"), TIPO)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String modo) throws FileNotFoundException {
        if (!"r".equals(modo)) throw new FileNotFoundException("Solo lectura");
        return ParcelFileDescriptor.open(archivo(getContext()), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri uri, String[] columnas, String donde, String[] valores, String orden) {
        MatrixCursor c = new MatrixCursor(new String[] {"_display_name", "_size"});
        c.addRow(new Object[] {"TeleAlDia.apk", archivo(getContext()).length()});
        return c;
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return TIPO; }
    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String donde, String[] valores) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String donde, String[] valores) { return 0; }
}
