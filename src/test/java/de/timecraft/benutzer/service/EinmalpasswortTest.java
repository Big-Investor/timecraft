package de.timecraft.benutzer.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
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
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Einmalpasswort per E-Mail (FA-M1-08, FA-M1-09, QA-M1-11), ohne Datenbank und ohne echten Mailversand.
 * <pre>
 * Eingabe          gültig                       ungültig
 * E-Mail-Adresse   Text@Text.Endung             leer, ohne @, nichts vor @, kein Punkt nach @,
 *                                               Punkt direkt nach @, Punkt am Ende, Leerzeichen
 * Mailversand      erfolgreich: Passwort wird   Fehler: Konto bleibt unverändert,
 *                  danach gespeichert           altes Passwort gilt weiter
 * </pre>
 *
 * @author Alper Sayar
 */
class EinmalpasswortTest {

    /** Feste Uhr: 08.12.2026 um 10:00 Uhr in Berlin. */
    private final Clock uhr = Clock.fixed(Instant.parse("2026-12-08T09:00:00Z"), ZoneId.of("Europe/Berlin"));
    private final PasswortService passwortService = new PasswortService(new BCryptPasswordEncoder(), uhr);

    /** Äquivalenzklassen der E-Mail-Adresse; die kürzeste gültige Adresse ist ein Grenzfall. */
    @ParameterizedTest
    @CsvSource({
        "jonas.becker@timecraft.de, true",
        "j@t.de, true",
        "'', false",
        "jonas.becker.timecraft.de, false",
        "@timecraft.de, false",
        "jonas@timecraftde, false",
        "jonas@.de, false",
        "jonas@timecraft.de., false",
        "jonas becker@timecraft.de, false"})
    void mailEntstehtNurMitGueltigerAdresse(String adresse, boolean gueltig) {
        if (gueltig) {
            EinmalpasswortMail mail = assertDoesNotThrow(
                    () -> EinmalpasswortMail.erstellen(adresse, "Jonas Becker", "jbecker", "hobel123"));
            assertEquals(adresse, mail.empfaenger());
            assertEquals("Ihr Einmalpasswort für TimeCraft", mail.betreff());
            assertTrue(mail.text().contains("Benutzername: jbecker"));
            assertTrue(mail.text().contains("Einmalpasswort: hobel123"));
        } else {
            assertThrows(FachlicheException.class,
                    () -> EinmalpasswortMail.erstellen(adresse, "Jonas Becker", "jbecker", "hobel123"));
        }
    }

    /** Erst senden, dann speichern: Ein Versandfehler darf das bisherige Passwort nicht ungültig machen. */
    @Test
    void erstNachErfolgreichemVersandWirdDasEinmalpasswortGespeichert() {
        MailService mailService = mock(MailService.class);
        BenutzerRepository repository = mock(BenutzerRepository.class);
        EinmalpasswortVersand versand = new EinmalpasswortVersand(passwortService, mailService, repository);
        Benutzer benutzer = new Benutzer("jbecker", Rolle.MITARBEITER);
        benutzer.setPasswortHash("alter-hash");
        Mitarbeiter mitarbeiter = new Mitarbeiter(benutzer, "P-1", "Jonas", "Becker");
        mitarbeiter.setEmail("jonas.becker@timecraft.de");

        when(mailService.senden(any())).thenThrow(new FachlicheException("Die E-Mail konnte nicht gesendet werden."));
        assertThrows(FachlicheException.class, () -> versand.sendenUndSpeichern(mitarbeiter));
        assertEquals("alter-hash", benutzer.getPasswortHash());
        assertNull(benutzer.getEinmalpasswortHash());
        verify(repository, never()).save(any());

        ArgumentCaptor<EinmalpasswortMail> gesendet = ArgumentCaptor.forClass(EinmalpasswortMail.class);
        doReturn("E-Mail wurde zugestellt.").when(mailService).senden(gesendet.capture());
        assertEquals("E-Mail wurde zugestellt.", versand.sendenUndSpeichern(mitarbeiter));
        String einmalpasswort = gesendet.getValue().text().split("Einmalpasswort: ")[1].split("\n")[0];
        assertTrue(passwortService.passt(einmalpasswort, benutzer.getEinmalpasswortHash()));
        assertNull(benutzer.getPasswortHash());
        assertTrue(benutzer.isPasswortAenderungNoetig());
        assertEquals(uhr.instant().atZone(uhr.getZone()).toLocalDateTime().plusHours(24),
                benutzer.getEinmalpasswortGueltigBis());
        verify(repository).save(benutzer);
    }
}
