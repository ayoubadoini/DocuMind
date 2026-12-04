package com.ayoubadoini.documind;

import com.ayoubadoini.documind.ml.EntityHelper;
import com.ayoubadoini.documind.model.InfoExtraite;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EntityHelperTest {
    /** Verifie les motifs locaux courants et la suppression des numeros de carte. */
    @Test
    public void fallbackFindsCommonEntitiesAndMasksPaymentCards() {
        EntityHelper helper = new EntityHelper("und");
        try {
            String text = "Email test@example.com URL https://example.com phone +1 415 555 2671 "
                    + "date 12/31/2025 amount 25.00 USD IBAN GB82WEST12345698765432\n"
                    + "card 4111 1111 1111 1111";
            final Set<String> types = new HashSet<>();
            helper.extract(text, 7, (info, usedFallback, error) -> {
                assertTrue(usedFallback);
                for (InfoExtraite item : info) {
                    types.add(item.getType());
                    assertFalse(item.getValeur().contains("4111 1111"));
                }
            });
            assertTrue(types.contains("EMAIL"));
            assertTrue(types.contains("URL"));
            assertTrue(types.contains("PHONE"));
            assertTrue(types.contains("DATE"));
            assertTrue(types.contains("MONEY"));
            assertTrue(types.contains("IBAN"));
        } finally {
            helper.close();
        }
    }
}
