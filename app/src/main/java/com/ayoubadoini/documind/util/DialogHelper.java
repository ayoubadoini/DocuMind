package com.ayoubadoini.documind.util;

import android.content.Context;
import androidx.appcompat.app.AlertDialog;

public final class DialogHelper {
    private DialogHelper() { }

    /** Affiche une confirmation avec deux actions explicites. */
    public static void confirm(Context context, String title, String message,
                               String positive, String negative,
                               Runnable onConfirm) {
        new AlertDialog.Builder(context)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(negative, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(positive, (dialog, which) -> onConfirm.run())
                .show();
    }
}
