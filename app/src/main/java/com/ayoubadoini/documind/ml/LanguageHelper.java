package com.ayoubadoini.documind.ml;

import com.google.mlkit.nl.languageid.LanguageIdentification;
import com.google.mlkit.nl.languageid.LanguageIdentifier;

import java.util.Locale;

public class LanguageHelper implements AutoCloseable {
    public interface Callback {
        void onSuccess(String languageCode);
        void onFailure(Exception exception);
    }

    private final LanguageIdentifier identifier = LanguageIdentification.getClient();

    /** Detecte une langue et limite la sortie aux codes pris en charge. */
    public void identify(String text, Callback callback) {
        identifier.identifyLanguage(text)
                .addOnSuccessListener(code -> callback.onSuccess(normalize(code)))
                .addOnFailureListener(callback::onFailure);
    }

    /** Convertit les codes ML Kit en langues disponibles dans DocuMind. */
    public static String normalize(String code) {
        String normalized = code == null ? "" : code.toLowerCase(Locale.ROOT);
        if (normalized.startsWith("ar")) return "ar";
        if (normalized.startsWith("fr")) return "fr";
        if (normalized.startsWith("en")) return "en";
        return "und";
    }

    /** Ferme l'identificateur de langue. */
    @Override
    public void close() {
        identifier.close();
    }
}
