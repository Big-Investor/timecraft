package de.timecraft.antraege.service;

import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.JONAS;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.LENA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.timecraft.antraege.M5Testumgebung;
import de.timecraft.antraege.fake.FakeZeiterfassung;
import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.antraege.model.Urlaubsart;
import de.timecraft.antraege.repository.AntragRepository;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * QA-M5-01 (JUnit- und Integrationstest): Fachdaten werden nur nach erfolgreicher Genehmigung geändert.
 * Der Test läuft mit echten Transaktionen (Spring, Testdatenbank); die Zeiterfassung (M2) ist ein Fake,
 * der jede Abwesenheit mitschreibt und auf Wunsch einen Speicherfehler auslöst. Dabei wird auch
 * QA-M5-02 (atomare Speicherung, Rollback) geprüft.
 * <pre>
 * Schritt                                  Abwesenheit in M2   Antrag
 * Antrag gestellt                          keine               OFFEN
 * anderer Antrag abgelehnt                 keine               ABGELEHNT
 * Genehmigung, M2 meldet Speicherfehler    keine (Rollback)    bleibt OFFEN
 * Genehmigung erfolgreich                  angelegt            GENEHMIGT
 * </pre>
 *
 * @author Alper Sayar
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(M5Testumgebung.class)
class FachdatenNurNachGenehmigungTest {

    @Autowired
    private AntragService antraege;

    @Autowired
    private EntscheidungService entscheidung;

    @Autowired
    private AntragRepository repository;

    @Autowired
    private FakeZeiterfassung zeiterfassung;

    @AfterEach
    void aufraeumen() {
        repository.deleteAll();
        zeiterfassung.leeren();
    }

    private long urlaubBeantragen(LocalDate von, LocalDate bis) {
        return antraege.abwesenheitBeantragen(JONAS, Rolle.MITARBEITER,
                new AbwesenheitsDaten(AbwesenheitsArt.URLAUB, Urlaubsart.ERHOLUNGSURLAUB, von, bis, null)).getId();
    }

    private Antragsstatus status(long antragId) {
        return repository.findById(antragId).orElseThrow().getStatus();
    }

    @Test
    void fachdatenAendernSichNurNachErfolgreicherGenehmigung() {
        long urlaub = urlaubBeantragen(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 11));
        long anderer = urlaubBeantragen(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 14));
        assertTrue(zeiterfassung.abwesenheiten().isEmpty(), "Ein Antrag allein ändert keine Fachdaten");

        entscheidung.ablehnen(LENA, Rolle.PROJEKTLEITUNG, anderer, "Montage in dieser Woche");
        assertEquals(Antragsstatus.ABGELEHNT, status(anderer));
        assertTrue(zeiterfassung.abwesenheiten().isEmpty(), "Eine Ablehnung ändert keine Fachdaten");

        zeiterfassung.setzeFehlermodus(true);
        assertThrows(FachlicheException.class, () -> entscheidung.genehmigen(LENA, Rolle.PROJEKTLEITUNG, urlaub, null));
        assertEquals(Antragsstatus.OFFEN, status(urlaub), "Bei einem Fehler wird alles zurückgerollt");
        assertTrue(zeiterfassung.abwesenheiten().isEmpty());

        zeiterfassung.setzeFehlermodus(false);
        entscheidung.genehmigen(LENA, Rolle.PROJEKTLEITUNG, urlaub, null);
        assertEquals(Antragsstatus.GENEHMIGT, status(urlaub));
        assertEquals(1, zeiterfassung.abwesenheiten().size());
        assertEquals(urlaub, zeiterfassung.abwesenheiten().get(0).antragId());
        assertEquals(LocalDate.of(2026, 12, 7), zeiterfassung.abwesenheiten().get(0).von());
        assertEquals(LocalDate.of(2026, 12, 11), zeiterfassung.abwesenheiten().get(0).bis());
    }
}
