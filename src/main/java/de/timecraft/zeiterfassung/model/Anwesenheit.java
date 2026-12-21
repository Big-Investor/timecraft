package de.timecraft.zeiterfassung.model;

import de.timecraft.zeiterfassung.api.Standort;

/**
 * Eine Zeile der Anwesenheitsübersicht: wer gerade arbeitet, Pause macht oder nicht eingestempelt ist.
 * Bewusst nur Name, Status, Standort und Projekt (FA-M2-23).
 *
 * @author Bennet Antonio Brinkmeier
 */
public record Anwesenheit(long mitarbeiterId, String name, StempelStatus status, Standort standort, Long projektId,
        String projektName) {
}
