package es.telealdia.app;

import java.nio.charset.StandardCharsets;

/** Código QR para direcciones cortas: modo byte, corrección M, versiones 1 a 6. Llevado de EnviarTV. */
final class Qr {
    private Qr() {}

    private static final int[] CORRECCION = {10, 16, 26, 18, 24, 16};
    private static final int[] BLOQUES = {1, 1, 1, 2, 2, 4};

    /** Matriz cuadrada, sin margen: verdadero es un cuadro oscuro. */
    static boolean[][] crear(String texto) {
        byte[] datos = texto.getBytes(StandardCharsets.UTF_8);
        int v = 1;
        while (v <= 6 && 12 + datos.length * 8 > palabrasDeDatos(v) * 8) v++;
        if (v > 6) throw new IllegalArgumentException("demasiado largo para el QR");
        int lado = v * 4 + 17;
        boolean[][] oscuro = new boolean[lado][lado], fijo = new boolean[lado][lado];
        guias(v, oscuro, fijo);
        colocar(conCorreccion(v, empaquetar(v, datos)), oscuro, fijo);
        int mejor = 0, menos = Integer.MAX_VALUE;
        for (int m = 0; m < 8; m++) {
            enmascarar(m, oscuro, fijo);
            formato(m, oscuro, fijo);
            int p = penalizacion(oscuro);
            if (p < menos) { menos = p; mejor = m; }
            enmascarar(m, oscuro, fijo);
        }
        enmascarar(mejor, oscuro, fijo);
        formato(mejor, oscuro, fijo);
        return oscuro;
    }

    private static int cuadrosLibres(int v) {
        int n = (16 * v + 128) * v + 64;
        return v >= 2 ? n - 25 : n;
    }

    private static int palabrasDeDatos(int v) { return cuadrosLibres(v) / 8 - CORRECCION[v - 1] * BLOQUES[v - 1]; }

    private static byte[] empaquetar(int v, byte[] datos) {
        int capacidad = palabrasDeDatos(v);
        StringBuilder b = new StringBuilder(capacidad * 8);
        poner(b, 4, 4);
        poner(b, datos.length, 8);
        for (byte d : datos) poner(b, d & 0xff, 8);
        poner(b, 0, Math.min(4, capacidad * 8 - b.length()));
        poner(b, 0, (8 - b.length() % 8) % 8);
        for (int relleno = 0xEC; b.length() < capacidad * 8; relleno ^= 0xEC ^ 0x11) poner(b, relleno, 8);
        byte[] r = new byte[capacidad];
        for (int i = 0; i < capacidad; i++) r[i] = (byte) Integer.parseInt(b.substring(i * 8, i * 8 + 8), 2);
        return r;
    }

    private static void poner(StringBuilder b, int valor, int n) {
        for (int i = n - 1; i >= 0; i--) b.append((valor >>> i) & 1);
    }

    private static byte[] conCorreccion(int v, byte[] datos) {
        int bloques = BLOQUES[v - 1], ecc = CORRECCION[v - 1], todas = cuadrosLibres(v) / 8;
        int cortos = bloques - todas % bloques, largo = todas / bloques - ecc;
        int[] divisor = divisor(ecc);
        byte[][] partes = new byte[bloques][], correcciones = new byte[bloques][];
        for (int i = 0, k = 0; i < bloques; i++) {
            partes[i] = java.util.Arrays.copyOfRange(datos, k, k + largo + (i < cortos ? 0 : 1));
            k += partes[i].length;
            correcciones[i] = resto(partes[i], divisor);
        }
        byte[] r = new byte[todas];
        int n = 0;
        for (int i = 0; i <= largo; i++) for (byte[] p : partes) if (i < p.length) r[n++] = p[i];
        for (int i = 0; i < ecc; i++) for (byte[] c : correcciones) r[n++] = c[i];
        return r;
    }

    private static int[] divisor(int grado) {
        int[] r = new int[grado];
        r[grado - 1] = 1;
        int raiz = 1;
        for (int k = 0; k < grado; k++) {
            for (int j = 0; j < grado; j++) {
                r[j] = multiplicar(r[j], raiz);
                if (j + 1 < grado) r[j] ^= r[j + 1];
            }
            raiz = multiplicar(raiz, 2);
        }
        return r;
    }

    private static byte[] resto(byte[] datos, int[] divisor) {
        int[] r = new int[divisor.length];
        for (byte b : datos) {
            int factor = (b & 0xff) ^ r[0];
            System.arraycopy(r, 1, r, 0, r.length - 1);
            r[r.length - 1] = 0;
            for (int i = 0; i < r.length; i++) r[i] ^= multiplicar(divisor[i], factor);
        }
        byte[] s = new byte[r.length];
        for (int i = 0; i < r.length; i++) s[i] = (byte) r[i];
        return s;
    }

