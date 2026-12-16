package com.zeustata.cuadernopolicial.data;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.pdf.PdfDocument;

import androidx.annotation.Nullable;

import com.zeustata.cuadernopolicial.R;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Exporta una página completa del cuaderno a PDF A4 (595 x 842 pt):
 * Cabecera + Imagen anotada (Foto + Trazos + Pines) + Texto / Explicaciones.
 */
public class PagePdfExporter {
    private static final int PAGE_W = 595;
    private static final int PAGE_H = 842;
    private static final int MARGIN = 36;

    public static void exportTrainingManualToPdf(
            Context context,
            OutputStream out,
            String notebookName,
            NoteModel page,
            @Nullable Bitmap activeSnapshot,
            @Nullable List<Bitmap> extraPhotos
    ) throws Exception {
        PdfDocument doc = new PdfDocument();
        Bitmap shield = null;
        try {
            shield = BitmapFactory.decodeResource(context.getResources(), R.drawable.escudo_policia_gijon);

            Paint bannerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            bannerPaint.setColor(Color.parseColor("#071226"));

            Paint goldLine = new Paint(Paint.ANTI_ALIAS_FLAG);
            goldLine.setColor(Color.parseColor("#FACC15"));
            goldLine.setStrokeWidth(3f);

            Paint orgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            orgPaint.setColor(Color.parseColor("#7DD3FC"));
            orgPaint.setTextSize(9.5f);
            orgPaint.setFakeBoldText(true);

            Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            titlePaint.setColor(Color.WHITE);
            titlePaint.setTextSize(17.5f);
            titlePaint.setFakeBoldText(true);

            Paint metaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            metaPaint.setColor(Color.parseColor("#CBD5E1"));
            metaPaint.setTextSize(9.5f);

            Paint stepBadgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            stepBadgePaint.setColor(Color.parseColor("#0B2545"));

            Paint stepTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            stepTextPaint.setColor(Color.parseColor("#FACC15"));
            stepTextPaint.setTextSize(10.5f);
            stepTextPaint.setFakeBoldText(true);

            Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            framePaint.setStyle(Paint.Style.STROKE);
            framePaint.setColor(Color.parseColor("#CBD5E1"));
            framePaint.setStrokeWidth(1.2f);

            Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            bodyPaint.setColor(Color.parseColor("#0F172A"));
            bodyPaint.setTextSize(11.5f);

            Paint footerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            footerPaint.setColor(Color.parseColor("#64748B"));
            footerPaint.setTextSize(8.5f);

            int pageNum = 1;
            PdfDocument.Page pdfPage = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create());
            Canvas c = pdfPage.getCanvas();

            // Cabecera institucional oficial Policía Local de Gijón
            c.drawRect(0, 0, PAGE_W, 92, bannerPaint);
            c.drawLine(0, 92, PAGE_W, 92, goldLine);
            if (shield != null && !shield.isRecycled()) {
                float shH = 66f;
                float shW = shield.getWidth() * (shH / shield.getHeight());
                c.drawBitmap(shield, null, new RectF(MARGIN, 13f, MARGIN + shW, 13f + shH), null);
            }
            float textX = MARGIN + 68f;
            c.drawText("POLICÍA LOCAL DE GIJÓN · GUÍA VISUAL DE FORMACIÓN", textX, 30f, orgPaint);
            String title = (page.title != null && !page.title.trim().isEmpty()) ? page.title.trim() : "Procedimiento Operativo";
            c.drawText(title, textX, 54f, titlePaint);
            String meta = "Módulo: " + (notebookName != null ? notebookName : "General") + "  ·  Actualizado: " + page.getFormattedDate();
            c.drawText(meta, textX, 74f, metaPaint);

            float y = 112f;
            float maxW = PAGE_W - MARGIN * 2f;

            // Recopilar todas las capturas visuales (principal anotada + fotos adicionales)
            List<Bitmap> visuals = new ArrayList<>();
            if (activeSnapshot != null && !activeSnapshot.isRecycled()) visuals.add(activeSnapshot);
            if (extraPhotos != null) {
                for (Bitmap b : extraPhotos) {
                    if (b != null && !b.isRecycled()) visuals.add(b);
                }
            }

            for (int i = 0; i < visuals.size(); i++) {
                Bitmap bmp = visuals.get(i);
                float maxH = (visuals.size() == 1) ? 330f : 275f;
                float scale = Math.min(maxW / bmp.getWidth(), maxH / bmp.getHeight());
                float dw = bmp.getWidth() * scale;
                float dh = bmp.getHeight() * scale;
                if (y + dh + 42f > PAGE_H - MARGIN - 20f) {
                    c.drawText("Policía Local de Gijón · Manual de Formación Interna · Pág. " + pageNum, MARGIN, PAGE_H - 18f, footerPaint);
                    doc.finishPage(pdfPage);
                    pageNum++;
                    pdfPage = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create());
                    c = pdfPage.getCanvas();
                    y = MARGIN + 8f;
                }
                c.drawRoundRect(new RectF(MARGIN, y, MARGIN + 130f, y + 20f), 6f, 6f, stepBadgePaint);
                c.drawText("CAPTURA PASO " + (i + 1), MARGIN + 10f, y + 14f, stepTextPaint);
                y += 26f;
                float left = MARGIN + (maxW - dw) * 0.5f;
                RectF dst = new RectF(left, y, left + dw, y + dh);
                c.drawBitmap(bmp, null, dst, null);
                c.drawRect(dst, framePaint);
                y += dh + 18f;
            }

