package de.timecraft.antraege.service;

import de.timecraft.antraege.model.Antrag;
import de.timecraft.antraege.model.Antragstyp;
import de.timecraft.zeiterfassung.api.BuchungInfo;

/**
 * Ein Antrag mit allen Daten, die Liste und Prüfung anzeigen (FA-M5-08, FA-M5-11, FA-M5-18).
 * Felder, die für den Typ nicht gelten, sind null.
 *
 * @param bezugsantrag        geänderter oder stornierter Antrag (Änderung/Storno)
 * @param buchung             aktuelle Buchung in M2 (Zeitkorrektur)
 * @param bisherigesProjekt   Projektname der Buchung (Zeitkorrektur)
 * @param gewuenschtesProjekt Projektname laut Antrag (Zeitkorrektur)
 * @param gewuenschteNettoMinuten Dauer des Wunschstands abzüglich der Pause der Buchung (Zeitkorrektur)
 * @param urlaubstage         Urlaubstage laut M2 (Urlaub)
 * @param abwesendImTeam      Teammitglieder mit Abwesenheit im Zeitraum (nur für die Projektleitung)
 * @param teamgroesse         übrige Teammitglieder desselben Vorgesetzten (nur für die Projektleitung)
 * @param sondergenehmigung   unbezahlter Urlaub
 *
 * @author Alper Sayar
 */
public record AntragAnsicht(Antrag antrag, Antragstyp typ, String antragstellerName, String entscheiderName,
        Antrag bezugsantrag, BuchungInfo buchung, String bisherigesProjekt, String gewuenschtesProjekt,
        Integer gewuenschteNettoMinuten, Integer urlaubstage, Integer abwesendImTeam, Integer teamgroesse,
        boolean sondergenehmigung) {
}
