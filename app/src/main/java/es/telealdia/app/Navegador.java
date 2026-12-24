package es.telealdia.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

/** Página web sencilla, para las teles que no traen navegador. Solo https. */
public class Navegador extends Activity {
    private WebView web;
    private FrameLayout raiz;
    private View video;
    private WebChromeClient.CustomViewCallback alSalir;

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Idioma.envolver(c)); }

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Uri u = getIntent().getData();
        if (u == null || !"https".equals(u.getScheme())) { finish(); return; }
        raiz = new FrameLayout(this);
        raiz.setBackgroundColor(Color.BLACK);
        try { web = new WebView(this); }
        catch (RuntimeException e) { Idioma.aviso(this, "Esta tele no puede abrir páginas web.", Toast.LENGTH_LONG); finish(); return; }
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setUseWideViewPort(true);
        web.getSettings().setLoadWithOverviewMode(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                // Fuera de https no se sigue: ni otras apps ni páginas sin cifrar.
                return !"https".equals(r.getUrl().getScheme());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View v, CustomViewCallback c) {
                video = v;
                alSalir = c;
                raiz.addView(v, new FrameLayout.LayoutParams(-1, -1));
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }

            @Override public void onHideCustomView() {
                if (video != null) raiz.removeView(video);
                video = null;
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                web.requestFocus();
            }

            @Override public Bitmap getDefaultVideoPoster() { return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888); }
        });
        raiz.addView(web, new FrameLayout.LayoutParams(-1, -1));
        setContentView(raiz);
        web.loadUrl(u.toString());
        web.requestFocus();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (video != null && alSalir != null) alSalir.onCustomViewHidden();
        else if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override protected void onPause() {
        if (web != null) web.onPause();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override protected void onDestroy() {
        if (web != null) { raiz.removeAllViews(); web.destroy(); }
        super.onDestroy();
    }
}
