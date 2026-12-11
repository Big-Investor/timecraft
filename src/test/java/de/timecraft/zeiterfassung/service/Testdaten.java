package de.timecraft.zeiterfassung.service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;

/**
 * Gemeinsame Testperson der M2-Tests.
 *
 * @author Noah Cipa
 */
final class Testdaten {

    static final long JONAS_BECKER = 1;

    private Testdaten() {
    }

    /** Jonas Becker: 40 Stunden, Montag bis Freitag, Konto ab 01.01.2026, Startsaldo 0. */
    static MitarbeiterInfo jonas() {
        return new MitarbeiterInfo(JONAS_BECKER, "P-1001", "Jonas", "Becker", Rolle.MITARBEITER, true, null,
                LocalDate.of(1994, 3, 12), new BigDecimal("40"),
                Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                LocalDate.of(2026, 1, 1), 0);
    }
}
