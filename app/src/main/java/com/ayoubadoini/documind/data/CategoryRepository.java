package com.ayoubadoini.documind.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.ayoubadoini.documind.model.Categorie;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class CategoryRepository {
    private final DocuMindDb database;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    /** Ouvre la base pour charger les categories en arriere-plan. */
    public CategoryRepository(Context context) {
        database = new DocuMindDb(context.getApplicationContext());
    }

    /** Charge les categories et transmet explicitement les erreurs SQLite. */
    public void load(Consumer<List<Categorie>> onSuccess, Consumer<Exception> onFailure) {
        executor.execute(() -> {
            try {
                List<Categorie> result = database.getCategories();
                main.post(() -> onSuccess.accept(result));
            } catch (RuntimeException exception) {
                main.post(() -> onFailure.accept(exception));
            }
        });
    }

    /** Ferme l'executor et la base lors de la liberation du ViewModel. */
    public void close() {
        executor.execute(database::close);
        executor.shutdown();
    }
}
