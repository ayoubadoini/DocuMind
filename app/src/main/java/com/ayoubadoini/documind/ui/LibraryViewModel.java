package com.ayoubadoini.documind.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import com.ayoubadoini.documind.data.CategoryRepository;
import com.ayoubadoini.documind.data.DocumentRepository;
import com.ayoubadoini.documind.model.Categorie;
import com.ayoubadoini.documind.model.Document;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class LibraryViewModel extends AndroidViewModel {
    public final MutableLiveData<DocumentRepository.LibraryData> library = new MutableLiveData<>();
    public final MutableLiveData<List<Categorie>> categories = new MutableLiveData<>();
    public final MutableLiveData<Exception> error = new MutableLiveData<>();
    private final DocumentRepository documents;
    private final CategoryRepository categoryRepository;
    private String query = "";
    private int categoryId;
    private boolean favoritesOnly;
    private String sort = "date";

    /** Construit les repositories persistants pendant les rotations d'ecran. */
    public LibraryViewModel(@NonNull Application application) {
        super(application);
        documents = new DocumentRepository(application);
        categoryRepository = new CategoryRepository(application);
    }

    /** Charge les choix de categorie hors du thread principal. */
    public void loadCategories() {
        categoryRepository.load(categories::postValue, error::postValue);
    }

    /** Actualise la bibliotheque selon les filtres actuellement selectionnes. */
    public void loadDocuments(String query, int categoryId, boolean favoritesOnly, String sort) {
        this.query = query;
        this.categoryId = categoryId;
        this.favoritesOnly = favoritesOnly;
        this.sort = sort;
        documents.loadLibrary(query, categoryId, favoritesOnly, sort,
                library::postValue, error::postValue);
    }

    /** Enregistre une modification puis recharge la liste courante. */
    public void updateDocument(Document document, Consumer<Exception> completion) {
        documents.updateDocument(document, failure -> {
            if (failure == null) loadDocuments(query, categoryId, favoritesOnly, sort);
            else error.postValue(failure);
            completion.accept(failure);
        });
    }

    /** Supprime le document et son stockage prive puis recharge la liste. */
    public void deleteDocument(int documentId, Consumer<Exception> completion) {
        documents.deleteDocument(documentId, failure -> {
            if (failure == null) loadDocuments(query, categoryId, favoritesOnly, sort);
            else error.postValue(failure);
            completion.accept(failure);
        });
    }

    /** Charge la bibliotheque complete pour la generation du fichier CSV. */
    public void loadAllForExport(Consumer<DocumentRepository.ExportData> completion,
                                 Consumer<Exception> failure) {
        documents.loadAllForExport(completion, failure);
    }

    /** Libere les connexions et threads quand le ViewModel n'est plus utilise. */
    @Override
    protected void onCleared() {
        documents.close();
        categoryRepository.close();
    }
}
