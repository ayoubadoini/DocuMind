package com.ayoubadoini.documind.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.data.DocuMindDb;
import com.ayoubadoini.documind.ml.EntityHelper;
import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.util.Constants;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.PrefsManager;
import com.ayoubadoini.documind.util.ToastHelper;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class CodeScanActivity extends BaseActivity {
    private String scannedValue;

    /** Applique la langue preferee a l'ecran de scan de code. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base, new PrefsManager(base).getLanguage()));
    }

    /** Lance le scanner Google Play Services avec tous les formats de code. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        GmsBarcodeScannerOptions options = new GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                .enableAutoZoom()
                .build();
        GmsBarcodeScanning.getClient(this, options).startScan()
                .addOnSuccessListener(barcode -> showCode(barcode.getRawValue()))
                .addOnFailureListener(error -> {
                    ToastHelper.show(this, getString(R.string.code_scan_failed));
                    finish();
                })
                .addOnCanceledListener(() -> {
                    ToastHelper.show(this, getString(R.string.scan_canceled));
                    finish();
                });
    }

    /** Affiche les actions disponibles pour la valeur scannee. */
    private void showCode(String value) {
        if (value == null || value.trim().isEmpty()) {
            ToastHelper.show(this, getString(R.string.code_empty));
            finish();
            return;
        }
        scannedValue = EntityHelper.maskPaymentCards(value.trim(),
                getString(R.string.masked_sensitive_value));
        java.util.ArrayList<String> labels = new java.util.ArrayList<>();
        java.util.ArrayList<Integer> actions = new java.util.ArrayList<>();
        labels.add(getString(R.string.code_copy));
        actions.add(0);
        if (isUrl(scannedValue)) {
            labels.add(getString(R.string.code_open));
            actions.add(1);
        }
        if (scannedValue.matches("(?<!\\w)\\+?[0-9][0-9 ()-]{6,}[0-9]")) {
            labels.add(getString(R.string.code_dial));
            actions.add(2);
        }
        labels.add(getString(R.string.code_save));
        actions.add(3);
        new AlertDialog.Builder(this).setTitle(scannedValue)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    int action = actions.get(which);
                    if (action == 0) copyValue();
                    else if (action == 1) openUrl();
                    else if (action == 2) dialNumber();
                    else saveAsDocument();
                })
                .setOnCancelListener(dialog -> finish()).show();
    }

    /** Verifie si la valeur peut etre ouverte comme URL. */
    private boolean isUrl(String value) {
        return value.matches("(?i)^(https?://|www\\.)\\S+$");
    }

    /** Copie la valeur du code dans le presse-papiers. */
    private void copyValue() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), scannedValue));
        ToastHelper.show(this, getString(R.string.copied));
        finish();
    }

    /** Ouvre le lien via une intention implicite. */
    private void openUrl() {
        String url = scannedValue.startsWith("http") ? scannedValue : "https://" + scannedValue;
        launchImplicit(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }

    /** Ouvre le composeur sans lancer d'appel automatiquement. */
    private void dialNumber() {
        launchImplicit(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(scannedValue))));
    }

    /** Lance une intention implicite ou signale l'absence d'application. */
    private void launchImplicit(Intent intent) {
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException exception) {
            ToastHelper.show(this, getString(R.string.open_failed));
        }
        finish();
    }

    /** Enregistre la valeur comme document texte dans la categorie Autre. */
    private void saveAsDocument() {
        DocuMindDb database = new DocuMindDb(this);
        String date = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(new Date());
        Document document = new Document(0, getString(R.string.code_document_title), 6,
                "und", scannedValue, "", 0, date, false);
        long id = database.insertDocument(document, java.util.Collections.emptyList());
        Document saved = database.getDocument((int) id);
        ToastHelper.show(this, getString(R.string.code_saved));
        startActivity(new Intent(this, DocDetailActivity.class)
                .putExtra(Constants.EXTRA_DOCUMENT, saved));
        database.close();
        finish();
    }
}
