package de.timecraft.zeiterfassung.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import de.timecraft.zeiterfassung.api.Standort;
import de.timecraft.zeiterfassung.model.Zeiteintrag;

/**
 * Prüft mit der H2-Testdatenbank, dass ein Zeiteintrag mit Standort und Projekt richtig gespeichert und gelesen wird
 * (FA-M2-01).
 *
 * @author Noah Cipa
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class ZeiteintragRepositoryTest {

    @Autowired
    private ZeiteintragRepository zeiteintragRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void standortUndProjektWerdenGespeichertUndGelesen() {
        Zeiteintrag eintrag = zeiteintragRepository.saveAndFlush(
                new Zeiteintrag(1, Instant.parse("2026-11-02T07:00:00Z"), Standort.HOMEOFFICE, 1024L));
        // Zwischenspeicher leeren, damit der Eintrag wirklich aus der Datenbank gelesen wird.
        entityManager.clear();

        Zeiteintrag gelesen = zeiteintragRepository.findById(eintrag.getId()).orElseThrow();
        assertThat(gelesen.getStandort()).isEqualTo(Standort.HOMEOFFICE);
        assertThat(gelesen.getProjektId()).isEqualTo(1024L);
        assertThat(gelesen.getEnde()).isNull();
    }
}
