package de.timecraft.antraege.service;

import de.timecraft.zeiterfassung.api.Standort;
import java.time.Instant;

/**
 * Eingaben für eine Zeitkorrektur: betroffene Buchung und gewünschter Stand (Projekt null = ohne Projekt).
 *
 * @author Alper Sayar
 */
public record ZeitkorrekturDaten(Long zeiteintragId, Instant neuerBeginn, Instant neuesEnde, Standort neuerStandort,
        Long neuesProjektId, String begruendung) {
}
