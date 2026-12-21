package de.timecraft.zeiterfassung.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Das Zeitkonto des laufenden Jahres: der Saldo am Anfang und je Monat eine Zeile (FA-M2-17).
 *
 * @param anfangssaldoDatum   1. Januar oder das Startdatum, wenn das Zeitkonto erst in diesem Jahr beginnt
 * @param anfangssaldoMinuten Startsaldo aus M1, dazu die Vorjahre, wenn das Zeitkonto älter ist
 * @param monate              die Monate bis zum laufenden Monat, der älteste zuerst
 *
 * @author Noah Cipa
 */
public record Zeitkontouebersicht(LocalDate anfangssaldoDatum, int anfangssaldoMinuten,
        List<ZeitkontoZeile> monate) {
}
