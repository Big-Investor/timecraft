package de.timecraft.material.service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Schreibt eine Rechnung als PDF (OpenPDF).
 *
 * @author Tharsan Arumuganathar
 */
final class RechnungPdf {

    private static final Font TITEL = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
    private static final Font NORMAL = FontFactory.getFont(FontFactory.HELVETICA, 11);
    private static final Font FETT = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);

    private RechnungPdf() {
    }

    /**
     * @param rechnung berechnete Rechnung
     * @return PDF-Datei als Bytes
     */
    static byte[] erzeuge(Rechnung rechnung) {
        ByteArrayOutputStream ausgabe = new ByteArrayOutputStream();
        Document dokument = new Document(PageSize.A4, 56, 56, 56, 56);
        PdfWriter.getInstance(dokument, ausgabe);
        dokument.open();
        dokument.add(new Paragraph("Rechnung", TITEL));
        dokument.add(new Paragraph("Projekt: " + rechnung.projektname(), NORMAL));
        dokument.add(new Paragraph("Rechnungsdatum: "
                + rechnung.datum().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")), NORMAL));
        dokument.add(new Paragraph(" "));

        PdfPTable tabelle = new PdfPTable(new float[] {3, 1});
        tabelle.setWidthPercentage(100);
        zeile(tabelle, "Personalkosten", rechnung.personalkosten(), NORMAL);
        zeile(tabelle, "Materialkosten", rechnung.materialkosten(), NORMAL);
        zeile(tabelle, "Selbstkosten", rechnung.selbstkosten(), FETT);
        zeile(tabelle, "Gewinnzuschlag " + prozent(Rechnung.GEWINNMARGE), rechnung.gewinnzuschlag(), NORMAL);
        zeile(tabelle, "Nettobetrag", rechnung.netto(), FETT);
        zeile(tabelle, "Mehrwertsteuer " + prozent(Rechnung.MWST), rechnung.mehrwertsteuer(), NORMAL);
        zeile(tabelle, "Rechnungsbetrag (brutto)", rechnung.brutto(), FETT);
        dokument.add(tabelle);
        dokument.close();
        return ausgabe.toByteArray();
    }

    private static void zeile(PdfPTable tabelle, String text, BigDecimal betrag, Font schrift) {
        tabelle.addCell(zelle(text, schrift, Element.ALIGN_LEFT));
        tabelle.addCell(zelle(NumberFormat.getCurrencyInstance(Locale.GERMANY).format(betrag), schrift,
                Element.ALIGN_RIGHT));
    }

    private static PdfPCell zelle(String text, Font schrift, int ausrichtung) {
        PdfPCell zelle = new PdfPCell(new Phrase(text, schrift));
        zelle.setBorder(Rectangle.BOTTOM);
        zelle.setPadding(6);
        zelle.setHorizontalAlignment(ausrichtung);
        return zelle;
    }

    private static String prozent(BigDecimal satz) {
        return satz.movePointRight(2).stripTrailingZeros().toPlainString() + " %";
    }
}
