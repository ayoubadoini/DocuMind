package com.ayoubadoini.documind.ml;

import com.ayoubadoini.documind.model.InfoExtraite;
import com.google.mlkit.nl.entityextraction.Entity;
import com.google.mlkit.nl.entityextraction.EntityAnnotation;
import com.google.mlkit.nl.entityextraction.EntityExtraction;
import com.google.mlkit.nl.entityextraction.EntityExtractor;
import com.google.mlkit.nl.entityextraction.EntityExtractorOptions;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class EntityHelper implements AutoCloseable {
    public interface Callback {
        void onComplete(List<InfoExtraite> info, boolean usedFallback, Exception modelError);
    }

    private static final Pattern PAYMENT_CARD = Pattern.compile("(?<!\\d)(?:\\d[ -]?){13,19}(?!\\d)");
    private static final Pattern EMAIL = Pattern.compile("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", Pattern.CASE_INSENSITIVE);
    private static final Pattern URL = Pattern.compile("(?i)\\b(?:https?://|www\\.)[^\\s<>]+");
    private static final Pattern IBAN = Pattern.compile("\\b[A-Z]{2}\\d{2}[A-Z0-9 ]{11,30}\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE = Pattern.compile("\\b(?:\\d{1,2}[./-]\\d{1,2}[./-]\\d{2,4}|\\d{4}[./-]\\d{1,2}[./-]\\d{1,2})\\b");
    private static final Pattern MONEY = Pattern.compile("(?i)(?:\\b\\d[\\d., ]*\\s?(?:EUR|USD|GBP|MAD|DZD|TND|€|\\$|£|دج|د.م)\\b|(?:€|\\$|£)\\s?\\d[\\d., ]*)");
    private static final Pattern PHONE = Pattern.compile("(?<!\\w)(?:\\+?\\d[\\d .()/-]{7,}\\d)(?!\\w)");

    private final EntityExtractor extractor;

    /** Cree un extracteur ML Kit uniquement pour une langue prise en charge. */
    public EntityHelper(String language) {
        String modelLanguage = "en".equals(language) ? EntityExtractorOptions.ENGLISH
                : ("fr".equals(language) ? EntityExtractorOptions.FRENCH
                : ("ar".equals(language) ? EntityExtractorOptions.ARABIC : null));
        extractor = modelLanguage == null ? null : EntityExtraction.getClient(
                new EntityExtractorOptions.Builder(modelLanguage).build());
    }

    /** Telecharge le modele avant extraction ou emploie les motifs locaux. */
    public void extract(String text, int documentId, Callback callback) {
        String safeText = maskPaymentCards(text, "[redacted]");
        if (extractor == null) {
            callback.onComplete(regexFallback(safeText, documentId), true, null);
            return;
        }
        extractor.downloadModelIfNeeded()
                .addOnSuccessListener(unused -> extractor.annotate(safeText)
                        .addOnSuccessListener(annotations ->
                                callback.onComplete(fromAnnotations(annotations, documentId), false, null))
                        .addOnFailureListener(error -> callback.onComplete(
                                regexFallback(safeText, documentId), true, error)))
                .addOnFailureListener(error -> callback.onComplete(
                        regexFallback(safeText, documentId), true, error));
    }

    /** Masque les numeros susceptibles d'etre des cartes de paiement. */
    public static String maskPaymentCards(String text, String replacement) {
        String source = text == null ? "" : text;
        List<int[]> ibanRanges = new ArrayList<>();
        Matcher ibanMatcher = IBAN.matcher(source);
        while (ibanMatcher.find()) ibanRanges.add(new int[]{ibanMatcher.start(), ibanMatcher.end()});
        Matcher cardMatcher = PAYMENT_CARD.matcher(source);
        StringBuffer masked = new StringBuffer();
        while (cardMatcher.find()) {
            boolean partOfIban = false;
            for (int[] range : ibanRanges) {
                if (cardMatcher.start() >= range[0] && cardMatcher.end() <= range[1]) {
                    partOfIban = true;
                    break;
                }
            }
            cardMatcher.appendReplacement(masked, partOfIban ? Matcher.quoteReplacement(
                    cardMatcher.group()) : Matcher.quoteReplacement(replacement));
        }
        cardMatcher.appendTail(masked);
        return masked.toString();
    }

    /** Convertit les types ML Kit en donnees persistables. */
    private List<InfoExtraite> fromAnnotations(List<EntityAnnotation> annotations, int documentId) {
        List<InfoExtraite> results = new ArrayList<>();
        for (EntityAnnotation annotation : annotations) {
            String type = null;
            for (Entity entity : annotation.getEntities()) {
                int entityType = entity.getType();
                if (entityType == Entity.TYPE_EMAIL) type = "EMAIL";
                else if (entityType == Entity.TYPE_PHONE) type = "PHONE";
                else if (entityType == Entity.TYPE_URL) type = "URL";
                else if (entityType == Entity.TYPE_DATE_TIME) type = "DATE";
                else if (entityType == Entity.TYPE_MONEY) type = "MONEY";
                else if (entityType == Entity.TYPE_ADDRESS) type = "ADDRESS";
                else if (entityType == Entity.TYPE_IBAN) type = "IBAN";
            }
            if (type != null && !annotation.getAnnotatedText().trim().isEmpty()) {
                results.add(new InfoExtraite(0, documentId, type, annotation.getAnnotatedText().trim()));
            }
        }
        return deduplicate(results);
    }

    /** Extrait les informations courantes lorsque le modele ML Kit echoue. */
    private List<InfoExtraite> regexFallback(String text, int documentId) {
        List<InfoExtraite> results = new ArrayList<>();
        addMatches(results, EMAIL, "EMAIL", text, documentId);
        addMatches(results, URL, "URL", text, documentId);
        addMatches(results, IBAN, "IBAN", text, documentId);
        addMatches(results, DATE, "DATE", text, documentId);
        addMatches(results, MONEY, "MONEY", text, documentId);
        addMatches(results, PHONE, "PHONE", text, documentId);
        return deduplicate(results);
    }

    /** Ajoute toutes les correspondances distinctes d'un motif. */
    private void addMatches(List<InfoExtraite> output, Pattern pattern, String type,
                            String text, int documentId) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            String value = matcher.group().trim();
            if (!PAYMENT_CARD.matcher(value).matches()) {
                output.add(new InfoExtraite(0, documentId, type, value));
            }
        }
    }

    /** Elimine les doublons type-valeur tout en preservant l'ordre. */
    private List<InfoExtraite> deduplicate(List<InfoExtraite> source) {
        List<InfoExtraite> output = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (InfoExtraite item : source) {
            String key = item.getType() + "\u0000" + item.getValeur().toLowerCase(java.util.Locale.ROOT);
            if (seen.add(key)) output.add(item);
        }
        return output;
    }

    /** Ferme l'extracteur ML Kit s'il a ete cree. */
    @Override
    public void close() {
        if (extractor != null) extractor.close();
    }
}
