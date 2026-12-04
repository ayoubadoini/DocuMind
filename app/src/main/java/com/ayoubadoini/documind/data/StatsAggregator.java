package com.ayoubadoini.documind.data;

import com.ayoubadoini.documind.model.Document;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class StatsAggregator {
    private StatsAggregator() { }

    /** Retourne les documents crees dans une plage inclusive. */
    public static List<Document> filter(List<Document> documents, long fromInclusive,
                                        long toInclusive) {
        List<Document> filtered = new ArrayList<>();
        for (Document document : documents) {
            long createdAt = parseDate(document.getDateCreation());
            if (createdAt >= fromInclusive && createdAt <= toInclusive) filtered.add(document);
        }
        return filtered;
    }

    /** Compte les documents du mois courant depuis des donnees persistantes reelles. */
    public static int countCurrentMonth(List<Document> documents, long nowMillis) {
        String month = new SimpleDateFormat("yyyy-MM", Locale.ROOT).format(new Date(nowMillis));
        int count = 0;
        for (Document document : documents) {
            if (document.getDateCreation() != null
                    && document.getDateCreation().startsWith(month)) count++;
        }
        return count;
    }

    /** Convertit une date SQLite normalisee sans propager une date invalide. */
    private static long parseDate(String value) {
        if (value == null) return -1L;
        try {
            Date date = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).parse(value);
            return date == null ? -1L : date.getTime();
        } catch (ParseException exception) {
            return -1L;
        }
    }
}
