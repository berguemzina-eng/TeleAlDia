package es.telealdia.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import java.io.File;
import java.util.Random;

/** Fondos dibujados por la propia app con los colores del tema: no descarga imágenes. */
final class Fondos {
    private Fondos() {}

    static final String[] NOMBRES = {"Liso", "Aurora", "Montañas", "Estrellas", "Mosaico", "Tus fotos"};
    static final int FOTO = 5;

    static Bitmap crear(int tipo, int[] t, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        c.drawColor(t[0]);
        switch (tipo) {
            case 1: aurora(c, p, t, w, h); break;
            case 2: montanas(c, p, t, w, h); break;
            case 3: estrellas(c, p, t, w, h); break;
            case 4: mosaico(c, p, t, w, h); break;
            case FOTO + Hijri.RAMADAN: case FOTO + Hijri.FITR: case FOTO + Hijri.ADHA: fiesta(c, p, t, w, h, tipo - FOTO); break;
            default: break;
        }
        return b;
    }

    /** Muestra de un tema: menú, botón y filas en pequeño. */
    static Bitmap muestra(int[] t, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawColor(t[0]);
        p.setColor(t[1]);
        c.drawRect(0, 0, w * .28f, h, p);
        p.setColor(t[4]);
        c.drawRoundRect(w * .38f, h * .22f, w * .68f, h * .40f, h * .05f, h * .05f, p);
        p.setColor(t[3]);
        c.drawRoundRect(w * .38f, h * .50f, w * .90f, h * .62f, h * .04f, h * .04f, p);
        p.setColor(t[2]);
        c.drawRoundRect(w * .38f, h * .69f, w * .90f, h * .81f, h * .04f, h * .04f, p);
        return b;
    }

    /** Para el álbum: la foto entera y, para los lados, la misma muy borrosa y oscura. Null si no se puede abrir. */
    static Bitmap[] album(File f, int w, int h) {
        Bitmap detras = foto(f, new int[] {0xFF000000}, 192, 108, 90);
        if (detras == null) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        o.inSampleSize = 1;
        while (o.outWidth / (o.inSampleSize * 2) >= w || o.outHeight / (o.inSampleSize * 2) >= h) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        Bitmap entera = BitmapFactory.decodeFile(f.getPath(), o);
        if (entera == null) return null;
        return new Bitmap[] {borrosa(detras), entera};
    }

