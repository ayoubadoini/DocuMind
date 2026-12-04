package com.ayoubadoini.documind;

import com.ayoubadoini.documind.util.PinHelper;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class PinHelperTest {
    /** Verifie les hashes sales et les derivations PBKDF2 non reutilisables. */
    @Test
    public void createsUniqueSaltedHashesAndVerifiesOnlyMatchingPin() {
        String first = PinHelper.createHash("739251");
        String second = PinHelper.createHash("739251");
        assertNotEquals(first, second);
        assertTrue(PinHelper.verifyHash("739251", first));
        assertFalse(PinHelper.verifyHash("739252", first));
    }
}
