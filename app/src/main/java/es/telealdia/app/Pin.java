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
    static final String AJUSTES = "#ajustes";

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("pin", Context.MODE_PRIVATE); }

    static boolean activo(Context c) { return prefs(c).contains("huella"); }

    static Set<String> protegidas(Context c) {
        if (!activo(c)) return new TreeSet<>();
        Set<String> s = new TreeSet<>(prefs(c).getStringSet("apps", new TreeSet<>()));
        if (!prefs(c).getBoolean("deSerie", false)) {
            // Al poner el PIN, Ajustes y Play Store quedan cerrados. Después se puede cambiar.
            s.add(AJUSTES);
            s.add("com.android.vending");
            prefs(c).edit().putStringSet("apps", s).putBoolean("deSerie", true).apply();
        }
        return s;
    }

    static boolean ajustesCerrados(Context c) { return protegidas(c).contains(AJUSTES); }

    /** Dentro de Tele al Día basta con escribirlo una vez, hasta volver a Mi pantalla o pasados 5 minutos. */
    static void verificarAjustes(Activity a, Runnable listo) {
        if (!ajustesCerrados(a) || SystemClock.elapsedRealtime() < abiertoHasta) { listo.run(); return; }
        verificar(a, "PIN para abrir Ajustes", () -> {
            abiertoHasta = SystemClock.elapsedRealtime() + 5 * 60000;
            listo.run();
        });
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
            listo.run();
        }));
    }

    /** Pide el PIN y sigue solo si es correcto. Tras 5 fallos hay que esperar 30 segundos. */
    static void verificar(Activity a, String titulo, Runnable listo) {
        long falta = bloqueadoHasta - SystemClock.elapsedRealtime();
        if (falta > 0) { avisar(a, "Demasiados intentos. Espera " + (falta / 1000 + 1) + " segundos."); return; }
        teclado(a, titulo, pin -> {
            SharedPreferences p = prefs(a);
            if (huella(p.getString("sal", ""), pin).equals(p.getString("huella", ""))) { fallos = 0; listo.run(); return; }
            if (++fallos >= 5) { fallos = 0; bloqueadoHasta = SystemClock.elapsedRealtime() + 30000; }
            avisar(a, "PIN incorrecto");
        });
    }

    private static void avisar(Activity a, String t) { Toast.makeText(a, t, Toast.LENGTH_SHORT).show(); }

    /** Teclado grande para el mando. También valen las teclas numéricas, si el mando las tiene. */
    private static void teclado(Activity a, String titulo, Consumer<String> listo) {
        LinearLayout todo = new LinearLayout(a);
        todo.setOrientation(LinearLayout.VERTICAL);
        todo.setGravity(Gravity.CENTER_HORIZONTAL);
        todo.setPadding(Estilo.dp(a, 24), Estilo.dp(a, 12), Estilo.dp(a, 24), Estilo.dp(a, 20));
        TextView puntos = new TextView(a);
        puntos.setTextSize(30);
        puntos.setTextColor(Estilo.ACENTO);
        puntos.setGravity(Gravity.CENTER);
        puntos.setText("○ ○ ○ ○");
        todo.addView(puntos);
        AlertDialog d = new AlertDialog.Builder(a).setTitle(titulo).setView(todo).create();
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
                if (t.equals("⌫")) b.setContentDescription("Borrar");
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
        d.show();
        if (primera != null) primera.requestFocus();
    }
}
