package com.ayoubadoini.documind.util;

import android.content.Context;
import android.widget.Toast;

public final class ToastHelper {
    private ToastHelper() { }

    /** Affiche un message bref dans le style Android standard. */
    public static void show(Context context, String message) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
    }
}
