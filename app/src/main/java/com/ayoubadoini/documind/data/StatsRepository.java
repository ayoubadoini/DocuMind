package com.ayoubadoini.documind.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.ayoubadoini.documind.model.Categorie;
import com.ayoubadoini.documind.model.Document;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class StatsRepository {
    public static final class Snapshot {
        public final List<Document> documents;
        public final List<Categorie> categories;

        /** Regroupe les lignes SQLite utiles aux statistiques locales. */
        public Snapshot(List<Document> documents, List<Categorie> categories) {
            this.documents = documents;
            this.categories = categories;
        }
    }

    private final DocuMindDb database;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    /** Ouvre la base locale pour les lectures statistiques de fond. */
    public StatsRepository(Context context) {
        database = new DocuMindDb(context.getApplicationContext());
    }

    /** Charge les documents et categories sans acces SQLite depuis l'interface. */
    public void load(Consumer<Snapshot> onSuccess, Consumer<Exception> onFailure) {
        executor.execute(() -> {
            try {
                Snapshot result = new Snapshot(
                        database.getDocuments("", 0, false, "date"),
                        database.getCategories());
                main.post(() -> onSuccess.accept(result));
            } catch (RuntimeException exception) {
                main.post(() -> onFailure.accept(exception));
            }
        });
    }

    /** Ferme la base apres les lectures deja mises en file. */
    public void close() {
        executor.execute(database::close);
        executor.shutdown();
    }
}
