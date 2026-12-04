package com.ayoubadoini.documind.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ayoubadoini.documind.BuildConfig;
import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.adapter.DocumentAdapter;
import com.ayoubadoini.documind.data.DocuMindDb;
import com.ayoubadoini.documind.data.BackupWorkScheduler;
import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.util.Constants;
import com.ayoubadoini.documind.util.AuthManager;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.PrefsManager;
import com.ayoubadoini.documind.util.ToastHelper;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.List;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;

public class HomeActivity extends BaseActivity implements DocumentAdapter.Listener {
    private DocuMindDb database;
    private DocumentAdapter adapter;
    private PrefsManager prefs;
    private String requestedPhotoUrl = "";

    /** Applique la langue preferee a l'interface. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base, new PrefsManager(base).getLanguage()));
    }

    /** Relie les actions de navigation et charge les compteurs locaux. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        prefs = new PrefsManager(this);
        database = new DocuMindDb(this);
        setSupportActionBar(findViewById(R.id.homeToolbar));
        RecyclerView recent = findViewById(R.id.recentRecycler);
        recent.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DocumentAdapter(this, database, this);
        recent.setAdapter(adapter);
        findViewById(R.id.scanButton).setOnClickListener(view ->
                startActivity(new Intent(this, ScanActivity.class)));
        findViewById(R.id.importButton).setOnClickListener(view -> {
            Intent intent = new Intent(this, ScanActivity.class);
            intent.putExtra("import_only", true);
            startActivity(intent);
        });
        findViewById(R.id.typeTextButton).setOnClickListener(view ->
                startActivity(new Intent(this, ResultActivity.class)
                        .putExtra(Constants.EXTRA_TYPED_TEXT, "")));
        findViewById(R.id.codeButton).setOnClickListener(view ->
                startActivity(new Intent(this, CodeScanActivity.class)));
        findViewById(R.id.libraryButton).setOnClickListener(view ->
                startActivity(new Intent(this, LibraryActivity.class)));
        findViewById(R.id.translateButton).setOnClickListener(view ->
                startActivity(new Intent(this, TranslateActivity.class)));
        findViewById(R.id.categoriesButton).setOnClickListener(view ->
                startActivity(new Intent(this, CategoriesActivity.class)));
        findViewById(R.id.settingsButton).setOnClickListener(view ->
                startActivity(new Intent(this, ParametresActivity.class)));
        findViewById(R.id.helpButton).setOnClickListener(view ->
                startActivity(new Intent(this, AideActivity.class)));
        findViewById(R.id.statsButton).setOnClickListener(view ->
                startActivity(new Intent(this, StatsActivity.class)));
        refreshData();
    }

    /** Actualise les deux compteurs et les cinq documents recents. */
    private void refreshData() {
        TextView counters = findViewById(R.id.homeCounters);
        counters.setText(getString(R.string.counter_format,
                database.getDocumentCount(), database.getFavoriteCount()));
        List<Document> all = database.getDocuments("", 0, false, "date");
        adapter.submitList(new ArrayList<>(all.subList(0, Math.min(5, all.size()))));
    }

    /** Recharge les donnees au retour des ecrans secondaires. */
    @Override
    protected void onResume() {
        super.onResume();
        if (database != null && adapter != null) refreshData();
        refreshAccount();
        invalidateOptionsMenu();
    }

