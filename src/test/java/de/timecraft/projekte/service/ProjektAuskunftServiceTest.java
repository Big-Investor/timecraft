package de.timecraft.projekte.service;

import static de.timecraft.projekte.Testdaten.ordneZu;
import static org.assertj.core.api.Assertions.assertThat;

import de.timecraft.projekte.api.ProjektInfo;
import de.timecraft.projekte.model.Projekt;
import de.timecraft.projekte.model.ProjektStatus;
import de.timecraft.projekte.repository.ProjektRepository;
import de.timecraft.projekte.repository.ProjektzuordnungRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Prüft die lesende Schnittstelle ProjektAuskunft (FA-M3-12) mit einer echten Datenbank
 * (H2 im PostgreSQL-Modus): Zum Einstempeln gibt es nur aktive Projekte, denen der Mitarbeiter zugeordnet ist.
 * <p>
 * Die Beispielprojekte (die Zahlen 11 und 12 sind frei gewählte Mitarbeiter-IDs, 98 und 99 Projektleitungen):
 * <pre>
 * Name                Projektleitung  Status       zugeordnet
 * Website Relaunch    99              AKTIV        11, 12
 * Umbau Lager         98              AKTIV        11
 * Altprojekt 2020     99              ARCHIVIERT   11, 12
 * Rabatt-Aktion       99              AKTIV        niemand
 * </pre>
 *
 * @author Tim Stukenbröker
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(ProjektAuskunftService.class)
class ProjektAuskunftServiceTest {

    private static final long MITARBEITER_11 = 11L;
    private static final long MITARBEITER_12 = 12L;
    private static final long PROJEKTLEITUNG_98 = 98L;
    private static final long PROJEKTLEITUNG_99 = 99L;

    @Autowired
    private ProjektAuskunftService auskunft;

    @Autowired
    private ProjektRepository repository;

    @Autowired
    private ProjektzuordnungRepository zuordnungRepository;

    private long websiteId;
    private long umbauId;
    private long altprojektId;

    @BeforeEach
    void legeBeispieldatenAn() {
        websiteId = speichere(PROJEKTLEITUNG_99, "Website Relaunch", ProjektStatus.AKTIV);
        umbauId = speichere(PROJEKTLEITUNG_98, "Umbau Lager", ProjektStatus.AKTIV);
        altprojektId = speichere(PROJEKTLEITUNG_99, "Altprojekt 2020", ProjektStatus.ARCHIVIERT);
        speichere(PROJEKTLEITUNG_99, "Rabatt-Aktion", ProjektStatus.AKTIV);

        ordneZu(zuordnungRepository, MITARBEITER_11, websiteId);
        ordneZu(zuordnungRepository, MITARBEITER_12, websiteId);
        ordneZu(zuordnungRepository, MITARBEITER_11, umbauId);
        ordneZu(zuordnungRepository, MITARBEITER_11, altprojektId);
        ordneZu(zuordnungRepository, MITARBEITER_12, altprojektId);
    }

    @Test
    void aktiveProjekteVonLiefertNurAktiveZugeordneteProjekte() {
        assertThat(projektIds(auskunft.aktiveProjekteVon(MITARBEITER_11))).containsExactly(websiteId, umbauId);
        assertThat(projektIds(auskunft.aktiveProjekteVon(MITARBEITER_12))).containsExactly(websiteId);
    }

    private List<Long> projektIds(List<ProjektInfo> projekte) {
        return projekte.stream().map(ProjektInfo::projektId).toList();
    }

    private long speichere(long projektleitungId, String name, ProjektStatus status) {
        Projekt projekt = new Projekt(projektleitungId, name, null, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30));
        projekt.setStatus(status);
        return repository.save(projekt).getProjektId();
    }
}