            // Explicaciones paso a paso y checklist
            String content = page.content != null ? page.content.trim() : "";
            if (!content.isEmpty()) {
                if (y + 36f > PAGE_H - MARGIN - 20f) {
                    c.drawText("Policía Local de Gijón · Manual de Formación Interna · Pág. " + pageNum, MARGIN, PAGE_H - 18f, footerPaint);
                    doc.finishPage(pdfPage);
                    pageNum++;
                    pdfPage = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create());
                    c = pdfPage.getCanvas();
                    y = MARGIN + 8f;
                }
                c.drawRoundRect(new RectF(MARGIN, y, MARGIN + 210f, y + 20f), 6f, 6f, stepBadgePaint);
                c.drawText("EXPLICACIÓN PASO A PASO", MARGIN + 10f, y + 14f, stepTextPaint);
                y += 30f;

                List<String> lines = wrapText(content, bodyPaint, maxW);
                for (String line : lines) {
                    if (y > PAGE_H - MARGIN - 22f) {
                        c.drawText("Policía Local de Gijón · Manual de Formación Interna · Pág. " + pageNum, MARGIN, PAGE_H - 18f, footerPaint);
                        doc.finishPage(pdfPage);
                        pageNum++;
                        pdfPage = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create());
                        c = pdfPage.getCanvas();
                        y = MARGIN + 14f;
                    }
                    c.drawText(line, MARGIN, y, bodyPaint);
                    y += 16.5f;
                }
            }

            c.drawText("Policía Local de Gijón · Manual de Formación Interna · Pág. " + pageNum, MARGIN, PAGE_H - 18f, footerPaint);
            doc.finishPage(pdfPage);
            doc.writeTo(out);
        } finally {
            if (shield != null && !shield.isRecycled()) shield.recycle();
            doc.close();
        }
    }

    public static void exportPageToPdf(
            OutputStream out,
            String notebookName,
            NoteModel page,
            @Nullable Bitmap canvasSnapshot
    ) throws Exception {
        PdfDocument doc = new PdfDocument();
        try {
            Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            titlePaint.setColor(Color.parseColor("#0F172A"));
            titlePaint.setTextSize(17f);
            titlePaint.setFakeBoldText(true);

            Paint metaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            metaPaint.setColor(Color.parseColor("#475569"));
            metaPaint.setTextSize(10.5f);

            Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            linePaint.setColor(Color.parseColor("#CBD5E1"));
            linePaint.setStrokeWidth(1f);

            Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            bodyPaint.setColor(Color.parseColor("#1E293B"));
            bodyPaint.setTextSize(11.5f);

            int pageNum = 1;
            PdfDocument.Page pdfPage = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create());
            Canvas c = pdfPage.getCanvas();
            float y = MARGIN + 14;

            // Cabecera
            String title = (page.title != null && !page.title.trim().isEmpty()) ? page.title.trim() : "Apunte";
            c.drawText(title, MARGIN, y, titlePaint);
            y += 16;
            String meta = "Cuaderno Policial · " + (notebookName != null ? notebookName : "") + " · " + page.getFormattedDate();
            c.drawText(meta, MARGIN, y, metaPaint);
            y += 10;
            c.drawLine(MARGIN, y, PAGE_W - MARGIN, y, linePaint);
            y += 16;

            // Snapshot del lienzo (Foto + Lápiz + Pines)
            if (canvasSnapshot != null && !canvasSnapshot.isRecycled()) {
                float maxW = PAGE_W - MARGIN * 2f;
                float maxH = 340f;
                float scale = Math.min(maxW / canvasSnapshot.getWidth(), maxH / canvasSnapshot.getHeight());
                float dw = canvasSnapshot.getWidth() * scale;
                float dh = canvasSnapshot.getHeight() * scale;
                float left = MARGIN + (maxW - dw) * 0.5f;
                RectF dst = new RectF(left, y, left + dw, y + dh);
                c.drawBitmap(canvasSnapshot, null, dst, null);
                y += dh + 18;
            }

            // Texto y explicaciones numeradas
            String content = page.content != null ? page.content.trim() : "";
            if (!content.isEmpty()) {
                float maxTextWidth = PAGE_W - MARGIN * 2f;
                List<String> lines = wrapText(content, bodyPaint, maxTextWidth);
                for (String line : lines) {
                    if (y > PAGE_H - MARGIN) {
                        doc.finishPage(pdfPage);
                        pageNum++;
                        pdfPage = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create());
                        c = pdfPage.getCanvas();
                        y = MARGIN + 14;
                    }
                    c.drawText(line, MARGIN, y, bodyPaint);
                    y += 16f;
                }
            }

            doc.finishPage(pdfPage);
            doc.writeTo(out);
        } finally {
            doc.close();
        }
    }

    private static List<String> wrapText(String text, Paint paint, float maxWidth) {
        List<String> result = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            if (paragraph.isEmpty()) {
                result.add("");
                continue;
            }
            String[] words = paragraph.split(" ");
            StringBuilder line = new StringBuilder();
            for (String w : words) {
                String candidate = line.length() == 0 ? w : line + " " + w;
                if (paint.measureText(candidate) <= maxWidth) {
                    line = new StringBuilder(candidate);
                } else {
                    if (line.length() > 0) result.add(line.toString());
                    line = new StringBuilder(w);
                }
            }
            if (line.length() > 0) result.add(line.toString());
        }
        return result;
    }

    public static void exportPageToTxt(OutputStream out, String notebookName, NoteModel page) throws Exception {
        out.write(page.formatAsPlainText(notebookName).getBytes(StandardCharsets.UTF_8));
    }

    public static void exportPageToDocx(OutputStream out, String notebookName, NoteModel page) throws Exception {
        try (ZipOutputStream zos = new ZipOutputStream(out)) {
            writeZipEntry(zos, "[Content_Types].xml",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                            + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                            + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                            + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                            + "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>"
                            + "</Types>");

            writeZipEntry(zos, "_rels/.rels",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                            + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>"
                            + "</Relationships>");

            StringBuilder body = new StringBuilder();
            String title = (page.title != null && !page.title.trim().isEmpty()) ? page.title.trim() : "Apunte";
            body.append(docxParagraph(title, true));
            body.append(docxParagraph("Cuaderno Policial · " + (notebookName != null ? notebookName : "") + " · " + page.getFormattedDate(), false));
            body.append(docxParagraph("", false));

            String content = page.content != null ? page.content : "";
            for (String line : content.split("\n", -1)) {
                body.append(docxParagraph(line, false));
            }

            String docXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                    + "<w:body>" + body + "</w:body></w:document>";
            writeZipEntry(zos, "word/document.xml", docXml);
        }
    }

    private static void writeZipEntry(ZipOutputStream zos, String name, String content) throws Exception {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private static String docxParagraph(String text, boolean bold) {
        String esc = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        String rPr = bold ? "<w:rPr><w:b/><w:sz w:val=\"28\"/></w:rPr>" : "";
        return "<w:p><w:r>" + rPr + "<w:t xml:space=\"preserve\">" + esc + "</w:t></w:r></w:p>";
    }
}
