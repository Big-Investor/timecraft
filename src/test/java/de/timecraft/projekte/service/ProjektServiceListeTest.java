package de.timecraft.projekte.service;

import static de.timecraft.projekte.Testdaten.ordneZu;
import static org.assertj.core.api.Assertions.assertThat;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.projekte.FesteUhr;
import de.timecraft.projekte.model.Projekt;
import de.timecraft.projekte.model.ProjektFilter;
import de.timecraft.projekte.model.ProjektStatus;
import de.timecraft.projekte.repository.ProjektRepository;
import de.timecraft.projekte.repository.ProjektzuordnungRepository;
import de.timecraft.zeiterfassung.api.BuchungsAuskunft;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Prüft die Projektliste (ProjektService.projekteSehen) für einen Mitarbeiter mit einer echten Datenbank
 * (H2 im PostgreSQL-Modus): Er sieht nur seine zugeordneten aktiven Projekte (FA-M3-04, QA-M3-01).
 * <p>
 * Die Beispielprojekte (die Zahlen 11 und 12 sind frei gewählte Mitarbeiter-IDs):
 * <pre>
 * Name                     Status       zugeordnet
 * Website Relaunch         AKTIV        11, 12
 * Umbau Lager              AKTIV        11
 * Altprojekt WEBSITE 2020  ARCHIVIERT   12
 * Rabatt-Aktion            AKTIV        niemand
 * </pre>
 *
 * @author Tim Stukenbröker
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({ProjektService.class, ProjektBerechtigung.class, FesteUhr.class})
class ProjektServiceListeTest {

    private static final long MITARBEITER_11 = 11L;
    private static final long MITARBEITER_12 = 12L;
    private static final long EIGENTLICHE_PROJEKTLEITUNG_ID = 99L;

    @Autowired
    private ProjektService service;

    @Autowired
    private ProjektRepository repository;

    @Autowired
    private ProjektzuordnungRepository zuordnungRepository;

    @MockitoBean
    private MitarbeiterAuskunft mitarbeiterAuskunft;

    @MockitoBean
    private BuchungsAuskunft buchungsAuskunft;

    private long websiteId;
    private long umbauId;
    private long altprojektId;

    @BeforeEach
    void legeBeispieldatenAn() {
        websiteId = speichere("Website Relaunch", "2026-01-01", "2026-06-30", ProjektStatus.AKTIV);
        umbauId = speichere("Umbau Lager", "2026-03-01", "2026-12-31", ProjektStatus.AKTIV);
        altprojektId = speichere("Altprojekt WEBSITE 2020", "2020-01-01", "2020-12-31", ProjektStatus.ARCHIVIERT);
        speichere("Rabatt-Aktion", "2026-07-01", "2026-09-30", ProjektStatus.AKTIV);

        ordneZu(zuordnungRepository, MITARBEITER_11, websiteId);
        ordneZu(zuordnungRepository, MITARBEITER_12, websiteId);
        ordneZu(zuordnungRepository, MITARBEITER_11, umbauId);
        ordneZu(zuordnungRepository, MITARBEITER_12, altprojektId);
    }

    @Test
    void mitarbeiterSiehtNurSeineZugeordnetenProjekte() {
        assertThat(ids(mitarbeiter(MITARBEITER_11, new ProjektFilter()))).containsExactly(websiteId, umbauId);
    }

    private List<Projekt> mitarbeiter(long mitarbeiterId, ProjektFilter filter) {
        return service.projekteSehen(mitarbeiterId, Rolle.MITARBEITER, filter);
    }

    private List<Long> ids(List<Projekt> projekte) {
        return projekte.stream().map(Projekt::getProjektId).toList();
    }

    private long speichere(String name, String start, String ziel, ProjektStatus status) {
        Projekt projekt = new Projekt(EIGENTLICHE_PROJEKTLEITUNG_ID, name, null, LocalDate.parse(start), LocalDate.parse(ziel));
        projekt.setStatus(status);
        return repository.save(projekt).getProjektId();
    }
}
