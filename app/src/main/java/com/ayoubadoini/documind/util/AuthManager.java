package com.ayoubadoini.documind.util;

import android.app.Activity;
import android.content.Context;
import android.os.CancellationSignal;
import android.widget.Toast;

import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.NoCredentialException;
import androidx.core.content.ContextCompat;

import com.ayoubadoini.documind.R;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

public final class AuthManager {
    public interface AuthCallback {
        void onSuccess();
        void onError(String message);
    }

    private static final AuthManager INSTANCE = new AuthManager();
    private final FirebaseAuth firebaseAuth = FirebaseAuth.getInstance();

    /** Empeche la creation de plusieurs gestionnaires d'authentification. */
    private AuthManager() { }

    /** Retourne l'instance partagee du gestionnaire. */
    public static AuthManager getInstance() {
        return INSTANCE;
    }

    /** Retourne l'utilisateur Firebase courant ou null. */
    public FirebaseUser getCurrentUser() {
        return firebaseAuth.getCurrentUser();
    }

    /** Indique si une session Firebase est active. */
    public boolean isSignedIn() {
        return getCurrentUser() != null;
    }

    /** Retourne l'identifiant Firebase courant ou une chaine vide. */
    public String getUid() {
        FirebaseUser user = getCurrentUser();
        return user == null ? "" : user.getUid();
    }

    /** Retourne le nom visible de l'utilisateur connecte. */
    public String getDisplayName() {
        FirebaseUser user = getCurrentUser();
        return user == null || user.getDisplayName() == null ? "" : user.getDisplayName();
    }

    /** Retourne l'adresse e-mail de l'utilisateur connecte. */
    public String getEmail() {
        FirebaseUser user = getCurrentUser();
        return user == null || user.getEmail() == null ? "" : user.getEmail();
    }

    /** Retourne l'URL de photo de l'utilisateur connecte. */
    public String getPhotoUrl() {
        FirebaseUser user = getCurrentUser();
        return user == null || user.getPhotoUrl() == null ? "" : user.getPhotoUrl().toString();
    }

    /** Demarre Google Credential Manager puis authentifie Firebase. */
    public void signInWithGoogle(Activity activity, AuthCallback callback) {
        GetGoogleIdOption option = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(activity.getString(R.string.default_web_client_id))
                .setAutoSelectEnabled(false)
                .build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build();
        CredentialManager manager = CredentialManager.create(activity);
        manager.getCredentialAsync(activity, request, new CancellationSignal(),
                ContextCompat.getMainExecutor(activity), new androidx.credentials.CredentialManagerCallback<
                        androidx.credentials.GetCredentialResponse,
                        androidx.credentials.exceptions.GetCredentialException>() {
                    /** Transmet le jeton Google a Firebase sans l'exposer. */
                    @Override
                    public void onResult(androidx.credentials.GetCredentialResponse response) {
                        Credential credential = response.getCredential();
                        if (!(credential instanceof CustomCredential)
                                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                                .equals(credential.getType())) {
                            callback.onError(activity.getString(R.string.auth_unexpected_credential));
                            return;
                        }
                        try {
                            GoogleIdTokenCredential googleCredential =
                                    parseGoogleCredential((CustomCredential) credential);
                            AuthCredential firebaseCredential = GoogleAuthProvider.getCredential(
                                    googleCredential.getIdToken(), null);
                            firebaseAuth.signInWithCredential(firebaseCredential)
                                    .addOnSuccessListener(authResult -> callback.onSuccess())
                                    .addOnFailureListener(error -> callback.onError(
                                            activity.getString(R.string.auth_sign_in_failed)));
                        } catch (GoogleIdTokenParsingException exception) {
                            callback.onError(activity.getString(R.string.auth_sign_in_failed));
                        }

                    }

                    /** Distingue annulation, compte absent et erreurs de Credential Manager. */
                    @Override
                    public void onError(androidx.credentials.exceptions.GetCredentialException exception) {
                        if (exception instanceof GetCredentialCancellationException) {
                            Toast.makeText(activity, R.string.auth_canceled, Toast.LENGTH_SHORT).show();
                            callback.onError("");
                        } else if (exception instanceof NoCredentialException) {
                            callback.onError(activity.getString(R.string.auth_no_account));
                        } else {
                            callback.onError(activity.getString(R.string.auth_sign_in_failed));
                        }
                    }
                });
    }

    /** Parse le credential Google en laissant remonter l'exception Kotlin documentee. */
    private GoogleIdTokenCredential parseGoogleCredential(CustomCredential credential)
            throws GoogleIdTokenParsingException {
        return GoogleIdTokenCredential.createFrom(credential.getData());
    }

    /** Termine Firebase puis efface l'etat Credential Manager. */
    public void signOut(Activity activity, AuthCallback callback) {
        firebaseAuth.signOut();
        CredentialManager.create(activity).clearCredentialStateAsync(
                new ClearCredentialStateRequest(), new CancellationSignal(),
                ContextCompat.getMainExecutor(activity),
                new androidx.credentials.CredentialManagerCallback<Void,
                        androidx.credentials.exceptions.ClearCredentialException>() {
                    /** Confirme la fin de deconnexion au demandeur. */
                    @Override
                    public void onResult(Void result) {
                        callback.onSuccess();
                    }

                    /** Signale l'erreur d'effacement des identifiants en cache. */
                    @Override
                    public void onError(androidx.credentials.exceptions.ClearCredentialException exception) {
                        callback.onError(activity.getString(R.string.auth_sign_out_failed));
                    }
                });
    }

    /** Termine immediatement la session Firebase avant de passer au profil local. */
    public void signOutForLocalMode() {
        firebaseAuth.signOut();
    }
}
