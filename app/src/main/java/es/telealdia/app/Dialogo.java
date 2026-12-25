package es.telealdia.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

/** Ventana con los colores y la letra de la app, sus textos traducidos y la dirección del idioma elegido. */
final class Dialogo {
    private final Context c;
    private final AlertDialog.Builder b;
    private boolean[] marcadas;
    private DialogInterface.OnMultiChoiceClickListener alMarcar;

    Dialogo(Context c) {
        this.c = c;
        b = new AlertDialog.Builder(c);
    }

    Dialogo setTitle(String t) {
        if (t == null) return this;
        TextView v = new TextView(c);
        v.setText(Idioma.t(t));
        v.setTextSize(20);
        v.setTextColor(Estilo.TEXTO);
        v.setTypeface(Estilo.letra(c, true));
        v.setPadding(dp(26), dp(18), dp(26), dp(4));
        v.setMaxLines(2);
        v.setEllipsize(TextUtils.TruncateAt.END);
        Idioma.orientar(v);
        b.setCustomTitle(v);
        return this;
    }

    Dialogo setView(View v) { b.setView(v); return this; }

    Dialogo setItems(String[] textos, DialogInterface.OnClickListener l) {
        String[] t = new String[textos.length];
        for (int i = 0; i < t.length; i++) t[i] = Idioma.t(textos[i]);
        b.setAdapter(new Filas(t, null), l);
        return this;
    }

    /** Los textos son nombres propios: no se traducen. Pulsar marca o desmarca y la ventana sigue abierta. */
    Dialogo setMultiChoiceItems(String[] textos, boolean[] marcadas, DialogInterface.OnMultiChoiceClickListener l) {
        this.marcadas = marcadas;
        alMarcar = l;
        b.setAdapter(new Filas(textos, marcadas), null);
        return this;
    }

    Dialogo setPositiveButton(String t, DialogInterface.OnClickListener l) { b.setPositiveButton(Idioma.t(t), l); return this; }

    Dialogo setNegativeButton(String t, DialogInterface.OnClickListener l) { b.setNegativeButton(Idioma.t(t), l); return this; }

    Dialogo setNeutralButton(String t, DialogInterface.OnClickListener l) { b.setNeutralButton(Idioma.t(t), l); return this; }

    AlertDialog create() {
        final AlertDialog d = b.create();
        d.create();
        Idioma.orientar(d.getWindow().getDecorView());
        GradientDrawable caja = Estilo.caja(c, Estilo.PANEL);
        caja.setCornerRadius(dp(18));
        caja.setStroke(Math.max(1, dp(1)), Estilo.FOCO);
        d.getWindow().setBackgroundDrawable(caja);
        d.getWindow().setDimAmount(.72f);
        d.getWindow().setLayout(dp(480), -2);
        final ListView l = d.getListView();
        if (l != null) {
            l.setDivider(null);
            l.setPadding(dp(14), dp(8), dp(14), dp(12));
            l.setClipToPadding(false);
            // La marca del foco va dentro de un margen para que no se pegue a las filas vecinas.
            GradientDrawable foco = Estilo.caja(c, Estilo.FOCO);
            foco.setStroke(dp(2), Estilo.ACENTO);
            LayerDrawable s = new LayerDrawable(new android.graphics.drawable.Drawable[] {foco});
            s.setLayerInset(0, 0, dp(1), 0, dp(1));
            l.setSelector(s);
            if (marcadas != null) l.setOnItemClickListener((p, v, n, id) -> {
                marcadas[n] = !marcadas[n];
                alMarcar.onClick(d, n, marcadas[n]);
                ((BaseAdapter) l.getAdapter()).notifyDataSetChanged();
            });
        }
        for (int cual : new int[] {AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
            Button v = d.getButton(cual);
            if (v == null || TextUtils.isEmpty(v.getText())) continue;
            v.setAllCaps(false);
            v.setTextSize(16);
            v.setTypeface(Estilo.letra(c, cual == AlertDialog.BUTTON_POSITIVE));
            v.setTextColor(Estilo.TEXTO);
            v.setStateListAnimator(null);
            v.setPadding(dp(20), 0, dp(20), 0);
            v.setMinHeight(0);
            v.setMinimumHeight(0);
            v.setBackground(Estilo.fondo(c, Estilo.FILA, Estilo.FOCO, Estilo.ACENTO));
            ViewGroup.MarginLayoutParams p = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            p.height = dp(40);
            p.topMargin = p.bottomMargin = 0;
            p.setMarginStart(dp(6));
            p.setMarginEnd(dp(6));
            v.setLayoutParams(p);
            // Android solo reserva para los botones el alto mínimo de su barra: si no llega, los corta.
            View barra = (View) v.getParent();
            barra.setPadding(dp(14), dp(6), dp(14), dp(14));
            barra.setMinimumHeight(dp(60));
        }
        final View todo = d.getWindow().getDecorView();
        campos(todo);
        // Siempre hay algo elegido al abrirse, también si alguien usó antes un ratón o un mando con puntero.
        todo.post(() -> {
            if (todo.findFocus() != null && !todo.isInTouchMode()) return;
            View v = l != null ? l : primero(todo);
            if (v != null) v.requestFocusFromTouch();
        });
        return d;
    }

    AlertDialog show() {
        AlertDialog d = create();
        d.show();
        return d;
    }

    private static View primero(View v) {
        if (v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof EditText || v instanceof Button) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View x = primero(((ViewGroup) v).getChildAt(i));
            if (x != null) return x;
        }
        return null;
    }

    /** Los cuadros de texto, con caja en vez de la raya de Android. */
    private void campos(View v) {
        if (v instanceof EditText) {
            EditText e = (EditText) v;
            e.setTextColor(Estilo.TEXTO);
            e.setHintTextColor(Estilo.SUAVE);
            e.setTextSize(18);
            e.setPadding(dp(14), dp(8), dp(14), dp(8));
            GradientDrawable g = Estilo.caja(c, Estilo.FILA);
            g.setStroke(dp(2), Estilo.ACENTO);
            e.setBackground(g);
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) campos(g.getChildAt(i));
        }
    }

    private int dp(int n) { return Estilo.dp(c, n); }

    private final class Filas extends BaseAdapter {
        private final String[] textos;
        private final boolean[] si;

        Filas(String[] textos, boolean[] si) { this.textos = textos; this.si = si; }

        @Override public int getCount() { return textos.length; }

        @Override public Object getItem(int n) { return textos[n]; }

        @Override public long getItemId(int n) { return n; }

        @Override public View getView(int n, View antes, ViewGroup padre) {
            TextView v = antes instanceof TextView ? (TextView) antes : new TextView(c);
            if (antes == null) {
                v.setTextSize(17);
                v.setTextColor(Estilo.TEXTO);
                v.setPadding(dp(14), dp(8), dp(14), dp(8));
                v.setGravity(Gravity.CENTER_VERTICAL);
                v.setMaxLines(2);
                v.setEllipsize(TextUtils.TruncateAt.END);
                Idioma.orientar(v);
            }
            v.setText(textos[n]);
            if (si != null) {
                v.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_marca, 0, 0, 0);
                v.setCompoundDrawablePadding(dp(12));
                v.setCompoundDrawableTintList(ColorStateList.valueOf(si[n] ? Estilo.ACENTO : Estilo.FILA));
                v.setTextColor(si[n] ? Estilo.ACENTO : Estilo.TEXTO);
                v.setContentDescription(textos[n] + (si[n] ? Idioma.t(", elegido") : ""));
            }
            return v;
        }
    }
}
