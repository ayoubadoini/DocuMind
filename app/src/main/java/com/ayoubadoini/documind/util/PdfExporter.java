package com.ayoubadoini.documind.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.ml.EntityHelper;
import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.model.InfoExtraite;
import com.ayoubadoini.documind.model.Page;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class PdfExporter {
    private static final int PAGE_WIDTH = 595;
    private static final int PAGE_HEIGHT = 842;
    private static final int PAGE_MARGIN = 30;

    private PdfExporter() { }

    /** Genere le PDF marque, les images echantillonnees et le texte localise. */
    public static File export(Context context, Document document, String category,
                              List<Page> pages, List<InfoExtraite> info) throws IOException {
        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(new Date());
        File file = new File(FileHelper.getExportDirectory(context),
                "export_document_" + document.getId() + "_" + timestamp + ".pdf");
        android.graphics.pdf.PdfDocument pdf = new android.graphics.pdf.PdfDocument();
        try (FileOutputStream output = new FileOutputStream(file)) {
            int pageNumber = 1;
            pageNumber = drawMetadataPage(context, pdf, pageNumber, document, category);
            for (Page page : pages) {
                File imageFile = new File(context.getFilesDir(), page.getFichier());
                Bitmap bitmap = ImageLoaderHelper.decodeSampledBitmap(imageFile, 520, 620);
                if (bitmap == null) throw new IOException("A scanned page could not be decoded.");
                pageNumber = drawImagePage(context, pdf, pageNumber, bitmap,
                        context.getString(R.string.pdf_scanned_page, page.getOrdre() + 1));
                bitmap.recycle();
            }
            String text = EntityHelper.maskPaymentCards(document.getTexte(),
                    context.getString(R.string.masked_sensitive_value));
            pageNumber = drawTextPages(context, pdf, pageNumber,
                    context.getString(R.string.pdf_document_text), text,
                    "ar".equals(document.getLangue()));
            if (document.getResume() != null && !document.getResume().trim().isEmpty()) {
                pageNumber = drawTextPages(context, pdf, pageNumber,
                        context.getString(R.string.pdf_summary),
                        EntityHelper.maskPaymentCards(document.getResume(),
                                context.getString(R.string.masked_sensitive_value)),
                        "ar".equals(document.getLangue()));
            }
            if (!info.isEmpty()) {
                List<String> rows = new ArrayList<>();
                for (InfoExtraite item : info) {
                    rows.add(item.getType() + ": " + item.getValeur());
                }
                pageNumber = drawTextPages(context, pdf, pageNumber,
                        context.getString(R.string.pdf_extracted_info),
                        android.text.TextUtils.join("\n", rows),
                        "ar".equals(document.getLangue()));
            }
            pdf.writeTo(output);
        } finally {
            pdf.close();
        }
        return file;
    }

    /** Dessine la page de garde et les metadonnees du document. */
    private static int drawMetadataPage(Context context,
                                        android.graphics.pdf.PdfDocument pdf, int number,
                                        Document document, String category) {
        android.graphics.pdf.PdfDocument.Page page = startPage(pdf, number);
        Canvas canvas = page.getCanvas();
        drawBrandHeader(context, canvas, document.getTitre());
        Paint paint = bodyPaint(context);
        int y = 116;
        y = drawLabel(context, canvas, paint, y, R.string.pdf_category, category);
        y = drawLabel(context, canvas, paint, y, R.string.pdf_date, document.getDateCreation());
        drawLabel(context, canvas, paint, y, R.string.pdf_language,
                document.getLangue().toUpperCase(Locale.ROOT));
        pdf.finishPage(page);
        return number + 1;
    }

    /** Dessine une page scannee ajustee sans agrandir son bitmap. */
    private static int drawImagePage(Context context,
                                     android.graphics.pdf.PdfDocument pdf, int number,
                                     Bitmap bitmap, String caption) {
        android.graphics.pdf.PdfDocument.Page page = startPage(pdf, number);
        Canvas canvas = page.getCanvas();
        drawBrandHeader(context, canvas, caption);
        Paint imagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float maxWidth = PAGE_WIDTH - PAGE_MARGIN * 2f;
        float maxHeight = PAGE_HEIGHT - 150f;
        float scale = Math.min(maxWidth / bitmap.getWidth(), maxHeight / bitmap.getHeight());
        float width = bitmap.getWidth() * scale;
        float height = bitmap.getHeight() * scale;
        RectF target = new RectF((PAGE_WIDTH - width) / 2f, 105,
                (PAGE_WIDTH + width) / 2f, 105 + height);
        canvas.drawBitmap(bitmap, null, target, imagePaint);
        pdf.finishPage(page);
        return number + 1;
    }

    /** Pagina un texte long avec StaticLayout et direction correcte pour l'arabe. */
    private static int drawTextPages(Context context,
                                     android.graphics.pdf.PdfDocument pdf, int pageNumber,
                                     String heading, String text, boolean rtl) {
        TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(context.getColor(R.color.ink));
        textPaint.setTextSize(12f);
        String safeText = text == null ? "" : text;
        int offset = 0;
        boolean firstPage = true;
        while (offset < safeText.length() || firstPage) {
            android.graphics.pdf.PdfDocument.Page page = startPage(pdf, pageNumber);
            Canvas canvas = page.getCanvas();
            drawBrandHeader(context, canvas, heading);
            int top = firstPage ? 112 : 86;
            if (!firstPage) drawSectionTitle(context, canvas, heading, top);
            StaticLayout layout = buildLayout(safeText.substring(offset),
                    PAGE_WIDTH - PAGE_MARGIN * 2, textPaint, rtl);
            int firstLine = 0;
            int available = PAGE_HEIGHT - top - PAGE_MARGIN;
            while (firstLine < layout.getLineCount()
                    && layout.getLineBottom(firstLine) - layout.getLineTop(firstLine) <= available) {
                int lastLine = firstLine + 1;
                while (lastLine < layout.getLineCount()
                        && layout.getLineBottom(lastLine) - layout.getLineTop(firstLine) <= available) {
                    lastLine++;
                }
                canvas.save();
                canvas.clipRect(PAGE_MARGIN, top, PAGE_WIDTH - PAGE_MARGIN,
                        PAGE_HEIGHT - PAGE_MARGIN);
                canvas.translate(PAGE_MARGIN, top - layout.getLineTop(firstLine));
                layout.draw(canvas);
                canvas.restore();
                int consumed = layout.getLineEnd(lastLine - 1);
                offset += consumed;
                if (offset >= safeText.length()) {
                    firstLine = layout.getLineCount();
                    break;
                }
                pageNumber++;
                pdf.finishPage(page);
                page = startPage(pdf, pageNumber);
                canvas = page.getCanvas();
                drawBrandHeader(context, canvas, heading);
                top = 86;
                drawSectionTitle(context, canvas, heading, top);
                available = PAGE_HEIGHT - top - PAGE_MARGIN;
                layout = buildLayout(safeText.substring(offset),
                        PAGE_WIDTH - PAGE_MARGIN * 2, textPaint, rtl);
                firstLine = 0;
            }
            pdf.finishPage(page);
            pageNumber++;
            firstPage = false;
            if (safeText.isEmpty()) break;
        }
        return pageNumber;
    }

    /** Construit une mise en page statique avec heuristique de direction explicite. */
    private static StaticLayout buildLayout(String text, int width, TextPaint paint, boolean rtl) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(rtl ? TextDirectionHeuristics.RTL : TextDirectionHeuristics.LTR)
                .setIncludePad(false)
                .build();
    }

    /** Ouvre une page PDF A4 en points. */
    private static android.graphics.pdf.PdfDocument.Page startPage(
            android.graphics.pdf.PdfDocument pdf, int number) {
        android.graphics.pdf.PdfDocument.PageInfo info =
                new android.graphics.pdf.PdfDocument.PageInfo.Builder(
                        PAGE_WIDTH, PAGE_HEIGHT, number).create();
        return pdf.startPage(info);
    }

    /** Dessine le bandeau de marque et le titre de section. */
    private static void drawBrandHeader(Context context, Canvas canvas, String title) {
        Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
        band.setColor(context.getColor(R.color.burgundy));
        canvas.drawRect(0, 0, PAGE_WIDTH, 70, band);
        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(context.getColor(R.color.cream_light));
        titlePaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        titlePaint.setTextSize(19f);
        canvas.drawText(context.getString(R.string.app_name), PAGE_MARGIN, 28, titlePaint);
        titlePaint.setTextSize(14f);
        canvas.drawText(title == null ? "" : title, PAGE_MARGIN, 54, titlePaint);
    }

    /** Dessine l'entete d'une section de texte sur les pages suivantes. */
    private static void drawSectionTitle(Context context, Canvas canvas, String title, int y) {
        Paint paint = bodyPaint(context);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        canvas.drawText(title, PAGE_MARGIN, y - 12, paint);
    }

    /** Dessine une ligne de metadonnees avec son libelle localise. */
    private static int drawLabel(Context context, Canvas canvas, Paint paint, int y,
                                 int labelId, String value) {
        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        canvas.drawText(context.getString(labelId), PAGE_MARGIN, y, paint);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        canvas.drawText(value == null ? "" : value, 150, y, paint);
        return y + 28;
    }

    /** Cree le style de texte de metadonnees. */
    private static Paint bodyPaint(Context context) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(context.getColor(R.color.ink));
        paint.setTextSize(14f);
        return paint;
    }
}
