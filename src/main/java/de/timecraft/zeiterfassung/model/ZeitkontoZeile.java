package de.timecraft.zeiterfassung.model;

import java.time.LocalDate;

/**
 * Ein Monat der Jahresübersicht.
 *
 * @param konto   Soll, Ist und Saldo des Monats
 * @param laufend true beim laufenden Monat
 * @param ab      Startdatum des Zeitkontos, nur im Startmonat gesetzt, sonst null
 * @param bis     letzter gerechneter Tag, nur im laufenden Monat gesetzt, sobald dort ein Tag gerechnet ist, sonst
 *                null
 *
 * @author Noah Cipa
 */
public record ZeitkontoZeile(ZeitkontoMonat konto, boolean laufend, LocalDate ab, LocalDate bis) {
}
