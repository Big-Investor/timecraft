package de.timecraft.antraege.service;

import de.timecraft.antraege.model.Antragstyp;
import de.timecraft.antraege.model.Antragsstatus;
import java.time.LocalDate;

/**
 * Filter der Seite „Anträge prüfen“ (US-M5-05): Typ, Status, Mitarbeiter und Zeitraum.
 * <p>
 * Ein leeres Feld (null) filtert nicht. Der Zeitraum bezieht sich auf den Antragszeitraum (Entscheidung
 * Alper Sayar): bei Abwesenheiten von–bis, bei Zeitkorrekturen der Tag der Buchung, bei einem Storno der
 * Zeitraum der stornierten Abwesenheit. Materialanträge haben keinen solchen Zeitraum, dort zählt der Tag
 * der Einreichung.
 *
 * @author Alper Sayar
 */
public record AntragFilter(Antragstyp typ, Antragsstatus status, Long mitarbeiterId, LocalDate von, LocalDate bis) {

    /** Filter ohne Einschränkung: alle zuständigen Anträge. */
    public static AntragFilter alle() {
        return new AntragFilter(null, null, null, null, null);
    }
}
