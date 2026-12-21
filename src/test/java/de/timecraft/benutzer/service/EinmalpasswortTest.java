package de.timecraft.benutzer.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.benutzer.model.Benutzer;
import de.timecraft.benutzer.model.Mitarbeiter;
import de.timecraft.benutzer.repository.BenutzerRepository;
import de.timecraft.geruest.common.FachlicheException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Einmalpasswort per E-Mail (FA-M1-08, FA-M1-09), ohne Datenbank und ohne echten Mailversand:
 * QA-M1-11 (Test mit simuliertem Versandfehler) und QA-M1-12 (JUnit-Test mit abgelaufenem Einmalpasswort).
 *
 * @author Alper Sayar
 */
class EinmalpasswortTest {

    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    /** Fester Versandzeitpunkt (10:00 Uhr in Berlin), damit der Test nicht von der echten Uhrzeit abhängt. */
    private static final Instant VERSAND = Instant.parse("2026-12-08T09:00:00Z");

    private final BCryptPasswordEncoder verschluesselung = new BCryptPasswordEncoder();
    private final PasswortService passwortService = new PasswortService(verschluesselung, Clock.fixed(VERSAND, BERLIN));
    private final MailService mailService = mock(MailService.class);
    private final BenutzerRepository repository = mock(BenutzerRepository.class);
    private final EinmalpasswortVersand versand = new EinmalpasswortVersand(passwortService, mailService, repository);

    /** Testmitarbeiter Jonas mit E-Mail-Adresse und dem angegebenen Passwort als Hash. */
    private Mitarbeiter jonasMitPasswort(String passwort) {
        Benutzer benutzer = new Benutzer("jbecker", Rolle.MITARBEITER);
        benutzer.setPasswortHash(verschluesselung.encode(passwort));
        Mitarbeiter mitarbeiter = new Mitarbeiter(benutzer, "P-1", "Jonas", "Becker");
        mitarbeiter.setEmail("jonas.becker@timecraft.de");
        return mitarbeiter;
    }

    /** QA-M1-11: Schlägt der Versand fehl, bleibt das bisherige Passwort gültig und nichts wird gespeichert. */
    @Test
    void versandfehlerLaesstDasBisherigePasswortGueltig() {
        Mitarbeiter jonas = jonasMitPasswort("hobel123");
        when(mailService.senden(any())).thenThrow(
                new FachlicheException("Die E-Mail konnte nicht gesendet werden. Bitte versuchen Sie es erneut."));

        FachlicheException fehler = assertThrows(FachlicheException.class, () -> versand.sendenUndSpeichern(jonas));

        assertEquals("Die E-Mail konnte nicht gesendet werden. Bitte versuchen Sie es erneut.", fehler.getMessage());
        Benutzer benutzer = jonas.getBenutzer();
        assertTrue(passwortService.passt("hobel123", benutzer.getPasswortHash()));
        assertNull(benutzer.getEinmalpasswortHash());
        assertFalse(benutzer.isPasswortAenderungNoetig());
        verify(mailService).senden(any());
        verify(repository, never()).save(any());
    }

    /** QA-M1-12: Ein verschicktes Einmalpasswort gilt genau 24 Stunden, danach ist es abgelaufen. */
    @Test
    void einmalpasswortIstNach24StundenAbgelaufen() {
        Mitarbeiter jonas = jonasMitPasswort("hobel123");
        when(mailService.senden(any())).thenReturn("E-Mail wurde zugestellt.");

        versand.sendenUndSpeichern(jonas);

        Benutzer benutzer = jonas.getBenutzer();
        assertNull(benutzer.getPasswortHash());
        assertTrue(benutzer.isPasswortAenderungNoetig());
        verify(repository).save(benutzer);
        assertFalse(abgelaufenNach(benutzer, Duration.ZERO));
        assertFalse(abgelaufenNach(benutzer, Duration.ofHours(24)));
        assertTrue(abgelaufenNach(benutzer, Duration.ofHours(24).plusMinutes(1)));
    }

    /** Prüft den Ablauf mit einer Uhr, die die angegebene Zeit nach dem Versand steht. */
    private boolean abgelaufenNach(Benutzer benutzer, Duration spaeter) {
        Clock uhr = Clock.fixed(VERSAND.plus(spaeter), BERLIN);
        return new PasswortService(verschluesselung, uhr).einmalpasswortAbgelaufen(benutzer);
    }
}
