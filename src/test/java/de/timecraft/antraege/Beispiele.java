package de.timecraft.antraege;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

/**
 * Feste Uhr fuer die Tests von M5: Freitag, 27.11.2026, 09:00 Uhr in Berlin.
 *
 * @author Alper Sayar
 */
public final class Beispiele {

    public static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    public static final Clock FESTE_UHR = Clock.fixed(Instant.parse("2026-11-27T08:00:00Z"), BERLIN);

    private Beispiele() {
    }
}