    private static int multiplicar(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ ((z >>> 7) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z & 0xff;
    }

    private static void guias(int v, boolean[][] oscuro, boolean[][] fijo) {
        int lado = oscuro.length;
        for (int i = 0; i < lado; i++) {
            oscuro[i][6] = oscuro[6][i] = i % 2 == 0;
            fijo[i][6] = fijo[6][i] = true;
        }
        int[][] centros = {{3, 3}, {lado - 4, 3}, {3, lado - 4}};
        for (int[] c : centros) for (int dy = -4; dy <= 4; dy++) for (int dx = -4; dx <= 4; dx++) {
            int x = c[0] + dx, y = c[1] + dy;
            if (x < 0 || y < 0 || x >= lado || y >= lado) continue;
            int d = Math.max(Math.abs(dx), Math.abs(dy));
            oscuro[y][x] = d != 2 && d != 4;
            fijo[y][x] = true;
        }
        if (v >= 2) for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) {
            int m = v * 4 + 10;
            oscuro[m + dy][m + dx] = Math.max(Math.abs(dx), Math.abs(dy)) != 1;
            fijo[m + dy][m + dx] = true;
        }
        formato(0, oscuro, fijo);
    }

    private static void formato(int mascara, boolean[][] oscuro, boolean[][] fijo) {
        int lado = oscuro.length, r = mascara;
        for (int i = 0; i < 10; i++) r = (r << 1) ^ ((r >>> 9) * 0x537);
        int bits = ((mascara << 10) | r) ^ 0x5412;
        for (int i = 0; i < 15; i++) {
            boolean b = ((bits >>> i) & 1) == 1;
            int x1 = i < 8 ? 8 : i == 8 ? 7 : 14 - i, y1 = i < 6 ? i : i < 8 ? i + 1 : 8;
            int x2 = i < 8 ? lado - 1 - i : 8, y2 = i < 8 ? 8 : lado - 15 + i;
            oscuro[y1][x1] = oscuro[y2][x2] = b;
            fijo[y1][x1] = fijo[y2][x2] = true;
        }
        oscuro[lado - 8][8] = fijo[lado - 8][8] = true;
    }

    private static void colocar(byte[] palabras, boolean[][] oscuro, boolean[][] fijo) {
        int lado = oscuro.length, i = 0;
        for (int derecha = lado - 1; derecha >= 1; derecha -= 2) {
            if (derecha == 6) derecha = 5;
            for (int vertical = 0; vertical < lado; vertical++) for (int j = 0; j < 2; j++) {
                int x = derecha - j, y = ((derecha + 1) & 2) == 0 ? lado - 1 - vertical : vertical;
                if (!fijo[y][x] && i < palabras.length * 8) {
                    oscuro[y][x] = ((palabras[i >>> 3] >>> (7 - (i & 7))) & 1) == 1;
                    i++;
                }
            }
        }
    }

    private static void enmascarar(int m, boolean[][] oscuro, boolean[][] fijo) {
        for (int y = 0; y < oscuro.length; y++) for (int x = 0; x < oscuro.length; x++) {
            if (fijo[y][x]) continue;
            boolean cambia;
            switch (m) {
                case 0: cambia = (x + y) % 2 == 0; break;
                case 1: cambia = y % 2 == 0; break;
                case 2: cambia = x % 3 == 0; break;
                case 3: cambia = (x + y) % 3 == 0; break;
                case 4: cambia = (x / 3 + y / 2) % 2 == 0; break;
                case 5: cambia = x * y % 2 + x * y % 3 == 0; break;
                case 6: cambia = (x * y % 2 + x * y % 3) % 2 == 0; break;
                default: cambia = ((x + y) % 2 + x * y % 3) % 2 == 0;
            }
            if (cambia) oscuro[y][x] = !oscuro[y][x];
        }
    }

    private static int penalizacion(boolean[][] q) {
        int lado = q.length, p = 0, oscuros = 0;
        for (int eje = 0; eje < 2; eje++) for (int a = 0; a < lado; a++) {
            int racha = 1, visto = 0;
            for (int b = 0; b < lado; b++) {
                boolean este = eje == 0 ? q[a][b] : q[b][a];
                if (b > 0) {
                    if (este == (eje == 0 ? q[a][b - 1] : q[b - 1][a])) {
                        racha++;
                        if (racha == 5) p += 3; else if (racha > 5) p++;
                    } else racha = 1;
                }
                visto = ((visto << 1) | (este ? 1 : 0)) & 0x7FF;
                if (b >= 10 && (visto == 0b10111010000 || visto == 0b00001011101)) p += 40;
            }
        }
        for (int y = 0; y < lado; y++) for (int x = 0; x < lado; x++) {
            if (q[y][x]) oscuros++;
            if (y + 1 < lado && x + 1 < lado && q[y][x] == q[y][x + 1] && q[y][x] == q[y + 1][x] && q[y][x] == q[y + 1][x + 1]) p += 3;
        }
        return p + Math.abs(oscuros * 20 - lado * lado * 10) / (lado * lado) * 10;
    }
}
