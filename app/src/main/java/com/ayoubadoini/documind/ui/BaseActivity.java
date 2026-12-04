package com.ayoubadoini.documind.ui;

import android.os.Bundle;
import android.content.Intent;
import android.view.WindowManager;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.util.LottieHelper;
import com.ayoubadoini.documind.util.AppLockSession;
import com.ayoubadoini.documind.util.PrefsManager;

public abstract class BaseActivity extends AppCompatActivity {
    /** Garde les ecrans dans les limites systeme sous les versions Android recentes. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), true);
        applySecureWindowFlag();
    }

    /** Relance une animation visible lorsque l'activite revient au premier plan. */
    @Override
    protected void onResume() {
        super.onResume();
        applySecureWindowFlag();
        LottieHelper.startVisible(getWindow().getDecorView(), getColor(R.color.burgundy));
        if (!(this instanceof AppLockActivity)
                && AppLockSession.requiresUnlock(new PrefsManager(this))) {
            AppLockSession.markPromptVisible();
            startActivity(new Intent(this, AppLockActivity.class));
        }
    }

    /** Libere les animations avant que l'activite ne quitte le premier plan. */
    @Override
    protected void onPause() {
        LottieHelper.stopAll(getWindow().getDecorView());
        super.onPause();
    }

    /** Applique la protection d'ecran selon la preference privee. */
    private void applySecureWindowFlag() {
        if (this instanceof AppLockActivity
                || new PrefsManager(this).isSecureScreenEnabled()) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }
}
