package de.timecraft.antraege.service;

import de.timecraft.zeiterfassung.api.Standort;
import java.time.Instant;

/**
 * Eingaben aus dem Formular für eine Zeitkorrektur: die betroffene Buchung und der gewünschte Stand.
 * <p>
 * Beginn und Ende sind schon Zeitpunkte (die View rechnet Datum und Uhrzeit in Berlin um).
 * {@code neuesProjektId} null heißt „ohne Projekt“. Die alten Werte stehen hier nicht drin, die liest
 * der Service selbst aus M2, damit niemand sie im Formular verfälschen kann.
 *
 * @author Alper Sayar
 */
public record ZeitkorrekturDaten(Long zeiteintragId, Instant neuerBeginn, Instant neuesEnde, Standort neuerStandort,
        Long neuesProjektId, String begruendung) {
}
