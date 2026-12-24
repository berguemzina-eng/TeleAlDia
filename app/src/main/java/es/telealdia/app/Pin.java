package es.telealdia.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Base64;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/** PIN de 4 cifras para abrir las apps que se elijan desde Mi pantalla. */
final class Pin {
    private Pin() {}

    private static int fallos;
    private static long bloqueadoHasta, abiertoHasta;
    static final int BIEN = 0, MAL = 1, ESPERA = 2;
    static final String AJUSTES = "#ajustes", TELE = "#tele";

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("pin", Context.MODE_PRIVATE); }

    static boolean activo(Context c) { return prefs(c).contains("huella"); }

    static Set<String> protegidas(Context c) {
        if (!activo(c)) return new TreeSet<>();
        Set<String> s = new TreeSet<>(prefs(c).getStringSet("apps", new TreeSet<>()));
        // Al poner el PIN, Ajustes, Play Store y Tele al Día quedan cerrados. Después se puede cambiar.
        int serie = prefs(c).getInt("serie", prefs(c).getBoolean("deSerie", false) ? 1 : 0);
        if (serie < 2) {
            if (serie < 1) { s.add(AJUSTES); s.add("com.android.vending"); }
            s.add(TELE);
            prefs(c).edit().putStringSet("apps", s).putInt("serie", 2).apply();
        }
        return s;
    }

    static boolean ajustesCerrados(Context c) { return protegidas(c).contains(AJUSTES); }

    static boolean teleCerrada(Context c) { return protegidas(c).contains(TELE) || Ninos.activo(c); }

    /** Con escribirlo una vez basta para Tele al Día y sus atajos, hasta volver a Mi pantalla o pasados 5 minutos fuera. */
    static boolean abierto() { return SystemClock.elapsedRealtime() < abiertoHasta; }

    static void prolongar() { abiertoHasta = SystemClock.elapsedRealtime() + 5 * 60000; }

    static void verificarAjustes(Activity a, Runnable listo) {
        if (!ajustesCerrados(a) || abierto()) { listo.run(); return; }
        verificar(a, "PIN para abrir Ajustes", () -> { prolongar(); listo.run(); });
    }

    static void cerrar() { abiertoHasta = 0; }

    static void proteger(Context c, String paquete, boolean si) {
        Set<String> s = protegidas(c);
        if (si) s.add(paquete); else s.remove(paquete);
        prefs(c).edit().putStringSet("apps", s).apply();
    }

    static void quitar(Context c) { prefs(c).edit().clear().apply(); }

    private static String huella(String sal, String pin) {
        try {
            return Base64.encodeToString(MessageDigest.getInstance("SHA-256")
                    .digest((sal + pin).getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    private static void guardar(Context c, String pin) {
        byte[] b = new byte[12];
        new SecureRandom().nextBytes(b);
        String sal = Base64.encodeToString(b, Base64.NO_WRAP);
        prefs(c).edit().putString("sal", sal).putString("huella", huella(sal, pin)).apply();
    }

    /** Pide un PIN nuevo dos veces y lo guarda. */
    static void crear(Activity a, Runnable listo) {
        teclado(a, "Elige un PIN de 4 cifras", uno -> teclado(a, "Repite el PIN", dos -> {
            if (!uno.equals(dos)) { avisar(a, "No coinciden. Prueba otra vez."); return; }
            guardar(a, uno);
            prolongar();
            listo.run();
        }, () -> { }), () -> { });
    }

    /** Comprueba un PIN sin ventana: BIEN, MAL o ESPERA. Tras 5 fallos hay que esperar 30 segundos. */
    static synchronized int probar(Context c, String pin) {
        if (espera() > 0) return ESPERA;
        SharedPreferences p = prefs(c);
        if (huella(p.getString("sal", ""), pin).equals(p.getString("huella", ""))) { fallos = 0; return BIEN; }
        if (++fallos >= 5) { fallos = 0; bloqueadoHasta = SystemClock.elapsedRealtime() + 30000; }
        return MAL;
    }

    private static long espera() { return bloqueadoHasta - SystemClock.elapsedRealtime(); }

    /** Pide el PIN y sigue solo si es correcto. Tras 5 fallos hay que esperar 30 segundos. */
    static void verificar(Activity a, String titulo, Runnable listo) { verificar(a, titulo, listo, () -> { }); }

    /** El último aviso llega si se cancela, si el PIN no es o si hay que esperar. */
    static void verificar(Activity a, String titulo, Runnable listo, Runnable no) {
        long falta = espera();
        if (falta > 0) { avisar(a, "Demasiados intentos. Espera " + (falta / 1000 + 1) + " segundos."); no.run(); return; }
        teclado(a, titulo, pin -> {
            if (probar(a, pin) == BIEN) { listo.run(); return; }
            avisar(a, "PIN incorrecto");
            no.run();
        }, no);
    }

    private static void avisar(Activity a, String t) { Idioma.aviso(a, t, Toast.LENGTH_SHORT); }

    /** Teclado grande para el mando. También valen las teclas numéricas, si el mando las tiene. */
    private static void teclado(Activity a, String titulo, Consumer<String> listo, Runnable cancelado) {
        LinearLayout todo = new LinearLayout(a);
        todo.setOrientation(LinearLayout.VERTICAL);
        todo.setGravity(Gravity.CENTER_HORIZONTAL);
        todo.setPadding(Estilo.dp(a, 24), Estilo.dp(a, 12), Estilo.dp(a, 24), Estilo.dp(a, 20));
        TextView puntos = new TextView(a);
        puntos.setTextSize(30);
        puntos.setTextColor(Estilo.ACENTO);
        puntos.setGravity(Gravity.CENTER);
        // Las cifras van siempre de izquierda a derecha, también en árabe.
        puntos.setTextDirection(View.TEXT_DIRECTION_LTR);
        puntos.setText("○ ○ ○ ○");
        todo.addView(puntos);
        AlertDialog d = new Dialogo(a).setTitle(titulo).setView(todo).create();
        StringBuilder pin = new StringBuilder();
        Consumer<String> pulsar = t -> {
            if (t.equals("⌫")) { if (pin.length() > 0) pin.setLength(pin.length() - 1); }
            else if (pin.length() < 4) pin.append(t);
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 4; i++) s.append(i < pin.length() ? "●" : "○").append(i < 3 ? " " : "");
            puntos.setText(s);
            if (pin.length() == 4) { d.dismiss(); listo.accept(pin.toString()); }
        };
        String[][] filas = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"", "0", "⌫"}};
        View primera = null;
        for (String[] f : filas) {
            LinearLayout fila = new LinearLayout(a);
            fila.setGravity(Gravity.CENTER);
            fila.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            for (String t : f) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Estilo.dp(a, 72), Estilo.dp(a, 48));
                p.leftMargin = p.rightMargin = p.topMargin = p.bottomMargin = Estilo.dp(a, 4);
                if (t.isEmpty()) { fila.addView(new View(a), p); continue; }
                Button b = new Button(a);
                b.setText(t);
                b.setTextSize(20);
                b.setTextColor(Estilo.TEXTO);
                b.setStateListAnimator(null);
                b.setPadding(0, 0, 0, 0);
                b.setBackground(Estilo.fondo(a, Estilo.FILA, Estilo.FOCO, Estilo.ACENTO));
                if (t.equals("⌫")) b.setContentDescription(Idioma.t("Borrar"));
                b.setOnClickListener(v -> pulsar.accept(t));
                fila.addView(b, p);
                if (primera == null) primera = b;
            }
            todo.addView(fila);
        }
        d.setOnKeyListener((x, tecla, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN || tecla < KeyEvent.KEYCODE_0 || tecla > KeyEvent.KEYCODE_9) return false;
            pulsar.accept(String.valueOf(tecla - KeyEvent.KEYCODE_0));
            return true;
        });
        d.setOnCancelListener(x -> cancelado.run());
        d.show();
        if (primera != null) primera.requestFocus();
    }
}
