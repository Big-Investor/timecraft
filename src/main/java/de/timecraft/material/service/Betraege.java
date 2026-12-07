package de.timecraft.material.service;

import de.timecraft.geruest.common.FachlicheException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Rundung auf zwei Nachkommastellen (QA-M4-03) und Pruefung von Preis- und Mengeneingaben.
 *
 * @author Tharsan Arumuganathar
 */
final class Betraege {

    /** Groesster Wert, der in NUMERIC(10,2) passt. */
    static final BigDecimal HOECHSTWERT = new BigDecimal("99999999.99");

    private Betraege() {
    }

    /**
     * @param wert Betrag oder Menge
     * @return kaufmaennisch (HALF_UP) auf zwei Nachkommastellen gerundet
     */
    static BigDecimal runden(BigDecimal wert) {
        return wert.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * @param menge eingegebene Menge
     * @param feld Feldname fuer die Meldung, z. B. "die Soll-Menge"
     * @return gerundete Menge, groesser als 0
     */
    static BigDecimal pruefeMenge(BigDecimal menge, String feld) {
        BigDecimal gerundet = gerundeteEingabe(menge, feld);
        if (gerundet.signum() <= 0) {
            throw new FachlicheException("Bitte geben Sie " + feld + " größer als 0 ein.");
        }
        if (gerundet.compareTo(HOECHSTWERT) > 0) {
            throw new FachlicheException("Bitte geben Sie " + feld + " kleiner als 100.000.000 ein.");
        }
        return gerundet;
    }

    /**
     * @param preis eingegebener Preis
     * @param feld Feldname fuer die Meldung, z. B. "den Einkaufspreis"
     * @return gerundeter Preis, nicht negativ
     */
    static BigDecimal pruefePreis(BigDecimal preis, String feld) {
        BigDecimal gerundet = gerundeteEingabe(preis, feld);
        if (gerundet.signum() < 0) {
            throw new FachlicheException("Bitte geben Sie " + feld + " ohne Minuszeichen ein.");
        }
        if (gerundet.compareTo(HOECHSTWERT) > 0) {
            throw new FachlicheException("Bitte geben Sie " + feld + " kleiner als 100.000.000 € ein.");
        }
        return gerundet;
    }

    private static BigDecimal gerundeteEingabe(BigDecimal wert, String feld) {
        if (wert == null) {
            throw new FachlicheException("Bitte geben Sie " + feld + " ein.");
        }
        return runden(wert);
    }
}
