package es.telealdia.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Teclado de la tele que además escribe lo que llega del móvil. No guarda ni envía a ningún sitio lo que se teclea.
 * El mando no enfoca las ventanas de los teclados, así que las flechas se atienden aquí.
 */
public class Teclado extends InputMethodService {
    private static final String[][] LETRAS = {
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"a", "s", "d", "f", "g", "h", "j", "k", "l", "ñ"},
            {"⇧", "z", "x", "c", "v", "b", "n", "m", ".", "@"}};
    private static final String[][] ARABE = {
            {"ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح"},
            {"ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك"},
            {"ظ", "ط", "ذ", "د", "ز", "ر", "و", "ة", "ى", "ج"},
            {"ئ", "ء", "ؤ", "أ", "إ", "آ", "،", "؟", ".", "-"}};
    private static final String[][] SIGNOS = {
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            {"!", "\"", "#", "$", "%", "&", "/", "(", ")", "="},
            {"-", "_", "+", "*", ":", ";", ",", "'", "?", "¿"},
            {"[", "]", "{", "}", "<", ">", "\\", "|", "~", "€"}};
    private static final String[] ABAJO = {"abc", "عربي", "#+=", "espacio", "⌫", "OK"};
    private static final int[] ANCHOS = {1, 1, 1, 4, 1, 2};

    private static Teclado abierto;
    private LinearLayout panel;
    private final TextView[][] teclas = new TextView[5][];
    private String[][] plano = LETRAS;
    private boolean mayusculas;
    private int diseno;
    private int fila = 1, columna;

    static String id(Context c) { return c.getPackageName() + "/.Teclado"; }

    static boolean permitido(Context c) {
        String t = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_INPUT_METHODS);
        return t != null && (":" + t + ":").contains(":" + id(c) + ":");
    }

    static boolean elegido(Context c) {
        return id(c).equals(Settings.Secure.getString(c.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD));
    }

    /** Desde el móvil: escribe un texto, borra una letra o pulsa la acción del campo. Falso si no hay ningún campo abierto. */
    static boolean escribir(String texto, String accion) {
        final AtomicBoolean bien = new AtomicBoolean();
        final CountDownLatch hecho = new CountDownLatch(1);
        new Handler(Looper.getMainLooper()).post(() -> {
            Teclado t = abierto;
            if (t != null && t.isInputViewShown() && t.getCurrentInputConnection() != null) {
                if (texto != null && !texto.isEmpty()) t.getCurrentInputConnection().commitText(texto, 1);
                if ("borrar".equals(accion)) t.borrar();
                if ("ok".equals(accion)) t.listo();
                bien.set(true);
            }
            hecho.countDown();
        });
        try { hecho.await(3, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return bien.get();
    }

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Idioma.envolver(c)); }

    @Override public void onCreate() { super.onCreate(); abierto = this; }

    @Override public void onDestroy() { if (abierto == this) abierto = null; super.onDestroy(); }

    @Override public boolean onEvaluateFullscreenMode() { return false; }

    @Override public boolean onEvaluateInputViewShown() { super.onEvaluateInputViewShown(); return true; }

    @Override public View onCreateInputView() {
        Idioma.envolver(this);
        Estilo.cargar(this);
        diseno = Estilo.marca(this);
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        panel.setBackgroundColor(Estilo.PANEL);
        panel.setPadding(dp(120), dp(10), dp(120), dp(20));
        TextView t = new TextView(this);
        t.setText(Idioma.t("Escribe aquí, o en el móvil: Mando, Enviar."));
        t.setTextSize(14);
        t.setTextColor(Estilo.SUAVE);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, dp(8));
        panel.addView(t, new LinearLayout.LayoutParams(-1, -2));
        for (int f = 0; f < 5; f++) {
            LinearLayout l = new LinearLayout(this);
            teclas[f] = new TextView[f < 4 ? 10 : ABAJO.length];
            for (int k = 0; k < teclas[f].length; k++) {
                TextView b = teclas[f][k] = new TextView(this);
                b.setTextSize(18);
                b.setTextColor(Estilo.TEXTO);
                b.setGravity(Gravity.CENTER);
                final int ff = f, kk = k;
                b.setOnClickListener(v -> { fila = ff; columna = kk; pulsar(); });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(38), f < 4 ? 1 : ANCHOS[k]);
                p.leftMargin = p.rightMargin = p.topMargin = p.bottomMargin = dp(2);
                l.addView(b, p);
            }
            panel.addView(l, new LinearLayout.LayoutParams(-1, -2));
        }
        pintar();
        return panel;
    }

    @Override public void onStartInputView(EditorInfo i, boolean otraVez) {
        super.onStartInputView(i, otraVez);
        if (otraVez) return;
        // El servicio vive mucho: si cambió el idioma o el color, se dibuja de nuevo.
        if (diseno != Estilo.marca(this)) setInputView(onCreateInputView());
        int tipo = i.inputType & InputType.TYPE_MASK_CLASS, var = i.inputType & InputType.TYPE_MASK_VARIATION;
        boolean latino = tipo != InputType.TYPE_CLASS_TEXT || var == InputType.TYPE_TEXT_VARIATION_URI || var == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || var == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || var == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD;
        plano = Idioma.derechaAIzquierda() && !latino ? ARABE : LETRAS;
        mayusculas = false;
        fila = 1;
        columna = 0;
        pintar();
    }

    private void pintar() {
        if (panel == null) return;
        for (int f = 0; f < 5; f++) for (int k = 0; k < teclas[f].length; k++) {
            String s = f < 4 ? plano[f][k] : ABAJO[k];
            if (f < 4 && mayusculas && plano == LETRAS) s = s.toUpperCase(java.util.Locale.ROOT);
            if (s.equals("espacio")) s = Idioma.t("espacio");
            boolean aqui = f == fila && k == columna;
            boolean puesta = (s.equals("⇧") && mayusculas) || (f == 4 && ((k == 0 && plano == LETRAS) || (k == 1 && plano == ARABE) || (k == 2 && plano == SIGNOS)));
            teclas[f][k].setText(s);
            teclas[f][k].setTextColor(aqui ? Estilo.FONDO : puesta ? Estilo.ACENTO : Estilo.TEXTO);
            teclas[f][k].setBackground(Estilo.caja(this, aqui ? Estilo.ACENTO : Estilo.FILA));
        }
    }

    private void pulsar() {
        InputConnection c = getCurrentInputConnection();
        if (c == null) return;
        if (fila == 4) switch (columna) {
            case 0: plano = LETRAS; break;
            case 1: plano = ARABE; break;
            case 2: plano = SIGNOS; break;
            case 3: c.commitText(" ", 1); break;
            case 4: borrar(); break;
            default: listo(); return;
        } else {
            String s = plano[fila][columna];
            if (s.equals("⇧")) mayusculas = !mayusculas;
            else {
                c.commitText(mayusculas && plano == LETRAS ? s.toUpperCase(java.util.Locale.ROOT) : s, 1);
                mayusculas = false;
            }
        }
        pintar();
    }

    private void borrar() {
        InputConnection c = getCurrentInputConnection();
        CharSequence sel = c.getSelectedText(0);
        if (sel != null && sel.length() > 0) c.commitText("", 1);
        else c.deleteSurroundingTextInCodePoints(1, 0);
    }

    private void listo() {
        EditorInfo i = getCurrentInputEditorInfo();
        int a = i == null ? 0 : i.imeOptions & EditorInfo.IME_MASK_ACTION;
        if (i != null && (i.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0 && a != EditorInfo.IME_ACTION_NONE && a != EditorInfo.IME_ACTION_UNSPECIFIED)
            getCurrentInputConnection().performEditorAction(a);
        else sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
        requestHideSelf(0);
    }

    @Override public boolean onKeyDown(int tecla, KeyEvent e) {
        if (panel == null || !isInputViewShown()) return super.onKeyDown(tecla, e);
        int largo = teclas[fila].length;
        switch (tecla) {
            case KeyEvent.KEYCODE_DPAD_LEFT: columna = (columna + largo - 1) % largo; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: columna = (columna + 1) % largo; break;
            case KeyEvent.KEYCODE_DPAD_UP: mover(-1); break;
            case KeyEvent.KEYCODE_DPAD_DOWN: mover(1); break;
            case KeyEvent.KEYCODE_DPAD_CENTER: pulsar(); return true;
            default: return super.onKeyDown(tecla, e);
        }
        pintar();
        return true;
    }

    @Override public boolean onKeyUp(int tecla, KeyEvent e) {
        if (panel != null && isInputViewShown() && tecla >= KeyEvent.KEYCODE_DPAD_UP && tecla <= KeyEvent.KEYCODE_DPAD_CENTER) return true;
        return super.onKeyUp(tecla, e);
    }

    /** La fila de abajo tiene menos teclas y más anchas: se pasa a la que queda debajo. */
    private void mover(int paso) {
        int nueva = (fila + paso + 5) % 5;
        if (fila < 4 && nueva == 4) {
            int k = 0;
            for (int x = ANCHOS[0]; columna >= x; x += ANCHOS[k]) k++;
            columna = k;
        } else if (fila == 4) { int x = 0; for (int k = 0; k < columna; k++) x += ANCHOS[k]; columna = x; }
        fila = nueva;
    }

    private int dp(int n) { return Estilo.dp(this, n); }
}
