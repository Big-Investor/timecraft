package de.timecraft.zeiterfassung.model;

import java.time.LocalDate;

import de.timecraft.zeiterfassung.api.AbwesenheitsArt;

/**
 * Eine Zeile im Abwesenheitskalender eines Monats (FA-M2-20).
 *
 * @param mitarbeiterId ID der abwesenden Person
 * @param name          Vor- und Nachname
 * @param von           erster Tag der Abwesenheit, kann vor dem angezeigten Monat liegen
 * @param bis           letzter Tag der Abwesenheit, kann nach dem angezeigten Monat liegen
 * @param art           null, wenn die angemeldete Person die Art nicht sehen darf
 * @param arbeitstage   zählt nur die Arbeitstage im angezeigten Monat
 *
 * @author Noah Cipa
 */
public record AbwesenheitImKalender(long mitarbeiterId, String name, LocalDate von, LocalDate bis,
        AbwesenheitsArt art, int arbeitstage) {
}
