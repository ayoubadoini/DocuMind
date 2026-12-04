package com.ayoubadoini.documind.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.model.Page;
import com.ayoubadoini.documind.util.FileHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public class DocumentRepository {
    public static final class LibraryData {
        public final List<Document> documents;
        public final Map<Integer, String> firstPageFiles;
        public final int totalDocuments;

        /** Regroupe les lignes necessaires a l'affichage d'une bibliotheque. */
        public LibraryData(List<Document> documents, Map<Integer, String> firstPageFiles,
                           int totalDocuments) {
            this.documents = documents;
            this.firstPageFiles = firstPageFiles;
            this.totalDocuments = totalDocuments;
        }

    }

    public static final class ExportData {
        public final List<Document> documents;
        public final List<com.ayoubadoini.documind.model.Categorie> categories;

        /** Regroupe les lignes et les categories pour l'export complet CSV. */
        public ExportData(List<Document> documents,
                          List<com.ayoubadoini.documind.model.Categorie> categories) {
            this.documents = documents;
            this.categories = categories;
        }
    }

    private final DocuMindDb database;
    private final Context appContext;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicInteger requestGeneration = new AtomicInteger();

    /** Ouvre la base locale pour les requetes executees hors du thread UI. */
    public DocumentRepository(Context context) {
        appContext = context.getApplicationContext();
        database = new DocuMindDb(appContext);
    }

    /** Charge filtres, compteur et premiere page dans un seul travail de fond. */
    public void loadLibrary(String query, int categoryId, boolean favoritesOnly, String sort,
                             Consumer<LibraryData> onSuccess, Consumer<Exception> onFailure) {
        int generation = requestGeneration.incrementAndGet();
        executor.execute(() -> {
            try {
                List<Document> documents = database.getDocuments(query, categoryId,
                        favoritesOnly, sort);
                Map<Integer, String> firstPages = new HashMap<>();
                for (Document document : documents) {
                    List<Page> pages = database.getPages(document.getId());
                    if (!pages.isEmpty()) firstPages.put(document.getId(), pages.get(0).getFichier());
                }
                LibraryData result = new LibraryData(documents, firstPages,
                        database.getDocumentCount());
                if (generation == requestGeneration.get()) main.post(() -> onSuccess.accept(result));
            } catch (RuntimeException exception) {
                if (generation == requestGeneration.get()) main.post(() -> onFailure.accept(exception));
            }
        });
    }

    /** Modifie un document sur le thread de fond puis renvoie l'erreur eventuelle. */
    public void updateDocument(Document document, Consumer<Exception> completion) {
        executeWrite(() -> database.updateDocument(document), completion);
    }

    /** Charge toutes les lignes et categories pour un export hors du thread UI. */
    public void loadAllForExport(Consumer<ExportData> onSuccess,
                                 Consumer<Exception> onFailure) {
        executor.execute(() -> {
            try {
                ExportData result = new ExportData(
                        database.getDocuments("", 0, false, "date"),
                        database.getCategories());
                main.post(() -> onSuccess.accept(result));
            } catch (RuntimeException exception) {
                main.post(() -> onFailure.accept(exception));
            }
        });
    }

    /** Supprime le document et ses images privees sans bloquer la liste. */
    public void deleteDocument(int documentId, Consumer<Exception> completion) {
        executeWrite(() -> {
            for (Page page : database.getPages(documentId)) {
                FileHelper.deletePrivateFile(appContext, page.getFichier());
            }
            database.deleteDocument(documentId);
        }, completion);
    }

    /** Execute une mutation SQLite et livre son resultat sur le thread principal. */
    private void executeWrite(Runnable operation, Consumer<Exception> completion) {
        executor.execute(() -> {
            Exception failure = null;
            try {
                operation.run();
            } catch (RuntimeException exception) {
                failure = exception;
            }
            Exception result = failure;
            main.post(() -> completion.accept(result));
        });
    }

    /** Ferme l'executor et la connexion lors de la fin du ViewModel. */
    public void close() {
        executor.execute(database::close);
        executor.shutdown();
    }
}
