package com.ayoubadoini.documind.util;

import android.content.Context;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;
import java.io.File;

public final class FileHelper {
    private FileHelper() { }

    /** Copie un URI vers le stockage prive et retourne le nom du fichier. */
    public static String copyUriToPrivateStorage(Context context, Uri source) throws IOException {
        String fileName = "page_" + UUID.randomUUID() + ".jpg";
        try (InputStream input = context.getContentResolver().openInputStream(source)) {
            if (input == null) throw new IOException("Unable to open the selected image.");
            try (FileOutputStream output = context.openFileOutput(fileName, Context.MODE_PRIVATE)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            } catch (IOException exception) {
                deletePrivateFile(context, fileName);
                throw exception;
            }
        }
        ImageLoaderHelper.createThumbnailAsync(context, fileName);
        return fileName;
    }

    /** Retourne le nom prive associe a la miniature d'une page. */
    public static String thumbnailFileName(String fileName) {
        int extension = fileName.lastIndexOf('.');
        String base = extension < 0 ? fileName : fileName.substring(0, extension);
        return base + "_thumb.jpg";
    }

    /** Retourne le dossier prive reserve aux fichiers partageables par FileProvider. */
    public static File getExportDirectory(Context context) throws IOException {
        File directory = new File(context.getFilesDir(), "exports");
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Unable to create the private export directory.");
        }
        return directory;
    }

    /** Supprime un fichier prive devenu inutile. */
    public static boolean deletePrivateFile(Context context, String fileName) {
        boolean deleted = new File(context.getFilesDir(), fileName).delete();
        if (!fileName.endsWith("_thumb.jpg")) {
            new File(context.getFilesDir(), thumbnailFileName(fileName)).delete();
        }
        return deleted;
    }
}
