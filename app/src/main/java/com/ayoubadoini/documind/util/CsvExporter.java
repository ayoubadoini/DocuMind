package com.ayoubadoini.documind.util;

import android.content.Context;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.model.Categorie;
import com.ayoubadoini.documind.model.Document;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CsvExporter {
    private CsvExporter() { }

    /** Ecrit les metadonnees de la bibliotheque en CSV UTF-8 avec BOM Excel. */
    public static File write(Context context, List<Document> documents,
                             List<Categorie> categories) throws IOException {
        Map<Integer, String> names = new HashMap<>();
        for (Categorie category : categories) names.put(category.getId(), category.getNom());
        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(new Date());
        File outputFile = new File(FileHelper.getExportDirectory(context), "export_library_" + timestamp + ".csv");
        try (FileOutputStream output = new FileOutputStream(outputFile)) {
            output.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
            StringBuilder csv = new StringBuilder();
            csv.append(encodeRow(context.getString(R.string.csv_title),
                    context.getString(R.string.csv_category),
                    context.getString(R.string.csv_language),
                    context.getString(R.string.csv_date),
                    context.getString(R.string.csv_pages),
                    context.getString(R.string.csv_favorite)));
            for (Document document : documents) {
                csv.append(encodeRow(document.getTitre(),
                        names.getOrDefault(document.getCategorieId(),
                                context.getString(R.string.category_other)),
                        document.getLangue(), document.getDateCreation(),
                        String.valueOf(document.getNbPages()),
                        String.valueOf(document.isFavori())));
            }
            output.write(csv.toString().getBytes(StandardCharsets.UTF_8));
        }
        return outputFile;
    }

    /** Echappe une ligne CSV en doublant les guillemets internes. */
    static String encodeRow(String... values) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) line.append(',');
            String value = values[i] == null ? "" : values[i];
            line.append('"').append(value.replace("\"", "\"\"")).append('"');
        }
        return line.append("\r\n").toString();
    }
}
