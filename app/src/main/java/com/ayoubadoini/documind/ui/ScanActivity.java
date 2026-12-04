package com.ayoubadoini.documind.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.adapter.PageAdapter;
import com.ayoubadoini.documind.util.Constants;
import com.ayoubadoini.documind.util.FileHelper;
import com.ayoubadoini.documind.util.ToastHelper;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning;
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult;
import com.google.android.gms.tasks.Task;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class ScanActivity extends BaseActivity {
    private final List<String> pageFiles = new ArrayList<>();
    private PageAdapter pageAdapter;
    private ActivityResultLauncher<IntentSenderRequest> scannerLauncher;
    private ActivityResultLauncher<String> galleryLauncher;
    private ActivityResultLauncher<Intent> resultLauncher;
    private boolean documentSaved;

    /** Configure les lanceurs de scanner, galerie et OCR. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);
        RecyclerView pages = findViewById(R.id.pageRecycler);
        pages.setLayoutManager(new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false));
        pageAdapter = new PageAdapter(this);
        pages.setAdapter(pageAdapter);
        findViewById(R.id.readTextButton).setEnabled(false);
        scannerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(), result -> {
                    if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                        ToastHelper.show(this, getString(R.string.scan_canceled));
                        return;
                    }
                    GmsDocumentScanningResult scanResult =
                            GmsDocumentScanningResult.fromActivityResultIntent(result.getData());
                    if (scanResult == null || scanResult.getPages() == null) {
                        ToastHelper.show(this, getString(R.string.scan_failed));
                        return;
                    }
                    for (GmsDocumentScanningResult.Page page : scanResult.getPages()) {
                        addPage(page.getImageUri());
                    }
                    updatePages();
                });
        galleryLauncher = registerForActivityResult(new ActivityResultContracts.GetMultipleContents(),
                this::onGallerySelected);
        resultLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        documentSaved = true;
                        finish();
                    }
                });
        findViewById(R.id.readTextButton).setOnClickListener(view -> readText());
        findViewById(R.id.galleryButton).setOnClickListener(view -> galleryLauncher.launch("image/*"));
        if (savedInstanceState != null) {
            ArrayList<String> restoredPages = savedInstanceState.getStringArrayList("page_files");
            if (restoredPages != null) pageFiles.addAll(restoredPages);
            updatePages();
        } else if (getIntent().getBooleanExtra("import_only", false)) {
            galleryLauncher.launch("image/*");
        } else {
            launchScanner();
        }
    }

    /** Lance le scanner de documents Google Play Services. */
    private void launchScanner() {
        GmsDocumentScannerOptions options = new GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setPageLimit(5)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build();
        Task<android.content.IntentSender> task = GmsDocumentScanning.getClient(options)
                .getStartScanIntent(this);
        task.addOnSuccessListener(sender -> scannerLauncher.launch(
                new IntentSenderRequest.Builder(sender).build()));
        task.addOnFailureListener(error ->
                ToastHelper.show(this, getString(R.string.scan_failed)));
    }

    /** Copie chaque URI de la selection vers le stockage prive. */
    private void onGallerySelected(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) return;
        for (Uri uri : uris) addPage(uri);
        updatePages();
    }

    /** Copie une image choisie sans conserver de permission publique. */
    private void addPage(Uri uri) {
        try {
            pageFiles.add(FileHelper.copyUriToPrivateStorage(this, uri));
        } catch (IOException exception) {
            ToastHelper.show(this, getString(R.string.image_import_failed));
        }
    }

    /** Actualise les miniatures et l'action de lecture. */
    private void updatePages() {
        pageAdapter.submitList(pageFiles);
        findViewById(R.id.readTextButton).setEnabled(!pageFiles.isEmpty());
        findViewById(R.id.scanEmptyState).setVisibility(
                pageFiles.isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    /** Ouvre la revue OCR avec les noms de fichiers prives. */
    private void readText() {
        if (pageFiles.isEmpty()) {
            ToastHelper.show(this, getString(R.string.no_pages));
            return;
        }
        Intent intent = new Intent(this, ResultActivity.class);
        intent.putStringArrayListExtra(Constants.EXTRA_PAGE_FILES, new ArrayList<>(pageFiles));
        resultLauncher.launch(intent);
    }

    /** Conserve les noms des pages privees lors d'une rotation. */
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putStringArrayList("page_files", new ArrayList<>(pageFiles));
        super.onSaveInstanceState(outState);
    }

    /** Supprime les pages temporaires si elles n'ont pas ete enregistrees. */
    @Override
    protected void onDestroy() {
        if (!documentSaved && !isChangingConfigurations()) {
            for (String fileName : pageFiles) FileHelper.deletePrivateFile(this, fileName);
        }
        super.onDestroy();
    }
}
