package com.ayoubadoini.documind;

import com.ayoubadoini.documind.ml.CategorySuggester;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CategorySuggesterTest {
    /** Choisit la categorie avec le meilleur score et conserve la regle visage. */
    @Test
    public void suggestsBestKeywordCategoryAndIdentityForSingleFace() {
        String[] keywords = {"invoice|total|amount", "contract|signature"};
        assertEquals(1, CategorySuggester.suggestCategoryId(
                keywords, "Invoice total due", false));
        assertEquals(5, CategorySuggester.suggestCategoryId(
                keywords, "unrelated text", true));
        assertEquals(6, CategorySuggester.suggestCategoryId(
                keywords, "unrelated text", false));
    }
}
