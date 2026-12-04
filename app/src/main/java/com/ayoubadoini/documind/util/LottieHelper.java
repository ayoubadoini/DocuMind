package com.ayoubadoini.documind.util;

import android.animation.ValueAnimator;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.ColorInt;

import com.airbnb.lottie.LottieAnimationView;
import com.airbnb.lottie.LottieProperty;
import com.airbnb.lottie.model.KeyPath;
import com.airbnb.lottie.value.LottieValueCallback;

import java.util.concurrent.atomic.AtomicBoolean;

public final class LottieHelper {
    private LottieHelper() { }

    /** Demarre une seule animation visible et respecte le reglage systeme de mouvement. */
    public static void startVisible(View root, @ColorInt int color) {
        AtomicBoolean started = new AtomicBoolean(false);
        visit(root, animation -> {
            animation.addValueCallback(new KeyPath("**"), LottieProperty.COLOR_FILTER,
                    new LottieValueCallback<>(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_ATOP)));
            if (!animationsEnabled(animation)) {
                animation.cancelAnimation();
                animation.setProgress(0f);
            } else if (animation.getVisibility() == View.VISIBLE && !started.get()) {
                animation.playAnimation();
                started.set(true);
            } else {
                animation.cancelAnimation();
            }
        });
    }

    /** Arrete toutes les animations attachees a l'ecran. */
    public static void stopAll(View root) {
        visit(root, LottieAnimationView::cancelAnimation);
    }

    /** Parcourt les vues pour appliquer le cycle de vie aux animations Lottie. */
    private static void visit(View view, java.util.function.Consumer<LottieAnimationView> action) {
        if (view instanceof LottieAnimationView) action.accept((LottieAnimationView) view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) visit(group.getChildAt(i), action);
        }
    }

    /** Verifie si le systeme autorise les animations. */
    private static boolean animationsEnabled(View view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) return ValueAnimator.areAnimatorsEnabled();
        return Settings.Global.getFloat(view.getContext().getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
    }
}
