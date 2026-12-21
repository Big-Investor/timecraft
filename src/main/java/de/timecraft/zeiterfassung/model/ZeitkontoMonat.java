package de.timecraft.zeiterfassung.model;

import java.time.YearMonth;

/**
 * Das Zeitkonto eines Monats, alle Werte in Minuten (FA-M2-16, FA-M2-17).
 *
 * @param monat              der Monat
 * @param sollMinuten        Arbeitszeit laut Arbeitszeitmodell, ohne Feiertage und genehmigte Abwesenheiten
 * @param istMinuten         Netto-Arbeitszeit der abgeschlossenen Zeiteinträge
 * @param saldoMonatMinuten  Ist minus Soll in diesem Monat
 * @param gesamtsaldoMinuten Saldo seit Beginn des Zeitkontos, mit Startsaldo
 *
 * @author Noah Cipa
 */
public record ZeitkontoMonat(YearMonth monat, int sollMinuten, int istMinuten, int saldoMonatMinuten,
        int gesamtsaldoMinuten) {
}
