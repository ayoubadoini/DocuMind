package com.ayoubadoini.documind.ui;

import android.content.Context;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.data.DocuMindDb;
import com.ayoubadoini.documind.model.Categorie;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.PrefsManager;

import java.util.ArrayList;
import java.util.List;

public class CategoriesActivity extends BaseActivity {
    private DocuMindDb database;
    private List<Categorie> categories;
    private ArrayAdapter<String> adapter;
    private final List<String> rows = new ArrayList<>();

    /** Applique la langue de l'application a la liste des categories. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base, new PrefsManager(base).getLanguage()));
    }

    /** Charge les categories et branche les actions de gestion. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_categories);
        database = new DocuMindDb(this);
        ListView list = findViewById(R.id.categoriesList);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, rows);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> showCategoryActions(categories.get(position)));
        findViewById(R.id.addCategoryButton).setOnClickListener(view -> addCategory());
        refreshCategories();
    }

    /** Recharge les noms et compteurs sans conserver d'anciennes lignes. */
    private void refreshCategories() {
        categories = database.getCategories();
        rows.clear();
        for (Categorie category : categories) {
            rows.add(getString(R.string.category_with_count, category.getNom(),
                    database.getCategoryCount(category.getId())));
        }
        adapter.notifyDataSetChanged();
    }

    /** Demande un nom puis refuse les valeurs vides et les doublons. */
    private void addCategory() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.add_category)
                .setView(input).setNegativeButton(R.string.cancel, (d, which) -> d.dismiss())
                .setPositiveButton(R.string.save, null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) input.setError(getString(R.string.category_name_required));
            else if (database.categoryNameExists(name, -1)) input.setError(getString(R.string.duplicate_category));
            else {
                database.addCategory(name);
                dialog.dismiss();
                refreshCategories();
            }
        }));
        dialog.show();
    }

    /** Affiche les actions de renommage et suppression de categorie. */
    private void showCategoryActions(Categorie category) {
        String[] actions = {getString(R.string.action_rename), getString(R.string.delete_category)};
        new AlertDialog.Builder(this).setItems(actions, (dialog, which) -> {
            if (which == 0) renameCategory(category);
            else deleteCategory(category);
        }).show();
    }

    /** Valide le nouveau nom et met a jour la categorie. */
    private void renameCategory(Categorie category) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(category.getNom());
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.rename_category)
                .setView(input).setNegativeButton(R.string.cancel, (d, which) -> d.dismiss())
                .setPositiveButton(R.string.save, null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) input.setError(getString(R.string.category_name_required));
            else if (database.categoryNameExists(name, category.getId())) input.setError(getString(R.string.duplicate_category));
            else {
                database.renameCategory(category.getId(), name);
                dialog.dismiss();
                refreshCategories();
            }
        }));
        dialog.show();
    }

    /** Confirme la suppression et deplace les documents vers Autre. */
    private void deleteCategory(Categorie category) {
        if (category.getId() == 6) {
            new AlertDialog.Builder(this).setTitle(R.string.delete_category)
                    .setMessage(R.string.category_protected)
                    .setPositiveButton(R.string.yes, (dialog, which) -> dialog.dismiss()).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle(R.string.delete_category)
                .setMessage(R.string.delete_category_confirm)
                .setNegativeButton(R.string.no, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.yes, (dialog, which) -> {
                    database.deleteCategory(category.getId());
                    refreshCategories();
                }).show();
    }

    /** Ferme SQLite lorsque l'ecran des categories se termine. */
    @Override
    protected void onDestroy() {
        if (database != null) database.close();
        super.onDestroy();
    }
}
