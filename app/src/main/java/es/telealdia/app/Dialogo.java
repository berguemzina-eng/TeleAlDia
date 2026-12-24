package es.telealdia.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;

/** Ventana con sus textos traducidos y en la dirección del idioma elegido. */
final class Dialogo {
    private final AlertDialog.Builder b;

    Dialogo(Context c) { b = new AlertDialog.Builder(c); }

    Dialogo setTitle(String t) { b.setTitle(Idioma.t(t)); return this; }

    Dialogo setView(View v) { b.setView(v); return this; }

    Dialogo setItems(String[] textos, DialogInterface.OnClickListener l) {
        String[] t = new String[textos.length];
        for (int i = 0; i < t.length; i++) t[i] = Idioma.t(textos[i]);
        b.setItems(t, l);
        return this;
    }

    Dialogo setMultiChoiceItems(String[] textos, boolean[] marcadas, DialogInterface.OnMultiChoiceClickListener l) {
        b.setMultiChoiceItems(textos, marcadas, l);
        return this;
    }

    Dialogo setPositiveButton(String t, DialogInterface.OnClickListener l) { b.setPositiveButton(Idioma.t(t), l); return this; }

    Dialogo setNegativeButton(String t, DialogInterface.OnClickListener l) { b.setNegativeButton(Idioma.t(t), l); return this; }

    Dialogo setNeutralButton(String t, DialogInterface.OnClickListener l) { b.setNeutralButton(Idioma.t(t), l); return this; }

    AlertDialog create() {
        AlertDialog d = b.create();
        Idioma.orientar(d.getWindow().getDecorView());
        return d;
    }

    AlertDialog show() {
        AlertDialog d = create();
        d.show();
        return d;
    }
}
