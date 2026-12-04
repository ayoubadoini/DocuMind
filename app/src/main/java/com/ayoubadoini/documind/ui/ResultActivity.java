package com.ayoubadoini.documind.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextWatcher;
import android.text.Editable;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.adapter.PageAdapter;
import com.ayoubadoini.documind.data.DocuMindDb;
import com.ayoubadoini.documind.ml.CategorySuggester;
import com.ayoubadoini.documind.ml.EntityHelper;
import com.ayoubadoini.documind.ml.FaceHelper;
import com.ayoubadoini.documind.ml.LanguageHelper;
import com.ayoubadoini.documind.ml.OcrHelper;
import com.ayoubadoini.documind.model.Categorie;
import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.util.Constants;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.ToastHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ResultActivity extends BaseActivity {
    private DocuMindDb database;
    private OcrHelper ocrHelper;
    private LanguageHelper languageHelper;
    private FaceHelper faceHelper;
    private EditText titleInput;
    private EditText textInput;
    private Spinner languageSpinner;
    private Spinner categorySpinner;
    private android.view.View progress;
    private ArrayList<String> pageFiles;
    private List<Categorie> categories;
    private int suggestedCategoryId = 6;
    private boolean typedMode;
    private boolean maskingText;
    private final android.os.Handler languageHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable delayedLanguageCheck = () -> detectLanguage(textInput.getText().toString());

    /** Applique la langue de l'application avant l'inflation. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base,
                new com.ayoubadoini.documind.util.PrefsManager(base).getLanguage()));
    }

    /** Masque les numeros susceptibles d'etre des cartes de paiement. */
    private String maskSensitive(String text) {
        return EntityHelper.maskPaymentCards(text, getString(R.string.masked_sensitive_value));
    }

    /** Configure les champs, lance OCR et propose langue et categorie. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);
        database = new DocuMindDb(this);
        ocrHelper = new OcrHelper(this);
        languageHelper = new LanguageHelper();
        titleInput = findViewById(R.id.documentTitle);
        textInput = findViewById(R.id.documentText);
        languageSpinner = findViewById(R.id.languageSpinner);
        categorySpinner = findViewById(R.id.categorySpinner);
        progress = findViewById(R.id.loadingOverlay);
        pageFiles = getIntent().getStringArrayListExtra(Constants.EXTRA_PAGE_FILES);
        if (pageFiles == null) pageFiles = new ArrayList<>();
        typedMode = pageFiles.isEmpty();
        setupPagePreview();
        setupSpinners();
        titleInput.setText(getString(R.string.document_title_default,
                new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date())));
        String typedText = getIntent().getStringExtra(Constants.EXTRA_TYPED_TEXT);
        if (savedInstanceState != null) {
            titleInput.setText(savedInstanceState.getString("title", titleInput.getText().toString()));
            textInput.setText(maskSensitive(savedInstanceState.getString("text", "")));
            applyLanguage(savedInstanceState.getString("language", "en"));
            int categoryId = savedInstanceState.getInt("category", 6);
            for (int i = 0; i < categories.size(); i++) {
                if (categories.get(i).getId() == categoryId) categorySpinner.setSelection(i);
            }
        } else if (typedText != null) {
            textInput.setText(maskSensitive(typedText));
            if (!typedText.trim().isEmpty()) detectLanguage(typedText);
        } else if (!pageFiles.isEmpty()) {
            progress.setVisibility(android.view.View.VISIBLE);
            recognizePage(0, new StringBuilder());
        } else {
            ToastHelper.show(this, getString(R.string.no_pages));
        }
        findViewById(R.id.saveDocumentButton).setOnClickListener(view -> saveDocument());
        findViewById(R.id.cancelDocumentButton).setOnClickListener(view -> confirmCancel());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            /** Confirme l'abandon lors du retour systeme. */
            @Override
            public void handleOnBackPressed() {
                confirmCancel();
            }
        });
        addValidationClearers();
        textInput.addTextChangedListener(new TextWatcher() {
            /** Aucun traitement avant la modification. */
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            /** Detecte la langue apres une courte pause lors de la saisie manuelle. */
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (typedMode && s.length() >= 15) {
                    languageHandler.removeCallbacks(delayedLanguageCheck);
                    languageHandler.postDelayed(delayedLanguageCheck, 600);
                }
            }
            /** Aucun traitement apres la saisie. */
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    /** Affiche les pages importees avec des apercus echantillonnes en arriere-plan. */
    private void setupPagePreview() {
        RecyclerView preview = findViewById(R.id.resultPagesRecycler);
        preview.setLayoutManager(new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false));
        PageAdapter adapter = new PageAdapter(this);
        preview.setAdapter(adapter);
        adapter.submitList(pageFiles);
        preview.setVisibility(pageFiles.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
    }

    /** Cree les choix de langue et de categorie depuis les ressources et SQLite. */
    private void setupSpinners() {
        ArrayAdapter<CharSequence> languages = ArrayAdapter.createFromResource(this,
                R.array.document_language_names, android.R.layout.simple_spinner_item);
        languages.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        languageSpinner.setAdapter(languages);
        categories = database.getCategories();
        List<String> names = new ArrayList<>();
        for (Categorie category : categories) names.add(category.getNom());
        ArrayAdapter<String> categoryAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, names);
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categorySpinner.setAdapter(categoryAdapter);
    }

    /** Reconnait une page et poursuit sur la suivante sans bloquer l'ecran. */
    private void recognizePage(int index, StringBuilder combined) {
        if (index >= pageFiles.size()) {
            progress.setVisibility(android.view.View.GONE);
            String text = combined.toString().trim();
            textInput.setText(text);
            if (text.isEmpty()) {
                applyLanguage("und");
                suggestCategory(text, false);
                showOcrNotice();
            } else {
                detectLanguage(text);
            }
            return;
        }
        ocrHelper.recognizeFile(pageFiles.get(index), new OcrHelper.Callback() {
            /** Ajoute le resultat reconnu et lit la page suivante. */
            @Override
            public void onSuccess(String text) {
                if (isFinishing() || isDestroyed()) return;
                if (!text.trim().isEmpty()) combined.append(text).append('\n');
                recognizePage(index + 1, combined);
            }

            /** Signale l'erreur OCR et poursuit les autres pages. */
            @Override
            public void onFailure(Exception exception) {
                if (isFinishing() || isDestroyed()) return;
                ToastHelper.show(ResultActivity.this, getString(R.string.ocr_failed));
                recognizePage(index + 1, combined);
            }
        });
    }

    /** Detecte la langue, actualise le spinner et propose une categorie. */
    private void detectLanguage(String text) {
        if (text == null || text.trim().isEmpty()) {
            if (languageSpinner != null) applyLanguage("und");
            if (categories != null) suggestCategory(text, false);
            return;
        }
        progress.setVisibility(android.view.View.VISIBLE);
        languageHelper.identify(text, new LanguageHelper.Callback() {
            /** Applique la langue detectee et lance la suggestion de categorie. */
            @Override
            public void onSuccess(String code) {
                if (isFinishing() || isDestroyed()) return;
                progress.setVisibility(android.view.View.GONE);
                applyLanguage(code);
                suggestCategory(text, false);
                if ("ar".equals(code)) showOcrNotice();
            }

            /** Signale l'echec et conserve la valeur de langue inconnue. */
            @Override
            public void onFailure(Exception exception) {
                if (isFinishing() || isDestroyed()) return;
                progress.setVisibility(android.view.View.GONE);
                ToastHelper.show(ResultActivity.this, getString(R.string.language_failed));
                applyLanguage("und");
                suggestCategory(text, false);
            }
        });
    }

    /** Selectionne le code de langue correspondant au spinner. */
    private void applyLanguage(String code) {
        String[] codes = getResources().getStringArray(R.array.document_language_codes);
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equals(code)) {
                languageSpinner.setSelection(i);
                return;
            }
        }
    }

    /** Calcule la categorie puis privilegie Identite si une seule face est detectee. */
    private void suggestCategory(String text, boolean exactlyOneFace) {
        String language = selectedLanguage();
        suggestedCategoryId = CategorySuggester.suggestCategoryId(this, text, language, exactlyOneFace);
        for (int i = 0; i < categories.size(); i++) {
            if (categories.get(i).getId() == suggestedCategoryId) {
                categorySpinner.setSelection(i);
                break;
            }
        }
        if (!pageFiles.isEmpty()) {
            if (faceHelper == null) faceHelper = new FaceHelper(this);
            progress.setVisibility(android.view.View.VISIBLE);
            faceHelper.countFaces(pageFiles.get(0), new FaceHelper.Callback() {
                /** Priorise la categorie Identite lorsqu'une seule face est detectee. */
                @Override
                public void onSuccess(int faceCount) {
                    if (isFinishing() || isDestroyed()) return;
                    progress.setVisibility(android.view.View.GONE);
                    if (faceCount == 1) {
                        suggestedCategoryId = CategorySuggester.suggestCategoryId(
                                ResultActivity.this, text, language, true);
                        for (int i = 0; i < categories.size(); i++) {
                            if (categories.get(i).getId() == suggestedCategoryId) {
                                categorySpinner.setSelection(i);
                                break;
                            }
                        }
                    }
                }

                /** Garde la suggestion textuelle si la detection de visage echoue. */
                @Override
                public void onFailure(Exception exception) {
                    if (isFinishing() || isDestroyed()) return;
                    progress.setVisibility(android.view.View.GONE);
                    ToastHelper.show(ResultActivity.this, getString(R.string.face_detection_failed));
                }
            });
        }
    }

    /** Ouvre un avertissement lisible lorsque l'OCR ne fournit pas de texte. */
    private void showOcrNotice() {
        new AlertDialog.Builder(this).setTitle(R.string.ocr_empty_title)
                .setMessage(R.string.ocr_empty_message)
                .setPositiveButton(R.string.yes, (dialog, which) -> textInput.requestFocus()).show();
    }

    /** Valide puis enregistre le document et ses pages privees. */
    private void saveDocument() {
        String title = titleInput.getText().toString().trim();
        String text = maskSensitive(textInput.getText().toString().trim());
        if (title.isEmpty()) {
            titleInput.setError(getString(R.string.error_title_required));
            titleInput.requestFocus();
            return;
        }
        if (text.isEmpty()) {
            textInput.setError(getString(R.string.error_text_required));
            textInput.requestFocus();
            return;
        }
        int categoryId = categories.get(categorySpinner.getSelectedItemPosition()).getId();
        String date = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(new Date());
        Document document = new Document(0, title, categoryId, selectedLanguage(),
                text, "", pageFiles.size(), date, false);
        long id = database.insertDocument(document, pageFiles);
        Document saved = database.getDocument((int) id);
        SuccessDialogHelper.show(this, getString(R.string.document_saved), () -> {
            setResult(RESULT_OK);
            startActivity(new Intent(this, DocDetailActivity.class)
                    .putExtra(Constants.EXTRA_DOCUMENT, saved));
            finish();
        });
    }

    /** Retourne le code choisi manuellement dans le spinner. */
    private String selectedLanguage() {
        return getResources().getStringArray(R.array.document_language_codes)[languageSpinner.getSelectedItemPosition()];
    }

    /** Demande confirmation avant d'abandonner la saisie. */
    private void confirmCancel() {
        new AlertDialog.Builder(this).setTitle(R.string.cancel_edit_title)
                .setMessage(R.string.cancel_edit_message)
                .setNegativeButton(R.string.no, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.yes, (dialog, which) -> finish()).show();
    }

    /** Efface les erreurs de saisie des que l'utilisateur modifie un champ. */
    private void addValidationClearers() {
        TextWatcher watcher = new TextWatcher() {
            /** Ne modifie pas le contenu avant la saisie. */
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            /** Efface l'erreur apres toute correction. */
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                titleInput.setError(null);
                textInput.setError(null);
            }
            /** Aucun traitement apres la saisie. */
            @Override public void afterTextChanged(Editable s) { }
        };
        titleInput.addTextChangedListener(watcher);
        textInput.addTextChangedListener(watcher);
        textInput.addTextChangedListener(new TextWatcher() {
            /** Aucun traitement avant la modification. */
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            /** Aucun traitement dans la phase de modification. */
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            /** Masque automatiquement les longues suites de chiffres sensibles. */
            @Override public void afterTextChanged(Editable editable) {
                if (maskingText) return;
                String original = editable.toString();
                String masked = maskSensitive(original);
                if (!masked.equals(original)) {
                    maskingText = true;
                    textInput.setText(masked);
                    textInput.setSelection(masked.length());
                    maskingText = false;
                }
            }
        });
    }

    /** Sauvegarde les champs editables pendant une rotation. */
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putString("title", titleInput.getText().toString());
        outState.putString("text", maskSensitive(textInput.getText().toString()));
        outState.putString("language", selectedLanguage());
        if (categorySpinner.getSelectedItemPosition() >= 0) {
            outState.putInt("category", categories.get(categorySpinner.getSelectedItemPosition()).getId());
        }
        super.onSaveInstanceState(outState);
    }

    /** Libere les clients ML Kit associes a l'activite. */
    @Override
    protected void onDestroy() {
        languageHandler.removeCallbacks(delayedLanguageCheck);
        if (ocrHelper != null) ocrHelper.close();
        if (languageHelper != null) languageHelper.close();
        if (faceHelper != null) faceHelper.close();
        if (database != null) database.close();
        super.onDestroy();
    }
}
