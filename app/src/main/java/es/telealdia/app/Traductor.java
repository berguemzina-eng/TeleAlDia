package es.telealdia.app;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Traduce los textos ya formados. Cada línea del diccionario es «español TAB traducción».
 * {n} vale por un número y {} por cualquier texto, que a su vez se traduce si se puede.
 * Lo que no está en el diccionario se queda como estaba. Sin Android, para poder probarlo solo.
 */
final class Traductor {
    private static final Pattern HUECO = Pattern.compile("\\{n?\\}");

    /** Encierran un nombre propio (una app, una foto, un enlace) para que no se traduzca. */
    static final char ABRE = '\u0001', CIERRA = '\u0002';
    private static final Pattern NOMBRE = Pattern.compile("\u0001([^\u0002]*)\u0002");

    private static final class Molde {
        String origen, destino;
        /** El trozo fijo más largo: si no está en el texto, no hace falta probar el molde. */
        String pista = "";
        int fijo;
        private Pattern patron;

        /** Los patrones se preparan la primera vez que hacen falta: todos juntos retrasaban el arranque. */
        Pattern patron() {
            if (patron != null) return patron;
            StringBuilder s = new StringBuilder();
            Matcher h = HUECO.matcher(origen);
            int fin = 0;
            while (h.find()) {
                s.append(Pattern.quote(origen.substring(fin, h.start()))).append(h.group().equals("{n}") ? "(\\d+)" : "(.+?)");
                fin = h.end();
            }
            return patron = Pattern.compile(s.append(Pattern.quote(origen.substring(fin))).toString());
        }
    }

    private final Map<String, String> exactas = new HashMap<>();
    private final List<Molde> moldes = new ArrayList<>();
    private final Map<String, String> hechas = new LinkedHashMap<String, String>(64, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, String> e) { return size() > 400; }
    };

    Traductor(Reader r) throws IOException {
        BufferedReader b = new BufferedReader(r);
        for (String l; (l = b.readLine()) != null; ) {
            int tab = l.indexOf('\t');
            if (tab <= 0 || l.startsWith("#")) continue;
            String de = l.substring(0, tab).replace("\\n", "\n"), a = l.substring(tab + 1).replace("\\n", "\n");
            if (!HUECO.matcher(de).find()) { exactas.put(de, a); continue; }
            Molde m = new Molde();
            m.origen = de;
            for (String trozo : HUECO.split(de)) {
                m.fijo += trozo.length();
                if (trozo.length() > m.pista.length()) m.pista = trozo;
            }
            m.destino = a;
            moldes.add(m);
        }
        // El molde con más texto propio manda sobre los más generales.
        moldes.sort((x, y) -> y.fijo - x.fijo);
    }

    synchronized String traducir(String t) {
        if (t == null || t.isEmpty()) return t;
        if (t.indexOf(ABRE) >= 0) {
            // Cada nombre se cambia por una señal de una letra, se traduce el resto y se devuelve a su sitio.
            List<String> nombres = new ArrayList<>();
            Matcher m = NOMBRE.matcher(t);
            StringBuilder s = new StringBuilder();
            int fin = 0;
            while (m.find()) {
                s.append(t, fin, m.start()).append((char) ('\uE000' + nombres.size()));
                nombres.add(m.group(1));
                fin = m.end();
            }
            String r = traducir(s.append(t.substring(fin)).toString().replace(String.valueOf(ABRE), ""));
            for (int i = 0; i < nombres.size(); i++) r = r.replace(String.valueOf((char) ('\uE000' + i)), nombres.get(i));
            return r;
        }
        String ya = hechas.get(t);
        if (ya == null) hechas.put(t, ya = calcular(t));
        return ya;
    }

    boolean conoce(String t) { return exactas.containsKey(t) || !traducir(t).equals(t); }

    private String calcular(String t) {
        String e = exactas.get(t);
        if (e != null) return e;
        for (String corte : new String[] {"\n", "  ·  "}) if (t.contains(corte)) return porPartes(t, corte);
        for (Molde m : moldes) {
            if (!t.contains(m.pista)) continue;
            Matcher x = m.patron().matcher(t);
            if (!x.matches()) continue;
            StringBuilder s = new StringBuilder();
            Matcher h = HUECO.matcher(m.destino);
            int fin = 0, g = 1;
            while (h.find()) {
                s.append(m.destino, fin, h.start()).append(traducir(x.group(g++)));
                fin = h.end();
            }
            return s.append(m.destino.substring(fin)).toString();
        }
        int punto = t.indexOf(". ");
        if (punto > 0 && punto < t.length() - 2)
            return traducir(t.substring(0, punto + 1)) + " " + traducir(t.substring(punto + 2));
        return t;
    }

    private String porPartes(String t, String corte) {
        StringBuilder s = new StringBuilder();
        for (int i = 0, j; ; i = j + corte.length()) {
            j = t.indexOf(corte, i);
            s.append(traducir(j < 0 ? t.substring(i) : t.substring(i, j)));
            if (j < 0) return s.toString();
            s.append(corte);
        }
    }
}
