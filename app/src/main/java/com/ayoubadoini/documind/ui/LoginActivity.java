package com.ayoubadoini.documind.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.util.AuthManager;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.PrefsManager;
import com.ayoubadoini.documind.data.BackupWorkScheduler;

public class LoginActivity extends BaseActivity {
    private static LoginActivity activeActivity;
    private static boolean requestRunning;
    private static boolean pendingResult;
    private static boolean pendingSuccess;
    private static String pendingError = "";
    private android.view.View googleButton;
    private android.view.View localButton;
    private android.view.View progress;
    private android.view.View errorContainer;
    private TextView errorText;

    /** Applique la langue preferee a l'ecran de connexion. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base, new PrefsManager(base).getLanguage()));
    }

    /** Affiche la connexion Google ou permet le fonctionnement local. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        activeActivity = this;
        setContentView(R.layout.activity_login);
        googleButton = findViewById(R.id.googleLoginButton);
        localButton = findViewById(R.id.localLoginButton);
        progress = findViewById(R.id.loadingOverlay);
        errorContainer = findViewById(R.id.loginErrorContainer);
        errorText = findViewById(R.id.loginErrorText);
        googleButton.setOnClickListener(view -> beginGoogleSignIn());
        localButton.setOnClickListener(view -> continueLocally());
        setLoading(requestRunning);
        if (pendingResult) {
            boolean success = pendingSuccess;
            String error = pendingError;
            pendingResult = false;
            showAuthResult(success, error);
        }
    }

    /** Lance une seule requete Credential Manager, meme pendant une rotation. */
    private void beginGoogleSignIn() {
        if (requestRunning) return;
        requestRunning = true;
        setLoading(true);
        AuthManager.getInstance().signInWithGoogle(this, new AuthManager.AuthCallback() {
            /** Transmet le resultat sans garder une ancienne activite lors d'une rotation. */
            @Override
            public void onSuccess() {
                deliverResult(true, "");
            }

            /** Transmet une erreur non sensible a l'activite actuellement visible. */
            @Override
            public void onError(String message) {
                deliverResult(false, message);
            }
        });
    }

    /** Distribue le resultat au nouvel ecran ou le conserve jusqu'a sa recreation. */
    private static void deliverResult(boolean success, String message) {
        requestRunning = false;
        LoginActivity target = activeActivity;
        if (target == null) {
            pendingResult = true;
            pendingSuccess = success;
            pendingError = message;
        } else {
            target.runOnUiThread(() -> target.showAuthResult(success, message));
        }
    }

    /** Met a jour le chargement, l'erreur ou ouvre l'accueil authentifie. */
    private void showAuthResult(boolean success, String message) {
        setLoading(false);
        if (success) {
            new PrefsManager(this).setLocalMode(false);
            SuccessDialogHelper.show(this, getString(R.string.sign_in_success), this::openHome);
        } else if (message != null && !message.isEmpty()) {
            errorText.setText(message);
            errorContainer.setVisibility(android.view.View.VISIBLE);
        }
    }

    /** Enregistre le choix local et ouvre l'accueil sans session Firebase. */
    private void continueLocally() {
        if (requestRunning) return;
        AuthManager.getInstance().signOutForLocalMode();
        PrefsManager preferences = new PrefsManager(this);
        preferences.setLocalMode(true);
        preferences.setBackupEnabled(false);
        BackupWorkScheduler.setPeriodicEnabled(this, false);
        openHome();
    }

    /** Active ou desactive les boutons pendant l'authentification. */
    private void setLoading(boolean loading) {
        if (googleButton == null) return;
        googleButton.setEnabled(!loading);
        localButton.setEnabled(!loading);
        progress.setVisibility(loading ? android.view.View.VISIBLE : android.view.View.GONE);
        if (loading) errorContainer.setVisibility(android.view.View.GONE);
    }

    /** Ouvre l'accueil et retire l'ecran de connexion de l'historique. */
    private void openHome() {
        Intent intent = new Intent(this, HomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    /** Libere la reference d'activite sans annuler une requete en cours. */
    @Override
    protected void onDestroy() {
        if (activeActivity == this) activeActivity = null;
        super.onDestroy();
    }
}
