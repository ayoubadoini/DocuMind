package com.ayoubadoini.documind.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.adapter.DocumentAdapter;
import com.ayoubadoini.documind.data.DocumentRepository;
import com.ayoubadoini.documind.model.Categorie;
import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.util.Constants;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.PrefsManager;
import com.ayoubadoini.documind.util.ToastHelper;

import java.util.ArrayList;
import java.util.List;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LibraryActivity extends BaseActivity implements DocumentAdapter.Listener {
    private DocumentAdapter adapter;
    private LibraryViewModel viewModel;
    private EditText searchInput;
    private Spinner categoryFilter;
    private CheckBox favoritesOnly;
    private RadioGroup sortGroup;
    private List<Categorie> categories;
    private int totalDocuments;
    private final ExecutorService exportExecutor = Executors.newSingleThreadExecutor();

    /** Applique la langue enregistree aux filtres et resultats. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base, new PrefsManager(base).getLanguage()));
    }

    /** Initialise la recherche, les filtres, le tri et les actions longues. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_library);
        viewModel = new ViewModelProvider(this).get(LibraryViewModel.class);
        searchInput = findViewById(R.id.searchInput);
        categoryFilter = findViewById(R.id.categoryFilter);
        favoritesOnly = findViewById(R.id.favoritesOnly);
        sortGroup = findViewById(R.id.sortGroup);
        RecyclerView recycler = findViewById(R.id.libraryRecycler);
        findViewById(R.id.libraryShimmer).setVisibility(android.view.View.VISIBLE);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DocumentAdapter(this, this);
        recycler.setAdapter(adapter);
        setupSort();
        viewModel.categories.observe(this, loadedCategories -> {
            categories = loadedCategories;
            setupCategoryFilter();
            refreshDocuments();
        });
        viewModel.library.observe(this, this::renderLibrary);
        viewModel.error.observe(this, exception -> {
            if (exception != null) ToastHelper.show(this, getString(R.string.library_load_failed));
        });
        findViewById(R.id.emptyStateAction).setOnClickListener(view -> {
            if (totalDocuments == 0) {
                startActivity(new Intent(this, ScanActivity.class));
            } else {
                searchInput.setText("");
                favoritesOnly.setChecked(false);
                categoryFilter.setSelection(0);
                sortGroup.check(R.id.sortDate);
            }
        });
        findViewById(R.id.exportCsvButton).setOnClickListener(view -> exportLibraryCsv());
        searchInput.addTextChangedListener(new TextWatcher() {
            /** Aucun traitement avant la modification. */
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            /** Relance la recherche a chaque modification du texte. */
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                refreshDocuments();
            }
            /** Aucun traitement apres la modification. */
            @Override public void afterTextChanged(Editable s) { }
        });
        categoryFilter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            /** Actualise le filtre categorie selectionne. */
            @Override public void onItemSelected(android.widget.AdapterView<?> parent,
                                                 android.view.View view, int position, long id) {
                refreshDocuments();
            }
            /** Aucun filtre n'est applique en l'absence de choix. */
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        favoritesOnly.setOnCheckedChangeListener((button, checked) -> refreshDocuments());
        sortGroup.setOnCheckedChangeListener((group, checkedId) -> refreshDocuments());
        viewModel.loadCategories();
        refreshDocuments();
    }

    /** Cree le filtre avec une option globale et les categories SQLite. */
    private void setupCategoryFilter() {
        if (categories == null) return;
        List<String> names = new ArrayList<>();
        names.add(getString(R.string.all_categories));
        for (Categorie category : categories) names.add(category.getNom());
        ArrayAdapter<String> categoryAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, names);
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categoryFilter.setAdapter(categoryAdapter);
    }

    /** Restaure le tri prefere et lie les trois choix de tri. */
    private void setupSort() {
        String sort = new PrefsManager(this).getSortOrder();
        int checkedId = "title".equals(sort) ? R.id.sortTitle
                : ("favorites".equals(sort) ? R.id.sortFavorites : R.id.sortDate);
        sortGroup.check(checkedId);
    }

    /** Recharge la liste selon les filtres actifs. */
    private void refreshDocuments() {
        if (viewModel == null || categories == null || categoryFilter.getAdapter() == null) return;
        int selectedPosition = categoryFilter.getSelectedItemPosition();
        int categoryId = selectedPosition <= 0 || selectedPosition > categories.size()
                ? 0 : categories.get(selectedPosition - 1).getId();
        String sort = sortGroup.getCheckedRadioButtonId() == R.id.sortTitle ? "title"
                : (sortGroup.getCheckedRadioButtonId() == R.id.sortFavorites ? "favorites" : "date");
        viewModel.loadDocuments(searchInput.getText().toString(), categoryId,
                favoritesOnly.isChecked(), sort);
        new PrefsManager(this).setSortOrder(sort);
    }

    /** Rend les donnees chargees et affiche un etat vide adapte au filtre. */
    private void renderLibrary(DocumentRepository.LibraryData data) {
        if (data == null || adapter == null || categories == null) return;
        totalDocuments = data.totalDocuments;
        adapter.setLookupData(categories, data.firstPageFiles);
        adapter.submitList(data.documents);
        findViewById(R.id.libraryShimmer).setVisibility(android.view.View.GONE);
        findViewById(R.id.libraryRecycler).setVisibility(android.view.View.VISIBLE);
        findViewById(R.id.emptyState).setVisibility(data.documents.isEmpty()
                ? android.view.View.VISIBLE : android.view.View.GONE);
        android.widget.TextView emptyMessage = findViewById(R.id.emptyMessage);
        emptyMessage.setText(totalDocuments == 0 ? R.string.empty_documents : R.string.no_matching_documents);
        android.widget.Button emptyAction = findViewById(R.id.emptyStateAction);
        emptyAction.setText(totalDocuments == 0
                ? R.string.scan_first_document : R.string.clear_library_filters);
    }

    /** Prepare le CSV hors du thread UI puis ouvre le partage securise. */
    private void exportLibraryCsv() {
        android.view.View loading = findViewById(R.id.csvLoadingOverlay);
        loading.setVisibility(android.view.View.VISIBLE);
        viewModel.loadAllForExport(data -> exportExecutor.execute(() -> {
            try {
                File file = com.ayoubadoini.documind.util.CsvExporter.write(
                        getApplicationContext(), data.documents, data.categories);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    loading.setVisibility(android.view.View.GONE);
                    SuccessDialogHelper.show(this, getString(R.string.csv_export_ready),
                            () -> com.ayoubadoini.documind.util.FileShareHelper.share(
                                    this, file, "text/csv"));
                });
            } catch (IOException exception) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    loading.setVisibility(android.view.View.GONE);
                    ToastHelper.show(this, getString(R.string.export_failed));
                });
            }
        }), exception -> {
            loading.setVisibility(android.view.View.GONE);
            ToastHelper.show(this, getString(R.string.export_failed));
        });
    }

    /** Recharge les resultats apres retour d'une fiche ou modification. */
    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) {
            setupCategoryFilter();
            refreshDocuments();
        }
    }

    /** Termine proprement l'ecriture courante lorsque l'activite est fermee. */
    @Override
    protected void onDestroy() {
        exportExecutor.shutdown();
        super.onDestroy();
    }

    /** Ouvre le detail du document selectionne. */
    @Override
    public void onDocumentClick(Document document) {
        startActivity(new Intent(this, DocDetailActivity.class)
                .putExtra(Constants.EXTRA_DOCUMENT, document));
    }

    /** Affiche les actions contextuelles du document maintenu. */
    @Override
    public void onDocumentLongClick(Document document) {
        String[] actions = {getString(R.string.action_rename), getString(R.string.action_category),
                getString(R.string.action_favorite), getString(R.string.action_delete)};
        new AlertDialog.Builder(this).setItems(actions, (dialog, which) -> {
            if (which == 0) renameDocument(document);
            else if (which == 1) changeCategory(document);
            else if (which == 2) toggleFavorite(document);
            else if (which == 3) confirmDelete(document);
        }).show();
    }

    /** Ouvre un champ de renommage valide et persiste le nouveau titre. */
    private void renameDocument(Document document) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(document.getTitre());
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.rename_document)
                .setView(input).setNegativeButton(R.string.cancel, (d, which) -> d.dismiss())
                .setPositiveButton(R.string.save, null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) input.setError(getString(R.string.error_title_required));
            else {
                document.setTitre(name);
                viewModel.updateDocument(document, failure -> {
                    if (failure != null) ToastHelper.show(this, getString(R.string.library_update_failed));
                    else dialog.dismiss();
                });
            }
        }));
        dialog.show();
    }

    /** Propose une categorie existante puis enregistre le changement. */
    private void changeCategory(Document document) {
        List<Categorie> options = categories;
        if (options == null || options.isEmpty()) return;
        String[] names = new String[options.size()];
        for (int i = 0; i < options.size(); i++) names[i] = options.get(i).getNom();
        new AlertDialog.Builder(this).setTitle(R.string.select_category).setItems(names, (dialog, which) -> {
            document.setCategorieId(options.get(which).getId());
            viewModel.updateDocument(document, failure -> {
                if (failure != null) ToastHelper.show(this, getString(R.string.library_update_failed));
            });
        }).show();
    }

    /** Inverse le favori du document selectionne. */
    private void toggleFavorite(Document document) {
        document.setFavori(!document.isFavori());
        viewModel.updateDocument(document, failure -> {
            if (failure != null) ToastHelper.show(this, getString(R.string.library_update_failed));
        });
    }

    /** Confirme la suppression puis retire aussi les images privees. */
    private void confirmDelete(Document document) {
        new AlertDialog.Builder(this).setTitle(R.string.delete)
                .setMessage(R.string.delete_document_confirm)
                .setNegativeButton(R.string.no, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.yes, (dialog, which) -> {
                    viewModel.deleteDocument(document.getId(), failure -> {
                        if (failure != null) ToastHelper.show(this,
                                getString(R.string.library_update_failed));
                    });
                }).show();
    }

}
