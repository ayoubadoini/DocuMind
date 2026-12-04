package com.ayoubadoini.documind.ml;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SummaryHelper {
    public static final class Summary {
        public final String text;
        public final List<String> keywords;

        /** Regroupe le texte resume et les mots-cles selectionnes. */
        Summary(String text, List<String> keywords) {
            this.text = text;
            this.keywords = keywords;
        }
    }

    private static final Pattern SENTENCES = Pattern.compile("[^.!?؟]+[.!?؟]*");
    private static final Pattern WORDS = Pattern.compile("[\\p{L}\\p{N}]+");
    private static final Set<String> EN_STOP = words("a an and are as at be by for from has he in is it its of on that the to was were will with this");
    private static final Set<String> FR_STOP = words("alors au aucun aussi aux avec avoir bon car ce cela ces ceux chaque ci comme dans de des du elle en encore est et eux il ils je la le les leur lui ma mais me meme mes moi mon ne nos notre nous on ou par pas peu peut pour pourquoi quand que qui sa se ses son sont sur ta te tes ton tu un une vos votre vous");
    private static final Set<String> AR_STOP = words("في من على إلى عن أن إن كان كانت هذا هذه ذلك التي الذي هو هي هم نحن مع ما لا لم لن كل بعض كما ثم أو و");

    /** Empeche l'instanciation du helper statique. */
    private SummaryHelper() { }

    /** Produit un resume extractif et cinq mots-cles. */
    public static Summary summarize(String text, String language, int sentenceLimit) {
        List<String> sentences = splitSentences(text);
        Map<String, Integer> frequencies = frequencyMap(text, stopWords(language));
        List<String> rankedWords = new ArrayList<>(frequencies.keySet());
        rankedWords.sort((left, right) -> Integer.compare(
                frequencies.get(right), frequencies.get(left)));
        List<String> keywords = rankedWords.subList(0, Math.min(5, rankedWords.size()));
        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < sentences.size(); i++) indexes.add(i);
        indexes.sort(Comparator.comparingInt((Integer index) ->
                sentenceScore(sentences.get(index), frequencies)).reversed());
        Set<Integer> selected = new HashSet<>(indexes.subList(0,
                Math.min(Math.max(1, sentenceLimit), indexes.size())));
        List<String> output = new ArrayList<>();
        for (int i = 0; i < sentences.size(); i++) if (selected.contains(i)) output.add(sentences.get(i));
        return new Summary(join(output, " "), keywords);
    }

    /** Segmente le texte sur les ponctuations latines et arabes. */
    private static List<String> splitSentences(String text) {
        List<String> sentences = new ArrayList<>();
        Matcher matcher = SENTENCES.matcher(text == null ? "" : text);
        while (matcher.find()) {
            String sentence = matcher.group().trim();
            if (!sentence.isEmpty()) sentences.add(sentence);
        }
        return sentences;
    }

    /** Calcule la frequence des mots hors mots vides. */
    private static Map<String, Integer> frequencyMap(String text, Set<String> stopWords) {
        Map<String, Integer> frequencies = new LinkedHashMap<>();
        Matcher matcher = WORDS.matcher(text == null ? "" : text.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            String word = matcher.group();
            if (word.length() > 1 && !stopWords.contains(word)) {
                frequencies.put(word, frequencies.containsKey(word) ? frequencies.get(word) + 1 : 1);
            }
        }
        return frequencies;
    }

    /** Score une phrase selon les frequences de ses mots utiles. */
    private static int sentenceScore(String sentence, Map<String, Integer> frequencies) {
        int score = 0;
        Matcher matcher = WORDS.matcher(sentence.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            Integer frequency = frequencies.get(matcher.group());
            if (frequency != null) score += frequency;
        }
        return score;
    }

    /** Selectionne la liste de mots vides selon le code de langue. */
    private static Set<String> stopWords(String language) {
        if ("fr".equals(language)) return FR_STOP;
        if ("ar".equals(language)) return AR_STOP;
        return EN_STOP;
    }

    /** Construit un ensemble de mots depuis une liste espacee. */
    private static Set<String> words(String value) {
        return new HashSet<>(Arrays.asList(value.split(" ")));
    }

    /** Assemble les phrases sans ajouter de separation superflue. */
    private static String join(List<String> values, String separator) {
        StringBuilder output = new StringBuilder();
        for (String value : values) {
            if (output.length() > 0) output.append(separator);
            output.append(value);
        }
        return output.toString();
    }
}
