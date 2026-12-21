package de.timecraft.kalender.service;

import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.projekte.api.ProjektInfo;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Set;

/**
 * Gemeinsame Hilfen der Kalendertests: Ortszeiten in Europe/Berlin, Personen und Projekte.
 *
 * @author Bennet Antonio Brinkmeier
 */
final class Testdaten {

    static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

    private Testdaten() {
    }

    /** Ortszeit wie "2026-10-20T07:00" als Zeitpunkt in Europe/Berlin. */
    static Instant instant(String ortszeit) {
        return LocalDateTime.parse(ortszeit).atZone(BERLIN).toInstant();
    }

    /** Projekt mit Beispielwerten; wichtig sind ID, Name, Projektleitung und ob es aktiv ist. */
    static ProjektInfo projekt(long id, String name, long projektleitung, boolean aktiv) {
        return new ProjektInfo(id, name, LocalDate.of(2026, 1, 1), null, projektleitung, aktiv, BigDecimal.ZERO);
    }

    /** Person mit Beispielwerten; nur ID, Name, Rolle und aktiv sind fuer den Kalender wichtig. */
    static MitarbeiterInfo person(long id, String vorname, String nachname, Rolle rolle, boolean aktiv) {
        return new MitarbeiterInfo(id, "P" + id, vorname, nachname, rolle, aktiv, null, LocalDate.of(1990, 1, 1),
                new BigDecimal("40"), Set.of(), LocalDate.of(2026, 1, 1), 0);
    }
}
