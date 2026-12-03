package de.timecraft.material.service;

import de.timecraft.material.model.Kostenuebersicht;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Rechnungsbetraege eines Projekts (FA-M4-K1): Brutto = (Personal + Material) x (1 + Marge) x (1 + MwSt).
 * Jeder Schritt wird kaufmaennisch auf zwei Stellen gerundet (QA-M4-03).
 *
 * @param projektname Projekt
 * @param datum Rechnungsdatum
 * @param personalkosten Personalkosten
 * @param materialkosten Materialkosten (EK)
 * @param selbstkosten Personal plus Material
 * @param gewinnzuschlag Gewinnmarge auf die Selbstkosten
 * @param netto Selbstkosten plus Gewinnzuschlag
 * @param mehrwertsteuer Mehrwertsteuer auf den Nettobetrag
 * @param brutto Rechnungsbetrag
 *
 * @author Tharsan Arumuganathar
 */
public record Rechnung(String projektname, LocalDate datum, BigDecimal personalkosten, BigDecimal materialkosten,
        BigDecimal selbstkosten, BigDecimal gewinnzuschlag, BigDecimal netto, BigDecimal mehrwertsteuer,
        BigDecimal brutto) {

    /** Gewinnmarge fest im Code (Entscheidung Tharsan Arumuganathar, 02.12.2026). */
    public static final BigDecimal GEWINNMARGE = new BigDecimal("0.15");
    /** Regelsteuersatz. */
    public static final BigDecimal MWST = new BigDecimal("0.19");

    /**
     * @param projektname Projekt
     * @param datum Rechnungsdatum
     * @param kosten Gesamtauftragskosten aus dem KostenService
     * @return berechnete Rechnung
     */
    static Rechnung aus(String projektname, LocalDate datum, Kostenuebersicht kosten) {
        BigDecimal selbstkosten = kosten.gesamtkosten();
        BigDecimal netto = Betraege.runden(selbstkosten.multiply(BigDecimal.ONE.add(GEWINNMARGE)));
        BigDecimal brutto = Betraege.runden(netto.multiply(BigDecimal.ONE.add(MWST)));
        return new Rechnung(projektname, datum, kosten.personalkosten(), kosten.materialkosten(), selbstkosten,
                netto.subtract(selbstkosten), netto, brutto.subtract(netto), brutto);
    }
}
