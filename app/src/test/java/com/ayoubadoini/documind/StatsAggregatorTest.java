package com.ayoubadoini.documind;

import com.ayoubadoini.documind.data.StatsAggregator;
import com.ayoubadoini.documind.model.Document;

import org.junit.Test;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;

public class StatsAggregatorTest {
    /** Filtre les dates de facon inclusive et compte les documents du mois courant. */
    @Test
    public void filtersInclusiveDateRangeAndAggregatesCurrentMonth() throws ParseException {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT);
        long start = format.parse("2025-03-01 00:00").getTime();
        long end = format.parse("2025-03-31 23:59").getTime();
        long now = format.parse("2025-03-15 12:00").getTime();
        List<Document> docs = Arrays.asList(
                document(1, "2025-03-01 00:00", 2),
                document(2, "2025-03-15 09:00", 1),
                document(3, "2025-04-01 00:00", 1));
        List<Document> filtered = StatsAggregator.filter(docs, start, end);
        assertEquals(2, filtered.size());
        assertEquals(2, StatsAggregator.countCurrentMonth(filtered, now));
    }

    /** Construit un document minimal pour les tests d'agregation. */
    private Document document(int id, String date, int pages) {
        return new Document(id, "Document " + id, 1, "en", "", "", pages, date, false);
    }
}
