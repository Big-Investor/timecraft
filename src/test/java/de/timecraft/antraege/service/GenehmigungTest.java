package de.timecraft.antraege.service;

import static de.timecraft.antraege.Beispiele.FESTE_UHR;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.JONAS;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.LENA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.timecraft.antraege.M5Testumgebung;
import de.timecraft.antraege.fake.FakeZeiterfassung;
import de.timecraft.antraege.model.Antrag;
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
 * Genehmigung eines Urlaubs mit echten Transaktionen (Spring, Testdatenbank, Fake für M2):
 * Ein Fehler in der Zeiterfassung rollt alles zurück, der Antrag bleibt offen (QA-M5-02, QA-M5-01);
 * eine erfolgreiche Genehmigung übernimmt die Abwesenheit (FA-M5-13) und ist nur einmal möglich (FA-M5-16).
 *
 * @author Alper Sayar
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(M5Testumgebung.class)
class GenehmigungTest {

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

    @Test
    void genehmigungIstAtomarUndNurEinmalMoeglich() {
        long id = antraege.abwesenheitBeantragen(JONAS, Rolle.MITARBEITER, new AbwesenheitsDaten(
                AbwesenheitsArt.URLAUB, Urlaubsart.ERHOLUNGSURLAUB, LocalDate.of(2026, 12, 7),
                LocalDate.of(2026, 12, 11), "Familie")).getId();

        // Die Zeiterfassung (M2) kann nicht speichern: Alles wird zurückgerollt.
        zeiterfassung.setzeFehlermodus(true);
        assertThrows(FachlicheException.class, () -> entscheidung.genehmigen(LENA, Rolle.PROJEKTLEITUNG, id, "ok"));
        Antrag offen = repository.findById(id).orElseThrow();
        assertEquals(Antragsstatus.OFFEN, offen.getStatus());
        assertNull(offen.getEntscheiderId());
        assertTrue(zeiterfassung.abwesenheiten().isEmpty());

        // Danach klappt es: Antrag und Abwesenheit werden gemeinsam gespeichert.
        zeiterfassung.setzeFehlermodus(false);
        entscheidung.genehmigen(LENA, Rolle.PROJEKTLEITUNG, id, "Viel Erholung");
        Antrag genehmigt = repository.findById(id).orElseThrow();
        assertEquals(Antragsstatus.GENEHMIGT, genehmigt.getStatus());
        assertEquals(LENA, genehmigt.getEntscheiderId());
        assertEquals(FESTE_UHR.instant(), genehmigt.getEntschiedenAm());
        assertEquals("Viel Erholung", genehmigt.getEntscheidungshinweis());
        assertEquals(1, zeiterfassung.abwesenheiten().size());
        assertEquals(id, zeiterfassung.abwesenheiten().get(0).antragId());

        // Ein zweites Mal entscheiden geht nicht.
        FachlicheException doppelt = assertThrows(FachlicheException.class,
                () -> entscheidung.ablehnen(LENA, Rolle.PROJEKTLEITUNG, id, "doch nicht"));
        assertEquals("Der Antrag wurde bereits entschieden.", doppelt.getMessage());
        assertEquals(Antragsstatus.GENEHMIGT, repository.findById(id).orElseThrow().getStatus());
    }
}
