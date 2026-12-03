package de.timecraft.benutzer.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.benutzer.model.Benutzer;
import de.timecraft.geruest.common.FachlicheException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Testet die Passwortregeln (QA-M1-03) und die Gültigkeit des Einmalpassworts (QA-M1-12).
 *
 * @author Leon-Selim Kannenberg
 */
class PasswortServiceTest {

    /** Feste Uhr: 14.11.2026 um 10:00 Uhr in Berlin. */
    private final Clock uhr = Clock.fixed(Instant.parse("2026-11-14T09:00:00Z"), ZoneId.of("Europe/Berlin"));
    private final PasswortService passwortService = new PasswortService(new BCryptPasswordEncoder(), uhr);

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

    @Test
    void einmalpasswortGiltHoechstens24Stunden() {
        Benutzer benutzer = new Benutzer("j.becker", Rolle.MITARBEITER);
        passwortService.einmalpasswortSetzen(benutzer, "Xy7kLmNp2qRs");

        // Gültig bis morgen 10:00 Uhr, danach muss ein eigenes Passwort gesetzt werden
        assertEquals(LocalDateTime.of(2026, 11, 15, 10, 0), benutzer.getEinmalpasswortGueltigBis());
        assertTrue(benutzer.isPasswortAenderungNoetig());
        assertFalse(passwortService.einmalpasswortAbgelaufen(benutzer));

        // Ein Einmalpasswort, das schon um 9:59 Uhr abgelaufen ist, gilt nicht mehr
        benutzer.setEinmalpasswort("hash", LocalDateTime.of(2026, 11, 14, 9, 59));
        assertTrue(passwortService.einmalpasswortAbgelaufen(benutzer));
    }
}
