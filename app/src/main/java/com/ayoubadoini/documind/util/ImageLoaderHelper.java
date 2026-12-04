package com.ayoubadoini.documind.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;

import androidx.exifinterface.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ImageLoaderHelper {
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2);

    private ImageLoaderHelper() { }

    /** Cree un apercu prive de 400 pixels sans bloquer l'ecran de scan. */
    public static void createThumbnailAsync(Context context, String fileName) {
        File source = new File(context.getApplicationContext().getFilesDir(), fileName);
        File thumbnail = new File(context.getApplicationContext().getFilesDir(),
                FileHelper.thumbnailFileName(fileName));
        EXECUTOR.execute(() -> {
            Bitmap bitmap = decodeSampledBitmap(source, 200, 200);
            if (bitmap == null) return;
            if (!source.isFile()) {
                bitmap.recycle();
                return;
            }
            try (FileOutputStream output = new FileOutputStream(thumbnail)) {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)) {
                    thumbnail.delete();
                }
            } catch (IOException exception) {
                thumbnail.delete();
            } finally {
                bitmap.recycle();
                if (!source.isFile()) thumbnail.delete();
            }
        });
    }

    /** Decode une image locale en tenant compte des dimensions demandees. */
    public static Bitmap decodeSampledBitmap(File file, int width, int height) {
        if (file == null || !file.isFile()) return null;
        BitmapFactory.Options options = boundsForFile(file);
        if (!validBounds(options)) return null;
        options.inSampleSize = calculateInSampleSize(options, width, height);
        options.inJustDecodeBounds = false;
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        return orient(bitmap, readOrientation(file));
    }

    /** Lit les dimensions d'un fichier sans allouer son bitmap. */
    private static BitmapFactory.Options boundsForFile(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        return options;
    }

    /** Verifie que le decodeur a reconnu une image exploitable. */
    private static boolean validBounds(BitmapFactory.Options options) {
        return options.outWidth > 0 && options.outHeight > 0;
    }

    /** Calcule un facteur puissance de deux pour rester dans la taille cible. */
    private static int calculateInSampleSize(BitmapFactory.Options options, int width, int height) {
        int requestedWidth = Math.max(1, width);
        int requestedHeight = Math.max(1, height);
        int sample = 1;
        while (options.outWidth / (sample * 2) >= requestedWidth
                && options.outHeight / (sample * 2) >= requestedHeight
                && (long) (options.outWidth / (sample * 2))
                * (options.outHeight / (sample * 2)) > 1_500_000L) {
            sample *= 2;
        }
        while (options.outWidth / sample > requestedWidth * 2
                || options.outHeight / sample > requestedHeight * 2) {
            sample *= 2;
        }
        return sample;
    }

    /** Lit l'orientation EXIF d'un fichier image prive. */
    private static int readOrientation(File file) {
        try {
            return new ExifInterface(file.getAbsolutePath()).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException exception) {
            return ExifInterface.ORIENTATION_NORMAL;
        }
    }

    /** Corrige rotations et symetries EXIF sans conserver deux bitmaps en cache. */
    private static Bitmap orient(Bitmap bitmap, int orientation) {
        if (bitmap == null) return null;
        Matrix matrix = new Matrix();
        if (orientation == ExifInterface.ORIENTATION_ROTATE_90) matrix.setRotate(90);
        else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) matrix.setRotate(180);
        else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) matrix.setRotate(270);
        else if (orientation == ExifInterface.ORIENTATION_FLIP_HORIZONTAL) matrix.setScale(-1, 1);
        else if (orientation == ExifInterface.ORIENTATION_FLIP_VERTICAL) matrix.setScale(1, -1);
        else if (orientation == ExifInterface.ORIENTATION_TRANSPOSE) {
            matrix.setRotate(90);
            matrix.postScale(-1, 1);
        } else if (orientation == ExifInterface.ORIENTATION_TRANSVERSE) {
            matrix.setRotate(270);
            matrix.postScale(-1, 1);
        } else return bitmap;
        Bitmap oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(),
                bitmap.getHeight(), matrix, true);
        if (oriented != bitmap) bitmap.recycle();
        return oriented;
    }
}
