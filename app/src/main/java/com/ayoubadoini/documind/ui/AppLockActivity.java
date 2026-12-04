package com.ayoubadoini.documind.ui;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.util.AppLockSession;
import com.ayoubadoini.documind.util.PinHelper;
import com.ayoubadoini.documind.util.PrefsManager;

public class AppLockActivity extends BaseActivity {
    private PrefsManager prefs;
    private EditText pinInput;
    private TextView message;
    private View biometricButton;
    private boolean biometricAvailable;

    /** Affiche une saisie PIN avec biometrie facultative et secours local. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_app_lock);
        prefs = new PrefsManager(this);
        pinInput = findViewById(R.id.lockPinInput);
        message = findViewById(R.id.lockMessage);
        biometricButton = findViewById(R.id.lockBiometricButton);
        biometricAvailable = BiometricManager.from(this).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG)
                == BiometricManager.BIOMETRIC_SUCCESS;
        biometricButton.setVisibility(biometricAvailable
                && prefs.isBiometricUnlockEnabled() ? View.VISIBLE : View.GONE);
        findViewById(R.id.lockUnlockButton).setOnClickListener(view -> verifyPin());
        biometricButton.setOnClickListener(view -> authenticateBiometric());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            /** Conserve l'ecran bloque tant qu'aucune authentification n'a reussi. */
            @Override public void handleOnBackPressed() { }
        });
        if (prefs.getPinHash().isEmpty()) unlock();
        else if (biometricButton.getVisibility() == View.VISIBLE) authenticateBiometric();
    }

    /** Ouvre le prompt systeme d'empreinte ou de reconnaissance faciale forte. */
    private void authenticateBiometric() {
        if (!biometricAvailable) {
            showPinFallback();
            return;
        }
        BiometricPrompt prompt = new BiometricPrompt(this, ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    /** Termine le verrouillage apres authentification systeme valide. */
                    @Override public void onAuthenticationSucceeded(
                            BiometricPrompt.AuthenticationResult result) {
                        unlock();
                    }

                    /** Affiche le secours PIN apres un rejet ou une annulation. */
                    @Override public void onAuthenticationError(int code, CharSequence error) {
                        showPinFallback();
                    }
                });
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.unlock_title))
                .setSubtitle(getString(R.string.unlock_biometric_subtitle))
                .setNegativeButtonText(getString(R.string.use_pin))
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .build();
        prompt.authenticate(info);
    }

    /** Affiche le formulaire PIN et replace le focus dans son champ. */
    private void showPinFallback() {
        findViewById(R.id.lockPinForm).setVisibility(View.VISIBLE);
        pinInput.requestFocus();
    }

    /** Verifie le PIN local avec limitation des essais consecutifs. */
    private void verifyPin() {
        long remaining = PinHelper.getRemainingLockoutMillis(prefs);
        if (remaining > 0L) {
            showLockout(remaining);
            return;
        }
        if (PinHelper.verify(prefs, pinInput.getText().toString())) {
            unlock();
            return;
        }
        remaining = PinHelper.getRemainingLockoutMillis(prefs);
        if (remaining > 0L) showLockout(remaining);
        else {
            pinInput.setError(getString(R.string.pin_wrong));
            pinInput.setText("");
        }
    }

    /** Affiche le temps restant sans exposer de donnee du PIN. */
    private void showLockout(long millis) {
        long seconds = Math.max(1L, (millis + 999L) / 1000L);
        message.setText(getString(R.string.pin_locked_out, seconds));
        pinInput.setError(getString(R.string.pin_locked_out_short));
    }

    /** Debloque la pile d'activites apres une authentification reussie. */
    private void unlock() {
        AppLockSession.markUnlocked();
        finish();
    }
}
