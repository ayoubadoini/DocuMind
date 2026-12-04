package com.ayoubadoini.documind.ml;

import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

public class TranslationHelper implements AutoCloseable {
    public interface Callback {
        void onSuccess(String translation);
        void onFailure(Exception exception);
    }

    private final Translator translator;

    /** Cree un traducteur local pour une paire de langues. */
    public TranslationHelper(String source, String target) {
        String sourceCode = "auto".equals(source) ? "en" : source;
        String sourceLanguage = TranslateLanguage.fromLanguageTag(sourceCode);
        String targetLanguage = TranslateLanguage.fromLanguageTag(target);
        if (sourceLanguage == null || targetLanguage == null) {
            throw new IllegalArgumentException("Unsupported translation language.");
        }
        TranslatorOptions options = new TranslatorOptions.Builder()
                .setSourceLanguage(sourceLanguage)
                .setTargetLanguage(targetLanguage)
                .build();
        translator = Translation.getClient(options);
    }

    /** Telecharge le modele local puis traduit sans bloquer le thread UI. */
    public void translate(String text, Callback callback) {
        translator.downloadModelIfNeeded(new DownloadConditions.Builder().build())
                .addOnSuccessListener(unused -> translator.translate(text)
                        .addOnSuccessListener(callback::onSuccess)
                        .addOnFailureListener(callback::onFailure))
                .addOnFailureListener(callback::onFailure);
    }

    /** Ferme les ressources du traducteur. */
    @Override
    public void close() {
        translator.close();
    }
}
