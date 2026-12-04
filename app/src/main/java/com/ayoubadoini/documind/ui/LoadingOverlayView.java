package com.ayoubadoini.documind.ui;

import android.content.Context;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.util.LottieHelper;

public class LoadingOverlayView extends android.widget.FrameLayout {
    public LoadingOverlayView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    /** Demarre le chargement anime lorsque l'overlay devient visible. */
    @Override
    public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        if (visibility == VISIBLE) {
            post(() -> {
                if (getVisibility() == VISIBLE) {
                    LottieHelper.startVisible(this, getContext().getColor(R.color.burgundy));
                }
            });
        } else {
            LottieHelper.stopAll(this);
        }
    }

    /** Relance le chargement apres rattachement a une activite. */
    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getVisibility() == VISIBLE) {
            LottieHelper.startVisible(this, getContext().getColor(R.color.burgundy));
        }
    }
}
