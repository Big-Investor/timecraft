package de.timecraft.antraege.service;

import static de.timecraft.antraege.Beispiele.JONAS;
import static de.timecraft.antraege.Beispiele.LENA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

import de.timecraft.antraege.Beispiele;
import de.timecraft.antraege.M5Testumgebung;
import de.timecraft.antraege.model.Antragsstatus;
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
 * QA-M5-01 (JUnit- und Integrationstest): Fachdaten werden nur nach erfolgreicher Genehmigung geändert.
 * Der Test läuft mit echten Transaktionen (Spring, Testdatenbank). Die Zeiterfassung (M2) ist ein
 * Mockito-Mock: Er zeigt, ob M5 eine Abwesenheit übernehmen lässt, und meldet auf Wunsch einen
 * Speicherfehler. Dabei wird auch QA-M5-02 (atomare Speicherung, Rollback) geprüft.
 * <pre>
 * Schritt                                  Abwesenheit an M2   Antrag
 * Antrag gestellt                          nein                OFFEN
 * anderer Antrag abgelehnt                 nein                ABGELEHNT
 * Genehmigung, M2 meldet Speicherfehler    Rollback            bleibt OFFEN
 * Genehmigung erfolgreich                  ja                  GENEHMIGT
 * </pre>
 *
 * @author Alper Sayar
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(M5Testumgebung.class)
class FachdatenNurNachGenehmigungTest {

    private static final LocalDate MONTAG = LocalDate.of(2026, 12, 7);
    private static final LocalDate FREITAG = LocalDate.of(2026, 12, 11);

    @Autowired
    private AntragService antraege;

    @Autowired
    private EntscheidungService entscheidung;

    @Autowired
    private AntragRepository repository;

    @Autowired
    private MitarbeiterAuskunft mitarbeiter;

    @Autowired
    private AbwesenheitsUebernahme abwesenheiten;

    @BeforeEach
    void auskuenfte() {
        reset(mitarbeiter, abwesenheiten);
        Beispiele.auskuenfte(mitarbeiter, abwesenheiten, 30);
    }

    @AfterEach
    void aufraeumen() {
        repository.deleteAll();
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
        long urlaub = urlaubBeantragen(MONTAG, FREITAG);
        long anderer = urlaubBeantragen(MONTAG.plusDays(7), MONTAG.plusDays(7));
        verify(abwesenheiten, never()).uebernehmen(anyLong(), anyLong(), any(), any(), any());

        entscheidung.ablehnen(LENA, Rolle.PROJEKTLEITUNG, anderer, "Montage in dieser Woche");
        assertEquals(Antragsstatus.ABGELEHNT, status(anderer));
        verify(abwesenheiten, never()).uebernehmen(anyLong(), anyLong(), any(), any(), any());

        doThrow(new FachlicheException("Die Abwesenheit konnte nicht gespeichert werden."))
                .when(abwesenheiten).uebernehmen(anyLong(), anyLong(), any(), any(), any());
        assertThrows(FachlicheException.class, () -> entscheidung.genehmigen(LENA, Rolle.PROJEKTLEITUNG, urlaub, null));
        assertEquals(Antragsstatus.OFFEN, status(urlaub), "Bei einem Fehler wird alles zurückgerollt");

        clearInvocations(abwesenheiten);
        doReturn(100L).when(abwesenheiten).uebernehmen(anyLong(), anyLong(), any(), any(), any());
        entscheidung.genehmigen(LENA, Rolle.PROJEKTLEITUNG, urlaub, null);
        assertEquals(Antragsstatus.GENEHMIGT, status(urlaub));
        verify(abwesenheiten).uebernehmen(urlaub, JONAS, AbwesenheitsArt.URLAUB, MONTAG, FREITAG);
    }
}
