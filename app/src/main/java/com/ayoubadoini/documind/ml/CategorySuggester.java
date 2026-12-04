package com.ayoubadoini.documind.ml;

import android.content.Context;

import com.ayoubadoini.documind.R;

import java.util.Locale;

public final class CategorySuggester {
    private CategorySuggester() { }

    /** Retourne l'identifiant de categorie de depart le plus probable. */
    public static int suggestCategoryId(Context context, String text, String language,
                                        boolean exactlyOneFace) {
        String[] keywordArray;
        if ("fr".equals(language)) keywordArray = context.getResources().getStringArray(R.array.category_keywords_fr);
        else if ("ar".equals(language)) keywordArray = context.getResources().getStringArray(R.array.category_keywords_ar);
        else keywordArray = context.getResources().getStringArray(R.array.category_keywords_en);
        return suggestCategoryId(keywordArray, text, exactlyOneFace);
    }

    /** Calcule une suggestion depuis une liste de mots-cles independante des ressources Android. */
    public static int suggestCategoryId(String[] keywordArray, String text,
                                        boolean exactlyOneFace) {
        if (exactlyOneFace) return 5;
        String normalized = text == null ? "" : text.toLowerCase(Locale.ROOT);
        int bestCategory = 6;
        int bestScore = 0;
        for (int categoryIndex = 0; categoryIndex < keywordArray.length; categoryIndex++) {
            String[] keywords = keywordArray[categoryIndex].split("\\|");
            int score = 0;
            for (String keyword : keywords) {
                if (!keyword.trim().isEmpty() && normalized.contains(keyword.trim().toLowerCase(Locale.ROOT))) {
                    score++;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                bestCategory = categoryIndex + 1;
            }
        }
        return bestCategory;
    }
}
