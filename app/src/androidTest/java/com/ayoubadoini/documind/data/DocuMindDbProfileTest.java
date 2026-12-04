package com.ayoubadoini.documind.data;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.ayoubadoini.documind.model.Document;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collections;
import java.util.UUID;

import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4.class)
public class DocuMindDbProfileTest {
    /** Verifie que deux profils et le mode local ne partagent pas leurs documents. */
    @Test
    public void documentsAreIsolatedBetweenProfiles() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String title = "profile-isolation-" + UUID.randomUUID();
        String profileA = "test-a-" + UUID.randomUUID();
        String profileB = "test-b-" + UUID.randomUUID();
        DocuMindDb databaseA = new DocuMindDb(context, profileA);
        DocuMindDb databaseB = new DocuMindDb(context, profileB);
        DocuMindDb localDatabase = new DocuMindDb(context, "local");
        long insertedId = -1;
        try {
            insertedId = databaseA.insertDocument(new Document(0, title, 6, "en", "", "",
                    0, "2026-12-04 00:00", false), Collections.emptyList());
            assertEquals(1, databaseA.getDocuments(title, 0, false, "date").size());
            assertEquals(0, databaseB.getDocuments(title, 0, false, "date").size());
            assertEquals(0, localDatabase.getDocuments(title, 0, false, "date").size());
        } finally {
            if (insertedId > 0) databaseA.deleteDocument((int) insertedId);
            databaseA.close();
            databaseB.close();
            localDatabase.close();
        }
    }
}
