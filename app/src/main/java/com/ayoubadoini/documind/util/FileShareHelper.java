package com.ayoubadoini.documind.util;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import com.ayoubadoini.documind.R;

import java.io.File;

public final class FileShareHelper {
    private FileShareHelper() { }

    /** Ouvre la feuille de partage avec acces temporaire au fichier prive. */
    public static void share(Activity activity, File file, String mimeType) {
        Uri uri = FileProvider.getUriForFile(activity,
                activity.getPackageName() + ".fileprovider", file);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType(mimeType);
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(android.content.ClipData.newUri(
                activity.getContentResolver(), activity.getString(R.string.app_name), uri));
        activity.startActivity(Intent.createChooser(intent, activity.getString(R.string.share)));
    }

    /** Ouvre le fichier avec une application compatible et signale son absence. */
    public static void open(Activity activity, File file, String mimeType) {
        Uri uri = FileProvider.getUriForFile(activity,
                activity.getPackageName() + ".fileprovider", file);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, mimeType);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException exception) {
            ToastHelper.show(activity, activity.getString(R.string.open_failed));
        }
    }
}
