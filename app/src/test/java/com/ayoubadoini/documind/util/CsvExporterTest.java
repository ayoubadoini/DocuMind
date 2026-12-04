package com.ayoubadoini.documind.util;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CsvExporterTest {
    /** Double les guillemets et protege les delimiteurs CSV. */
    @Test
    public void escapesCsvFieldsContainingQuotesAndCommas() {
        assertEquals("\"Title\",\"He said \"\"yes\"\"\",\"Arabic, text\"\r\n",
                CsvExporter.encodeRow("Title", "He said \"yes\"", "Arabic, text"));
    }
}
