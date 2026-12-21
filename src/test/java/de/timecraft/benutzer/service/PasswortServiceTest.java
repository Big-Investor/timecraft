package de.timecraft.benutzer.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import de.timecraft.geruest.common.FachlicheException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Testet die Passwortregeln (QA-M1-03) mit Äquivalenzklassen.
 *
 * @author Leon-Selim Kannenberg
 */
class PasswortServiceTest {

    /** Feste Uhr: 14.11.2026 um 10:00 Uhr in Berlin. */
    private final Clock uhr = Clock.fixed(Instant.parse("2026-11-14T09:00:00Z"), ZoneId.of("Europe/Berlin"));
    private final PasswortService passwortService = new PasswortService(new BCryptPasswordEncoder(), uhr);

    /** Äquivalenzklassen: gültiges Passwort, zu kurz (7 Zeichen), ohne Ziffer. */
    @Test
    void passwortregeln() {
        // Gültig: mindestens 8 Zeichen und eine Ziffer
        assertDoesNotThrow(() -> passwortService.pruefeRegeln("hobel123"));

        // Ungültig: zu kurz (7 Zeichen)
        FachlicheException zuKurz = assertThrows(FachlicheException.class,
                () -> passwortService.pruefeRegeln("hobel12"));
        assertEquals("Das Passwort muss mindestens 8 Zeichen lang sein.", zuKurz.getMessage());

        // Ungültig: keine Ziffer
        FachlicheException ohneZiffer = assertThrows(FachlicheException.class,
                () -> passwortService.pruefeRegeln("hobelbank"));
        assertEquals("Das Passwort muss mindestens eine Ziffer enthalten.", ohneZiffer.getMessage());
    }
}
