package de.timecraft.antraege.service;

import static de.timecraft.antraege.Beispiele.JONAS;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.reset;

import de.timecraft.antraege.Beispiele;
import de.timecraft.antraege.M5Testumgebung;
import de.timecraft.antraege.model.Urlaubsart;
import de.timecraft.antraege.repository.AntragRepository;
import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import de.timecraft.zeiterfassung.api.AbwesenheitsUebernahme;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Äquivalenzklassentest zu QA-M5-06 (Negativtest): Ungültige Eingaben erzeugen verständliche Hinweise
 * ohne Teilspeicherung. Jonas stellt einen Urlaubsantrag; er hat 2026 einen Anspruch von 5 Tagen
 * (M1 und M2 sind Mockito-Mocks).
 * Montag 07.12. bis Freitag 11.12. sind genau 5 Arbeitstage, 12./13.12. ist ein Wochenende.
 * <pre>
 * Eingabe        gültig (wird gespeichert)        ungültig (Meldung, nichts gespeichert)
 * Urlaubsart     angegeben                        fehlt
 * Zeitraum       ein Tag, Ende nach Beginn        Ende vor Beginn, Ende fehlt
 * Arbeitstage    mindestens 1                     nur Wochenende
 * Resturlaub     genau aufgebraucht (5 von 5)     einen Tag zu viel (6 von 5)
 * </pre>
 *
 * @author Alper Sayar
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(M5Testumgebung.class)
class UngueltigeEingabenTest {

    @Autowired
    private AntragService antraege;

    @Autowired
    private AntragRepository repository;

    @Autowired
    private MitarbeiterAuskunft mitarbeiter;

    @Autowired
    private AbwesenheitsUebernahme abwesenheiten;

    @BeforeEach
    void wenigUrlaub() {
        reset(mitarbeiter, abwesenheiten);
        Beispiele.auskuenfte(mitarbeiter, abwesenheiten, 5);
    }

    @AfterEach
    void aufraeumen() {
        repository.deleteAll();
    }

    @ParameterizedTest
    @CsvSource({
        "ERHOLUNGSURLAUB, 2026-12-07, 2026-12-07, ''",
        "ERHOLUNGSURLAUB, 2026-12-07, 2026-12-11, ''",
        ",                2026-12-07, 2026-12-11, Bitte wählen Sie die Urlaubsart.",
        "ERHOLUNGSURLAUB, 2026-12-11, 2026-12-07, Das Ende darf nicht vor dem Beginn liegen.",
        "ERHOLUNGSURLAUB, 2026-12-07,           , Bitte geben Sie Beginn und Ende des Zeitraums an.",
        "ERHOLUNGSURLAUB, 2026-12-12, 2026-12-13, Im gewählten Zeitraum liegt kein Arbeitstag.",
        "ERHOLUNGSURLAUB, 2026-12-07, 2026-12-14, Der Urlaub übersteigt Ihren Resturlaub für 2026 (noch 5 Tage)."})
    void ungueltigeEingabenWerdenGemeldetUndNichtGespeichert(Urlaubsart art, LocalDate von, LocalDate bis,
            String meldung) {
        AbwesenheitsDaten daten = new AbwesenheitsDaten(AbwesenheitsArt.URLAUB, art, von, bis, null);

        if (meldung.isEmpty()) {
            assertDoesNotThrow(() -> antraege.abwesenheitBeantragen(JONAS, Rolle.MITARBEITER, daten));
            assertEquals(1, repository.count());
        } else {
            FachlicheException fehler = assertThrows(FachlicheException.class,
                    () -> antraege.abwesenheitBeantragen(JONAS, Rolle.MITARBEITER, daten));
            assertEquals(meldung, fehler.getMessage());
            assertEquals(0, repository.count(), "Bei ungültiger Eingabe wird nichts gespeichert");
        }
    }
}
