package com.ayoubadoini.documind;

import com.ayoubadoini.documind.ml.LanguageHelper;
import com.ayoubadoini.documind.ml.SummaryHelper;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ExampleUnitTest {
    /** Verifie le classement extractif en conservant l'ordre original des phrases. */
    @Test
    public void summarySelectsHighFrequencySentence() {
        SummaryHelper.Summary summary = SummaryHelper.summarize(
                "Cats purr. Cats nap. Birds sing.", "en", 1);
        assertEquals("Cats purr.", summary.text);
        assertTrue(summary.keywords.contains("cats"));
    }

    /** Verifie la segmentation des phrases arabes et leur punctuation. */
    @Test
    public void summaryRecognizesArabicQuestionMark() {
        SummaryHelper.Summary summary = SummaryHelper.summarize(
                "هذا مستند مهم؟ وهذا نص آخر.", "ar", 2);
        assertTrue(summary.text.contains("؟"));
        assertTrue(summary.text.contains("."));
    }

    /** Limite les langues detectees a celles disponibles dans l'application. */
    @Test
    public void languageCodesAreNormalized() {
        assertEquals("ar", LanguageHelper.normalize("ar"));
        assertEquals("fr", LanguageHelper.normalize("fr"));
        assertEquals("und", LanguageHelper.normalize("es"));
    }

    /** Verifie que les numeros longs sont remplaces avant affichage extractif. */
    @Test
    public void paymentCardLikeValuesCanBeMasked() {
        assertEquals("Card [masked]", com.ayoubadoini.documind.ml.EntityHelper
                .maskPaymentCards("Card 4111 1111 1111 1111", "[masked]"));
    }
}