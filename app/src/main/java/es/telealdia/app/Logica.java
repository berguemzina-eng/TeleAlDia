package es.telealdia.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Decisiones puras (sin Android), para poder probarlas solas. */
final class Logica {
    private Logica() {}

    private static final Pattern NUMEROS = Pattern.compile("\\d+(?:\\.\\d+)*");
    private static final Pattern REPO = Pattern.compile("[A-Za-z0-9][A-Za-z0-9-]*/[A-Za-z0-9._-]+");

    /** Primer número de versión del texto ("v1.20.3-beta" da "1.20.3"), o null. */
    static String numero(String texto) {
        if (texto == null) return null;
        Matcher m = NUMEROS.matcher(texto);
        return m.find() ? m.group() : null;
    }

    /** Negativo si a es más antigua que b. Null si alguna no tiene números. */
    static Integer comparar(String a, String b) {
        String na = numero(a), nb = numero(b);
        if (na == null || nb == null) return null;
        String[] pa = na.split("\\."), pb = nb.split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            java.math.BigInteger x = i < pa.length ? new java.math.BigInteger(pa[i]) : java.math.BigInteger.ZERO;
            java.math.BigInteger y = i < pb.length ? new java.math.BigInteger(pb[i]) : java.math.BigInteger.ZERO;
            int c = x.compareTo(y);
            if (c != 0) return c;
        }
        return 0;
    }

    /** Arquitectura que indica el nombre de un APK, o null si no dice nada. */
    static String abiDeNombre(String nombre) {
        String n = nombre.toLowerCase(Locale.ROOT);
        if (n.contains("arm64") || n.contains("aarch64")) return "arm64-v8a";
        if (n.contains("armeabi") || n.contains("armv7") || n.contains("arm32") || n.contains("v7a")) return "armeabi-v7a";
        if (n.contains("x86_64") || n.contains("x86-64") || n.contains("x64")) return "x86_64";
        if (n.contains("x86")) return "x86";
        return null;
    }

    /** Índices de los APK que podrían servir, del mejor al peor. */
    static List<Integer> ordenarApks(List<String> nombres, String[] abis) {
        final int[] puntos = new int[nombres.size()];
        List<Integer> buenos = new ArrayList<>();
        for (int i = 0; i < nombres.size(); i++) {
            String n = nombres.get(i).toLowerCase(Locale.ROOT);
            if (!n.endsWith(".apk") || n.contains("androidtest")) continue;
            String abi = abiDeNombre(n);
            int p = 50;
            if (abi != null) {
                p = -1;
                for (int k = 0; k < abis.length; k++) if (abis[k].equals(abi)) { p = 100 - k; break; }
                if (p < 0) continue;
            }
            if (Pattern.compile("(^|[^a-z])(tv|androidtv|leanback)([^a-z]|$)").matcher(n).find()) p += 200;
            if (n.contains("debug")) p -= 20;
            puntos[i] = p;
            buenos.add(i);
        }
        Collections.sort(buenos, (x, y) -> puntos[y] - puntos[x]);
        return buenos;
    }

    /** ¿Las librerías nativas del APK funcionan en este procesador? */
    static boolean abiCompatible(Iterable<String> rutas, String[] abis) {
        boolean tieneNativas = false;
        for (String r : rutas) {
            if (!r.startsWith("lib/") || !r.endsWith(".so")) continue;
            int fin = r.indexOf('/', 4);
            if (fin < 0) continue;
            tieneNativas = true;
            String abi = r.substring(4, fin);
            for (String a : abis) if (a.equals(abi)) return true;
        }
        return !tieneNativas;
    }

    /** Acepta "usuario/proyecto" o el enlace completo de GitHub. Null si no es válido. */
    static String normalizarRepo(String texto) {
        if (texto == null) return null;
        String t = texto.trim().replaceFirst("(?i)^(https?://)?(www\\.)?github\\.com/", "");
        String[] partes = t.split("[/?#\\s]+");
        if (partes.length < 2) return null;
        String r = partes[0] + "/" + partes[1].replaceFirst("\\.git$", "");
        return REPO.matcher(r).matches() ? r : null;
    }

    static String tamano(long bytes) {
        if (bytes >= 1L << 30) return String.format(new Locale("es"), "%.1f GB", bytes / (double) (1L << 30));
        return Math.max(1, Math.round(bytes / (double) (1L << 20))) + " MB";
    }
}
