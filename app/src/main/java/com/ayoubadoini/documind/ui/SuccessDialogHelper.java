package com.ayoubadoini.documind.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.os.Build;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;

import androidx.appcompat.app.AlertDialog;

import com.ayoubadoini.documind.R;
import com.airbnb.lottie.LottieAnimationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class SuccessDialogHelper {
    private SuccessDialogHelper() { }

    /** Affiche un succes anime puis execute la suite du flux utilisateur. */
    public static void show(Activity activity, String message, Runnable onComplete) {
        View content = LayoutInflater.from(activity).inflate(R.layout.dialog_success, null, false);
        ((android.widget.TextView) content.findViewById(R.id.successMessage)).setText(message);
        LottieAnimationView animation = content.findViewById(R.id.successAnimation);
        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(content)
                .setCancelable(false)
                .create();
        dialog.setOnDismissListener(ignored -> {
            if (onComplete != null && !activity.isFinishing() && !activity.isDestroyed()) {
                onComplete.run();
            }
        });
        dialog.show();
        if (animationsEnabled(activity)) {
            animation.addValueCallback(new com.airbnb.lottie.model.KeyPath("**"),
                    com.airbnb.lottie.LottieProperty.COLOR_FILTER,
                    new com.airbnb.lottie.value.LottieValueCallback<>(
                            new android.graphics.PorterDuffColorFilter(
                                    activity.getColor(R.color.burgundy),
                                    android.graphics.PorterDuff.Mode.SRC_ATOP)));
            animation.addAnimatorListener(new AnimatorListenerAdapter() {
                /** Ferme le dialogue quand l'animation de succes se termine. */
                @Override
                public void onAnimationEnd(Animator animator) {
                    if (dialog.isShowing()) dialog.dismiss();
                }
            });
            animation.playAnimation();
        } else {
            animation.setProgress(0f);
            dialog.setCancelable(true);
            content.setOnClickListener(view -> dialog.dismiss());
        }
    }

    /** Verifie le reglage systeme qui desactive les animations. */
    private static boolean animationsEnabled(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) return ValueAnimator.areAnimatorsEnabled();
        return Settings.Global.getFloat(activity.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
    }
}
