package com.ayoubadoini.documind.ui;

import android.content.Context;
import android.os.Bundle;
import android.text.Html;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;

import androidx.appcompat.app.AppCompatActivity;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.PrefsManager;
import com.ayoubadoini.documind.util.ToastHelper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class AideActivity extends BaseActivity {
    /** Applique la langue preferee a la page d'aide locale. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base, new PrefsManager(base).getLanguage()));
    }

    /** Configure le WebView local sans autoriser de navigation externe. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_help);
        WebView webView = findViewById(R.id.helpWebView);
        ProgressBar progress = findViewById(R.id.helpProgress);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setLoadsImagesAutomatically(true);
        webView.getSettings().setBlockNetworkLoads(true);
        webView.setWebViewClient(new WebViewClient() {
            /** Conserve les pages d'aide dans l'application. */
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !request.getUrl().toString().startsWith("file:///android_asset/");
            }

            /** Masque le chargement une fois la page affichee. */
            @Override
            public void onPageFinished(WebView view, String url) {
                progress.setVisibility(android.view.View.GONE);
            }

            /** Signale les erreurs de chargement des contenus locaux. */
            @Override
            public void onReceivedError(WebView view, android.webkit.WebResourceRequest request,
                                        android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) {
                    progress.setVisibility(android.view.View.GONE);
                    ToastHelper.show(AideActivity.this, getString(R.string.help_loading_failed));
                }
            }
        });
        String language = new PrefsManager(this).getLanguage();
        String file = "ar".equals(language) ? "help_ar.html"
                : ("fr".equals(language) ? "help_fr.html" : "help.html");
        try {
            String html = readTemplate(file);
            int[] stringIds = {R.string.help_page_title, R.string.help_scan_title,
                    R.string.help_scan_body, R.string.help_review_title, R.string.help_review_body,
                    R.string.help_find_title, R.string.help_find_body, R.string.help_privacy_title,
                    R.string.help_privacy_body};
            String[] tokens = {"page_title", "scan_title", "scan_body", "review_title",
                    "review_body", "find_title", "find_body", "privacy_title", "privacy_body"};
            for (int i = 0; i < tokens.length; i++) {
                html = html.replace("{{" + tokens[i] + "}}",
                        Html.escapeHtml(getString(stringIds[i])));
            }
            webView.loadDataWithBaseURL("file:///android_asset/", html,
                    "text/html", "UTF-8", null);
        } catch (IOException exception) {
            progress.setVisibility(android.view.View.GONE);
            ToastHelper.show(this, getString(R.string.help_loading_failed));
        }
    }

    /** Lit un modele HTML local sans utiliser de reseau. */
    private String readTemplate(String fileName) throws IOException {
        try (InputStream input = getAssets().open(fileName);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toString(StandardCharsets.UTF_8.name());
        }
    }
}
