package de.timecraft.antraege.service;

import static de.timecraft.antraege.Beispiele.JONAS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.reset;

import de.timecraft.antraege.Beispiele;
import de.timecraft.antraege.M5Testumgebung;
import de.timecraft.antraege.model.Abwesenheitsantrag;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * QA-M5-06 (Negativtest): Ungültige Eingaben erzeugen verständliche Hinweise ohne Teilspeicherung.
 * Jonas hat im Jahr einen Urlaubsanspruch von 5 Tagen (M1 und M2 sind Mockito-Mocks, siehe M5Testumgebung).
 * Eine Woche von Montag bis Freitag sind genau 5 Arbeitstage.
 *
 * @author Alper Sayar
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(M5Testumgebung.class)
class UngueltigeEingabenTest {

    private static final LocalDate MONTAG = LocalDate.of(2026, 12, 7);
    private static final LocalDate FREITAG = LocalDate.of(2026, 12, 11);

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

    private static AbwesenheitsDaten urlaub(LocalDate von, LocalDate bis) {
        return new AbwesenheitsDaten(AbwesenheitsArt.URLAUB, Urlaubsart.ERHOLUNGSURLAUB, von, bis, "Familie");
    }

    @Test
    void ungueltigeEingabenWerdenGemeldetUndNichtGespeichert() {
        // Ende vor Beginn: verständliche Meldung, nichts gespeichert
        FachlicheException verkehrt = assertThrows(FachlicheException.class,
                () -> antraege.abwesenheitBeantragen(JONAS, Rolle.MITARBEITER, urlaub(FREITAG, MONTAG)));
        assertEquals("Das Ende darf nicht vor dem Beginn liegen.", verkehrt.getMessage());
        assertEquals(0, repository.count());

        // Ein Tag mehr als der Resturlaub (6 von 5): Meldung, nichts gespeichert
        FachlicheException zuViel = assertThrows(FachlicheException.class,
                () -> antraege.abwesenheitBeantragen(JONAS, Rolle.MITARBEITER, urlaub(MONTAG, MONTAG.plusDays(7))));
        assertEquals("Der Urlaub übersteigt Ihren Resturlaub für 2026 (noch 5 Tage).", zuViel.getMessage());
        assertEquals(0, repository.count());

        // Gültiger Antrag (genau der Resturlaub) wird vollständig gespeichert
        long id = antraege.abwesenheitBeantragen(JONAS, Rolle.MITARBEITER, urlaub(MONTAG, FREITAG)).getId();
        assertEquals(1, repository.count());
        Abwesenheitsantrag gespeichert = (Abwesenheitsantrag) repository.findById(id).orElseThrow();
        assertEquals(MONTAG, gespeichert.getVon());
        assertEquals(FREITAG, gespeichert.getBis());
        assertEquals("Familie", gespeichert.getBegruendung());
    }
}
