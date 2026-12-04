package com.ayoubadoini.documind.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.ml.LanguageHelper;
import com.ayoubadoini.documind.ml.TranslationHelper;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.PrefsManager;
import com.ayoubadoini.documind.util.ToastHelper;

public class TranslateActivity extends BaseActivity {
    private EditText input;
    private TextView output;
    private TextView counter;
    private android.view.View progress;
    private Spinner sourceSpinner;
    private Spinner targetSpinner;
    private TranslationHelper translationHelper;
    private LanguageHelper languageHelper;
    private int requestId;

    /** Applique la langue preferee a l'ecran de traduction. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base, new PrefsManager(base).getLanguage()));
    }

    /** Prepare les langues, le compteur et les actions de traduction. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_translate);
        input = findViewById(R.id.translationInput);
        output = findViewById(R.id.translationOutput);
        counter = findViewById(R.id.characterCounter);
        progress = findViewById(R.id.loadingOverlay);
        sourceSpinner = findViewById(R.id.translationSource);
        targetSpinner = findViewById(R.id.translationTarget);
        setupLanguageSpinners();
        input.addTextChangedListener(new TextWatcher() {
            /** Aucun traitement avant la modification. */
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            /** Actualise le compteur de caracteres. */
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                counter.setText(getString(R.string.character_count, s.length()));
                input.setError(null);
                output.setText("");
                setResultActions(false);
                requestId++;
                if (translationHelper != null) {
                    translationHelper.close();
                    translationHelper = null;
                }
                if (languageHelper != null) {
                    languageHelper.close();
                    languageHelper = null;
                }
                progress.setVisibility(android.view.View.GONE);
                findViewById(R.id.translateNowButton).setEnabled(true);
            }
            /** Aucun traitement apres la modification. */
            @Override public void afterTextChanged(Editable s) { }
        });
        findViewById(R.id.swapLanguages).setOnClickListener(view -> swapLanguages());
        findViewById(R.id.translateNowButton).setOnClickListener(view -> confirmTranslation());
        findViewById(R.id.copyTranslationButton).setOnClickListener(view -> copyTranslation());
        findViewById(R.id.shareTranslationButton).setOnClickListener(view -> shareTranslation());
        findViewById(R.id.copyTranslationButton).setEnabled(false);
        findViewById(R.id.shareTranslationButton).setEnabled(false);
        counter.setText(getString(R.string.character_count, 0));
    }

    /** Charge les choix localises et la langue cible preferee. */
    private void setupLanguageSpinners() {
        ArrayAdapter<CharSequence> source = ArrayAdapter.createFromResource(this,
                R.array.translation_source_names, android.R.layout.simple_spinner_item);
        source.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sourceSpinner.setAdapter(source);
        ArrayAdapter<CharSequence> target = ArrayAdapter.createFromResource(this,
                R.array.language_names, android.R.layout.simple_spinner_item);
        target.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        targetSpinner.setAdapter(target);
        String preferred = new PrefsManager(this).getTargetLanguage();
        String[] codes = getResources().getStringArray(R.array.language_codes);
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equals(preferred)) targetSpinner.setSelection(i);
        }
    }

    /** Intervertit les codes source et cible dans les deux menus. */
    private void swapLanguages() {
        String[] sources = getResources().getStringArray(R.array.translation_source_codes);
        String[] targets = getResources().getStringArray(R.array.language_codes);
        String source = sources[sourceSpinner.getSelectedItemPosition()];
        String target = targets[targetSpinner.getSelectedItemPosition()];
        int sourceIndex = 0;
        for (int i = 0; i < sources.length; i++) if (sources[i].equals(target)) sourceIndex = i;
        int targetIndex = 0;
        for (int i = 0; i < targets.length; i++) if (targets[i].equals(source)) targetIndex = i;
        sourceSpinner.setSelection(sourceIndex);
        targetSpinner.setSelection(targetIndex);
    }

    /** Demande confirmation avant le telechargement hors ligne du modele. */
    private void confirmTranslation() {
        if (input.getText().toString().trim().isEmpty()) {
            input.setError(getString(R.string.translation_empty));
            input.requestFocus();
            return;
        }
        new AlertDialog.Builder(this).setTitle(R.string.translation_download_title)
                .setMessage(R.string.translation_download_message)
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.translate, (dialog, which) -> beginTranslation())
                .show();
    }

    /** Detecte la source automatique puis instancie le traducteur local. */
    private void beginTranslation() {
        findViewById(R.id.translateNowButton).setEnabled(false);
        int activeRequest = ++requestId;
        String source = getResources().getStringArray(R.array.translation_source_codes)
                [sourceSpinner.getSelectedItemPosition()];
        String target = getResources().getStringArray(R.array.language_codes)
                [targetSpinner.getSelectedItemPosition()];
        if ("auto".equals(source)) {
            LanguageHelper activeLanguageHelper = new LanguageHelper();
            languageHelper = activeLanguageHelper;
            progress.setVisibility(android.view.View.VISIBLE);
            setResultActions(false);
            activeLanguageHelper.identify(input.getText().toString(), new LanguageHelper.Callback() {
                /** Lance le traducteur lorsque la langue est reconnue. */
                @Override public void onSuccess(String language) {
                    if (activeRequest != requestId || isFinishing() || isDestroyed()) return;
                    activeLanguageHelper.close();
                    languageHelper = null;
                    translateText(language, target, activeRequest);
                }
                /** Signale l'echec de detection. */
                @Override public void onFailure(Exception exception) {
                    if (activeRequest != requestId || isFinishing() || isDestroyed()) return;
                    progress.setVisibility(android.view.View.GONE);
                    findViewById(R.id.translateNowButton).setEnabled(true);
                    activeLanguageHelper.close();
                    languageHelper = null;
                    ToastHelper.show(TranslateActivity.this, getString(R.string.language_failed));
                }
            });
        } else translateText(source, target, activeRequest);
    }

    /** Telecharge le modele requis puis affiche la traduction. */
    private void translateText(String source, String target, int activeRequest) {
        if ("und".equals(source)) {
            progress.setVisibility(android.view.View.GONE);
            findViewById(R.id.translateNowButton).setEnabled(true);
            ToastHelper.show(this, getString(R.string.language_failed));
            return;
        }
        if (source.equals(target)) {
            output.setText(input.getText().toString());
            setResultActions(true);
            progress.setVisibility(android.view.View.GONE);
            findViewById(R.id.translateNowButton).setEnabled(true);
            return;
        }
        progress.setVisibility(android.view.View.VISIBLE);
        if (translationHelper != null) translationHelper.close();
        translationHelper = new TranslationHelper(source, target);
        translationHelper.translate(input.getText().toString(), new TranslationHelper.Callback() {
            /** Affiche le texte traduit et active ses actions. */
            @Override public void onSuccess(String translation) {
                if (activeRequest != requestId || isFinishing() || isDestroyed()) return;
                progress.setVisibility(android.view.View.GONE);
                findViewById(R.id.translateNowButton).setEnabled(true);
                output.setText(translation);
                setResultActions(true);
                ToastHelper.show(TranslateActivity.this, getString(R.string.translation_ready));
            }
            /** Signale un echec de modele ou de traduction. */
            @Override public void onFailure(Exception exception) {
                if (activeRequest != requestId || isFinishing() || isDestroyed()) return;
                progress.setVisibility(android.view.View.GONE);
                findViewById(R.id.translateNowButton).setEnabled(true);
                ToastHelper.show(TranslateActivity.this, getString(R.string.translation_failed));
            }
        });
    }

    /** Active ou desactive les boutons de resultat. */
    private void setResultActions(boolean enabled) {
        findViewById(R.id.copyTranslationButton).setEnabled(enabled);
        findViewById(R.id.shareTranslationButton).setEnabled(enabled);
    }

    /** Copie le resultat traduit dans le presse-papiers. */
    private void copyTranslation() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name),
                output.getText().toString()));
        ToastHelper.show(this, getString(R.string.copied));
    }

    /** Partage le resultat traduit via une intention Android. */
    private void shareTranslation() {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, output.getText().toString());
        startActivity(Intent.createChooser(intent, getString(R.string.share_text)));
    }

    /** Ferme les ressources des modeles si l'activite est detruite. */
    @Override
    protected void onDestroy() {
        if (translationHelper != null) translationHelper.close();
        if (languageHelper != null) languageHelper.close();
        super.onDestroy();
    }
}
