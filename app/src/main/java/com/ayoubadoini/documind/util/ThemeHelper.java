package com.ayoubadoini.documind.util;

import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

public final class ThemeHelper {
    private ThemeHelper() { }

    /** Applique un mode clair, sombre ou celui defini par le systeme. */
    public static void apply(Context context, String mode) {
        int nightMode = "light".equals(mode) ? AppCompatDelegate.MODE_NIGHT_NO
                : ("dark".equals(mode) ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        AppCompatDelegate.setDefaultNightMode(nightMode);
    }
}
