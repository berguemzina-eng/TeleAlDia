package es.telealdia.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import java.util.Calendar;

/** Reloj de agujas para el salvapantallas, liso o con una estrella de zellige. */
final class RelojVista extends View {
    static final String[] NOMBRES = {"Cifras", "Agujas", "Zellige", "Gigante"};
    static final int CIFRAS = 0, AGUJAS = 1, ZELLIGE = 2, GIGANTE = 3;

    private final int tipo;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    RelojVista(Context c, int tipo) { super(c); this.tipo = tipo; }

    static int elegido(Context c) { return Math.max(0, Math.min(NOMBRES.length - 1, Estilo.prefs(c).getInt("reloj", 0))); }

    @Override protected void onDraw(Canvas c) {
        Calendar t = Calendar.getInstance();
        dibujar(c, p, tipo, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) / 2f,
                t.get(Calendar.HOUR_OF_DAY), t.get(Calendar.MINUTE), t.get(Calendar.SECOND));
        postInvalidateDelayed(1000 - t.get(Calendar.MILLISECOND));
    }

    /** Muestra para elegirlo en Diseño. Siempre las 10:09, que enseña bien las agujas. */
    static Bitmap muestra(Context x, int tipo, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawColor(Estilo.FONDO);
        if (tipo == AGUJAS || tipo == ZELLIGE) { dibujar(c, p, tipo, w / 2f, h / 2f, h * .42f, 10, 9, 36); return b; }
        Typeface letra = Estilo.letra(x, false);
        p.setTypeface(letra);
        p.setColor(Estilo.TEXTO);
        p.setTextAlign(Paint.Align.CENTER);
        if (tipo == CIFRAS) { p.setTextSize(h * .42f); c.drawText("10:09", w / 2f, h * .64f, p); return b; }
        p.setTextSize(h * .46f);
        c.drawText("10", w / 2f, h * .47f, p);
        p.setColor(Estilo.ACENTO);
        c.drawText("09", w / 2f, h * .86f, p);
        return b;
    }

    private static int alfa(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    private static void dibujar(Canvas c, Paint p, int tipo, float x, float y, float r, int h, int m, int s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(alfa(Estilo.FONDO, 150));
        c.drawCircle(x, y, r * .985f, p);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStyle(Paint.Style.STROKE);
        if (tipo == ZELLIGE) {
            p.setStrokeWidth(r * .012f);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(alfa(Estilo.ACENTO, 120));
            estrella(c, p, x, y, r * .97f, .765f);
            p.setColor(alfa(Estilo.TEXTO, 70));
            estrella(c, p, x, y, r * .74f, .765f);
            p.setColor(alfa(Estilo.ACENTO, 70));
            estrella(c, p, x, y, r * .52f, .765f);
            for (int i = 0; i < 16; i++) {
                double a = Math.PI / 8 * i;
                float k = i % 2 == 0 ? 1f : .765f;
                linea(c, p, x, y, a, r * .52f * k, r * .97f * k);
            }
        } else {
            p.setColor(alfa(Estilo.TEXTO, 60));
            p.setStrokeWidth(r * .012f);
            c.drawCircle(x, y, r * .97f, p);
        }
        for (int i = 0; i < 12; i++) {
            boolean gorda = i % 3 == 0;
            p.setColor(gorda ? Estilo.ACENTO : alfa(Estilo.TEXTO, 170));
            p.setStrokeWidth(r * (gorda ? .028f : .015f));
            linea(c, p, x, y, Math.PI / 6 * i, r * (gorda ? .80f : .85f), r * .90f);
        }
        double minuto = (m + s / 60.0) / 60, hora = (h % 12 + minuto) / 12;
        p.setColor(Estilo.TEXTO);
        p.setStrokeWidth(r * .05f);
        linea(c, p, x, y, hora * 2 * Math.PI - Math.PI / 2, 0, r * .48f);
        p.setStrokeWidth(r * .032f);
        linea(c, p, x, y, minuto * 2 * Math.PI - Math.PI / 2, 0, r * .72f);
        p.setColor(Estilo.ACENTO);
        p.setStrokeWidth(r * .012f);
        linea(c, p, x, y, s / 60.0 * 2 * Math.PI - Math.PI / 2, -r * .14f, r * .80f);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, r * .035f, p);
    }

    private static void linea(Canvas c, Paint p, float x, float y, double a, float de, float hasta) {
        float k = (float) Math.cos(a), q = (float) Math.sin(a);
        c.drawLine(x + k * de, y + q * de, x + k * hasta, y + q * hasta, p);
    }

    private static void estrella(Canvas c, Paint p, float x, float y, float r, float hueco) {
        Path e = new Path();
        for (int i = 0; i < 16; i++) {
            double a = Math.PI / 8 * i, d = i % 2 == 0 ? r : r * hueco;
            float px = x + (float) (d * Math.cos(a)), py = y + (float) (d * Math.sin(a));
            if (i == 0) e.moveTo(px, py); else e.lineTo(px, py);
        }
        e.close();
        c.drawPath(e, p);
    }
}
