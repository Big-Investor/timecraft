package de.timecraft.zeiterfassung.model;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/**
 * Ein Tag der Zeitenübersicht.
 *
 * @param datum       der Tag
 * @param feiertag    Name des Feiertags, sonst null
 * @param abwesenheit genehmigte Abwesenheit an diesem Arbeitstag, sonst null
 * @param eintraege   Zeiteinträge, die an diesem Tag beginnen, kann leer sein
 * @param summe       Netto-Arbeitszeit des Tages
 *
 * @author Noah Cipa
 */
public record UebersichtTag(LocalDate datum, String feiertag, AbwesenheitsTag abwesenheit,
        List<UebersichtEintrag> eintraege, Duration summe) {
}