    /** Muy borrosa y sin escalones: se reduce por mitades, se promedia tres veces y se agranda poco a poco. */
    static Bitmap borrosa(Bitmap b) {
        Bitmap m = b;
        while (m.getWidth() > 192) m = Bitmap.createScaledBitmap(m, m.getWidth() / 2, Math.max(1, m.getHeight() / 2), true);
        int w = 96, h = 54;
        m = Bitmap.createScaledBitmap(m, w, h, true);
        int[] px = new int[w * h], otro = new int[w * h];
        m.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < 3; i++) { promediar(px, otro, w, h, 5); promediar(otro, px, h, w, 5); }
        m = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
        for (int i = 0; i < 3; i++) m = Bitmap.createScaledBitmap(m, m.getWidth() * 2, m.getHeight() * 2, true);
        return m;
    }

    /** Media de cada píxel con sus vecinos de fila. Deja el resultado girado, para que la segunda pasada haga las columnas. */
    static void promediar(int[] de, int[] a, int w, int h, int r) {
        int n = 2 * r + 1;
        for (int y = 0; y < h; y++) {
            int fila = y * w, rojo = 0, verde = 0, azul = 0;
            for (int x = -r; x <= r; x++) {
                int c = de[fila + Math.max(0, Math.min(w - 1, x))];
                rojo += c >> 16 & 255; verde += c >> 8 & 255; azul += c & 255;
            }
            for (int x = 0; x < w; x++) {
                a[x * h + y] = 0xFF000000 | rojo / n << 16 | verde / n << 8 | azul / n;
                int sale = de[fila + Math.max(0, x - r)], entra = de[fila + Math.min(w - 1, x + r + 1)];
                rojo += (entra >> 16 & 255) - (sale >> 16 & 255);
                verde += (entra >> 8 & 255) - (sale >> 8 & 255);
                azul += (entra & 255) - (sale & 255);
            }
        }
    }

    /** La foto, recortada para llenar w × h y oscurecida arriba para que se lea la hora. Null si no se puede abrir. */
    static Bitmap foto(File f, int[] t, int w, int h, int velo) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        if (o.outWidth <= 0) return null;
        o.inSampleSize = 1;
        while (o.outWidth / (o.inSampleSize * 2) >= w && o.outHeight / (o.inSampleSize * 2) >= h) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        Bitmap original = BitmapFactory.decodeFile(f.getPath(), o);
        if (original == null) return null;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        float k = Math.max(w / (float) original.getWidth(), h / (float) original.getHeight());
        float x = (w - original.getWidth() * k) / 2, y = (h - original.getHeight() * k) / 2;
        c.drawBitmap(original, null, new RectF(x, y, w - x, h - y), p);
        if (w > 200 && original.getWidth() < original.getHeight() * 1.25f) {
            // Una foto vertical llenando la tele saldría muy ampliada: se ve entera, con ella misma borrosa a los lados.
            c.drawBitmap(borrosa(b), null, new RectF(0, 0, w, h), p);
            c.drawColor(0x66000000);
            float ancho = original.getWidth() * h / (float) original.getHeight();
            c.drawBitmap(original, null, new RectF((w - ancho) / 2, 0, (w + ancho) / 2, h), p);
        }
        original.recycle();
        p.setShader(new LinearGradient(0, 0, 0, h, alfa(t[0], Math.min(230, velo + 110)), alfa(t[0], Math.max(0, Math.min(230, velo))), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        return b;
    }

    private static int alfa(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    private static void cielo(Canvas c, Paint p, int arriba, int abajo, int w, int h) {
        p.setShader(new LinearGradient(0, 0, 0, h, arriba, abajo, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    private static void luz(Canvas c, Paint p, float x, float y, float r, int color, int w, int h) {
        p.setShader(new RadialGradient(x, y, r, color, alfa(color, 0), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    private static void aurora(Canvas c, Paint p, int[] t, int w, int h) {
        cielo(c, p, t[0], t[1], w, h);
        luz(c, p, w * .12f, h * 1.05f, w * .55f, alfa(t[3], 210), w, h);
        luz(c, p, w * .92f, h * .95f, w * .42f, alfa(t[4], 70), w, h);
        luz(c, p, w * .60f, h * 1.15f, w * .40f, alfa(t[3], 170), w, h);
    }

    private static void montanas(Canvas c, Paint p, int[] t, int w, int h) {
        cielo(c, p, t[0], t[3], w, h);
        p.setColor(alfa(t[4], 230));
        c.drawCircle(w * .78f, h * .52f, h * .075f, p);
        luz(c, p, w * .78f, h * .52f, h * .34f, alfa(t[4], 70), w, h);
        int[] capas = {t[2], t[1], t[0]};
        for (int k = 0; k < 3; k++) {
            Path m = new Path();
            m.moveTo(0, h);
            for (int x = 0; x <= w; x += Math.max(1, w / 240)) {
                double u = x / (double) w * Math.PI * 2;
                double y = .70 + k * .10 - .060 * Math.sin(u * (1.3 + k * .5) + k * 2.1)
                        - .028 * Math.sin(u * (3.7 + k) + k) - .009 * Math.sin(u * 11 + k * 3);
                m.lineTo(x, (float) (y * h));
            }
            m.lineTo(w, h);
            m.close();
            p.setColor(capas[k]);
            c.drawPath(m, p);
        }
    }

    private static void estrellas(Canvas c, Paint p, int[] t, int w, int h) {
        cielo(c, p, t[0], t[1], w, h);
        luz(c, p, w * .75f, h * .75f, w * .45f, alfa(t[3], 120), w, h);
        Random r = new Random(7);
        for (int i = 0; i < 170; i++) {
            float brillo = r.nextFloat();
            p.setColor(alfa(i % 9 == 0 ? t[4] : 0xFFFFFFFF, 40 + (int) (brillo * 150)));
            c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, h * (.0010f + brillo * brillo * .0026f), p);
        }
    }

    /** Cielo con luna creciente y la silueta de una medina. En los Eid, con el mosaico detrás. */
    private static void fiesta(Canvas c, Paint p, int[] t, int w, int h, int cual) {
        cielo(c, p, t[0], t[3], w, h);
        Random r = new Random(11);
        for (int i = 0; i < 110; i++) {
            float brillo = r.nextFloat();
            p.setColor(alfa(i % 7 == 0 ? t[4] : 0xFFFFFFFF, 30 + (int) (brillo * 130)));
            c.drawCircle(r.nextFloat() * w, r.nextFloat() * h * .7f, h * (.0010f + brillo * brillo * .0024f), p);
        }
        float x = w * (Idioma.derechaAIzquierda() ? .13f : .87f), y = h * .50f, l = h * .105f;
        luz(c, p, x, y, l * 3.2f, alfa(t[4], 60), w, h);
        Path luna = new Path(), hueco = new Path();
        luna.addCircle(x, y, l, Path.Direction.CW);
        hueco.addCircle(x + l * .42f, y - l * .18f, l * .84f, Path.Direction.CW);
        luna.op(hueco, Path.Op.DIFFERENCE);
        p.setColor(alfa(t[4], 235));
        c.drawPath(luna, p);
        for (int capa = 0; capa < 2; capa++) {
            p.setColor(capa == 0 ? t[2] : t[0]);
            Random m = new Random(cual * 10 + capa);
            float base = h * (capa == 0 ? .80f : .88f), px = -w * .02f;
            while (px < w) {
                float ancho = w * (.045f + m.nextFloat() * .06f), alto = h * (.02f + m.nextFloat() * .06f), cx = px + ancho / 2;
                int forma = m.nextInt(5);
                c.drawRect(px, base - alto, px + ancho + 1, h, p);
                if (forma == 0) {            // cúpula
                    float rr = ancho * .42f;
                    c.drawCircle(cx, base - alto, rr, p);
                    c.drawRect(cx - ancho * .02f, base - alto - rr * 1.35f, cx + ancho * .02f, base - alto, p);
                } else if (forma == 1) {     // alminar
                    float a = h * .15f, g = w * .011f;
                    c.drawRect(cx - g, base - alto - a, cx + g, base, p);
                    c.drawRect(cx - g * 1.35f, base - alto - a * .80f, cx + g * 1.35f, base - alto - a * .75f, p);
                    c.drawRect(cx - g * .55f, base - alto - a * 1.18f, cx + g * .55f, base - alto - a, p);
                    c.drawCircle(cx, base - alto - a * 1.2f, g * .6f, p);
                }
                px += ancho;
            }
        }
    }

    /** Estrellas de ocho puntas enlazadas, en línea fina. */
    private static void mosaico(Canvas c, Paint p, int[] t, int w, int h) {
        cielo(c, p, t[0], t[1], w, h);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, h / 540f * 1.4f));
        float lado = h / 5f, r = lado / 2;
        for (int f = 0; f <= 5; f++) {
            for (int k = 0; k <= w / lado + 1; k++) {
                float x = k * lado, y = f * lado;
                p.setColor(alfa(t[3], 150));
                Path e = new Path();
                for (int i = 0; i < 16; i++) {
                    double a = Math.PI / 8 * i;
                    double d = i % 2 == 0 ? r : r * .765;
                    float px = x + (float) (d * Math.cos(a)), py = y + (float) (d * Math.sin(a));
                    if (i == 0) e.moveTo(px, py); else e.lineTo(px, py);
                }
                e.close();
                c.drawPath(e, p);
                p.setColor(alfa(t[4], 46));
                c.drawCircle(x, y, r * .34f, p);
            }
        }
        p.setStyle(Paint.Style.FILL);
        // Se oscurece hacia arriba para que la hora y las apps se lean bien.
        p.setShader(new LinearGradient(0, 0, 0, h * .8f, alfa(t[0], 215), alfa(t[0], 0), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }
}