    /** Inflates les options de langue, a propos et fermeture. */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_home, menu);
        boolean signedIn = AuthManager.getInstance().isSignedIn() && !prefs.isLocalMode();
        menu.findItem(R.id.menu_sign_in).setVisible(!signedIn);
        menu.findItem(R.id.menu_sign_out).setVisible(signedIn);
        return true;
    }

    /** Traite les options sans switch sur les identifiants de menu. */
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.menu_language) {
            String next = "en".equals(prefs.getLanguage()) ? "fr"
                    : ("fr".equals(prefs.getLanguage()) ? "ar" : "en");
            prefs.setLanguage(next);
            database.relocalizeDefaultCategories(LocaleHelper.wrap(this, next)
                    .getResources().getStringArray(R.array.default_categories));
            recreate();
            return true;
        } else if (item.getItemId() == R.id.menu_about) {
            new AlertDialog.Builder(this).setTitle(R.string.about_title)
                    .setView(createAboutView())
                    .setPositiveButton(R.string.yes, (dialog, which) -> dialog.dismiss()).show();
            return true;
        } else if (item.getItemId() == R.id.menu_statistics) {
            startActivity(new Intent(this, StatsActivity.class));
            return true;
        } else if (item.getItemId() == R.id.menu_quit) {
            new AlertDialog.Builder(this).setTitle(R.string.quit_title)
                    .setMessage(R.string.quit_message)
                    .setNegativeButton(R.string.no, (dialog, which) -> dialog.dismiss())
                    .setPositiveButton(R.string.yes, (dialog, which) -> finishAffinity()).show();
            return true;
        } else if (item.getItemId() == R.id.menu_sign_in) {
            startActivity(new Intent(this, LoginActivity.class));
            return true;
        } else if (item.getItemId() == R.id.menu_sign_out) {
            confirmSignOut();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /** Construit la presentation A propos avec le logo, la version et les credits. */
    private View createAboutView() {
        int padding = getResources().getDimensionPixelSize(R.dimen.card_padding);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(padding, padding, padding, 0);

        com.google.android.material.card.MaterialCardView logoCard =
                new com.google.android.material.card.MaterialCardView(this);
        logoCard.setCardBackgroundColor(getColor(R.color.burgundy));
        logoCard.setRadius(getResources().getDimension(R.dimen.card_corner));
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo_documind);
        logo.setContentDescription(getString(R.string.logo_description));
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setPadding(4, 4, 4, 4);
        logoCard.addView(logo, new com.google.android.material.card.MaterialCardView.LayoutParams(
                dp(64), dp(64)));
        content.addView(logoCard, new LinearLayout.LayoutParams(dp(72), dp(72)));

        TextView appName = new TextView(this);
        appName.setText(R.string.app_name);
        appName.setTextColor(getColor(R.color.burgundy));
        appName.setTextSize(20);
        appName.setGravity(Gravity.CENTER);
        appName.setTypeface(appName.getTypeface(), android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nameParams.topMargin = dp(12);
        content.addView(appName, nameParams);

        TextView version = new TextView(this);
        version.setText(getString(R.string.about_version, BuildConfig.VERSION_NAME));
        version.setTextColor(getColor(R.color.ink));
        version.setGravity(Gravity.CENTER);
        content.addView(version);

        TextView description = new TextView(this);
        description.setText(R.string.about_message);
        description.setTextColor(getColor(R.color.ink));
        description.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        descriptionParams.topMargin = dp(8);
        content.addView(description, descriptionParams);

        TextView creditsTitle = new TextView(this);
        creditsTitle.setText(R.string.about_credits);
        creditsTitle.setTextColor(getColor(R.color.burgundy));
        creditsTitle.setTypeface(creditsTitle.getTypeface(), android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams creditsTitleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        creditsTitleParams.topMargin = dp(12);
        content.addView(creditsTitle, creditsTitleParams);

        TextView credits = new TextView(this);
        credits.setText(R.string.photo_credits);
        credits.setTextColor(getColor(R.color.ink));
        content.addView(credits);
        TextView animationCredits = new TextView(this);
        animationCredits.setText(R.string.animation_credits);
        animationCredits.setTextColor(getColor(R.color.ink));
        content.addView(animationCredits);
        return content;
    }

    /** Convertit les dimensions du dialogue en pixels selon la densite courante. */
    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    /** Affiche le compte courant ou le mode local et charge sa photo sans SDK externe. */
    private void refreshAccount() {
        ImageView photo = findViewById(R.id.accountPhoto);
        TextView name = findViewById(R.id.accountName);
        TextView email = findViewById(R.id.accountEmail);
        FirebaseUser user = AuthManager.getInstance().getCurrentUser();
        if (user == null || prefs.isLocalMode()) {
            requestedPhotoUrl = "";
            photo.setImageResource(R.drawable.ic_account);
            name.setText(R.string.account_local_mode);
            email.setText(R.string.account_local_detail);
            return;
        }
        prefs.setLocalMode(false);
        String displayName = user.getDisplayName();
        name.setText(displayName == null || displayName.trim().isEmpty()
                ? getString(R.string.account_name_fallback) : displayName);
        email.setText(user.getEmail() == null ? "" : user.getEmail());
        Uri photoUri = user.getPhotoUrl();
        requestedPhotoUrl = photoUri == null ? "" : photoUri.toString();
        if (requestedPhotoUrl.isEmpty()) {
            Glide.with(photo).clear(photo);
            photo.setImageResource(R.drawable.ic_account);
        } else {
            Glide.with(photo).load(photoUri).circleCrop().override(160, 160)
                    .placeholder(R.drawable.ic_account).error(R.drawable.ic_account)
                    .transition(DrawableTransitionOptions.withCrossFade(180)).into(photo);
        }
    }

    /** Confirme la deconnexion Firebase avant de retourner a l'ecran de connexion. */
    private void confirmSignOut() {
        new AlertDialog.Builder(this).setTitle(R.string.sign_out_title)
                .setMessage(R.string.sign_out_message)
                .setNegativeButton(R.string.no, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.yes, (dialog, which) -> {
                    prefs.setBackupEnabled(false);
                    BackupWorkScheduler.setPeriodicEnabled(this, false);
                    AuthManager.getInstance().signOut(this, new AuthManager.AuthCallback() {
                        /** Termine la session et affiche l'ecran de connexion. */
                        @Override public void onSuccess() {
                            finishToLogin();
                        }
                        /** Termine la session locale meme si le cache Credential Manager echoue. */
                        @Override public void onError(String message) {
                            ToastHelper.show(HomeActivity.this, message);
                            finishToLogin();
                        }
                    });
                }).show();
    }

    /** Efface l'accueil de la pile apres une deconnexion. */
    private void finishToLogin() {
        prefs.setLocalMode(false);
        prefs.setBackupEnabled(false);
        BackupWorkScheduler.setPeriodicEnabled(this, false);
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    /** Ouvre la fiche du document choisi. */
    @Override
    public void onDocumentClick(Document document) {
        startActivity(new Intent(this, DocDetailActivity.class)
                .putExtra(Constants.EXTRA_DOCUMENT, document));
    }

    /** Aucun menu contextuel n'est necessaire pour les recents. */
    @Override
    public void onDocumentLongClick(Document document) {
        onDocumentClick(document);
    }

    /** Ferme l'acces SQLite lorsque l'activite est detruite. */
    @Override
    protected void onDestroy() {
        if (database != null) database.close();
        super.onDestroy();
    }
}
