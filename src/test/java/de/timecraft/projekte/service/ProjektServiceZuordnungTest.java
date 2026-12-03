package de.timecraft.projekte.service;

import static de.timecraft.projekte.Testdaten.ordneZu;
import static de.timecraft.projekte.Testdaten.person;
import static de.timecraft.projekte.Testdaten.speichereProjekt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.projekte.FesteUhr;
import de.timecraft.projekte.model.Projekt;
import de.timecraft.projekte.model.ProjektStatus;
import de.timecraft.projekte.model.Projektzuordnung;
import de.timecraft.projekte.repository.ProjektRepository;
import de.timecraft.projekte.repository.ProjektzuordnungRepository;
import de.timecraft.zeiterfassung.api.BuchungsAuskunft;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Prüft, dass sich niemand selbst einem Projekt zuordnen kann (UC-M3-05 1b, FA-M3-06, FA-M3-10)
 * mit einer echten Datenbank (H2 im PostgreSQL-Modus). Nur M1 ist eine Attrappe.
 * <p>
 * Die Personen (alle frei erfunden): Paula Leitung (2, PROJEKTLEITUNG, verantwortet das Projekt "Website"),
 * Anna Berger (11, schon zugeordnet) und Bernd Albers (12), beide MITARBEITER.
 *
 * @author Tim Stukenbröker
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({ProjektService.class, ProjektBerechtigung.class, FesteUhr.class})
class ProjektServiceZuordnungTest {

    private static final long PROJEKTLEITUNG_ID = 2L;
    private static final long ANNA = 11L;
    private static final long BERND = 12L;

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

    @BeforeEach
    void legeBeispieldatenAn() {
        MitarbeiterInfo paula = person(PROJEKTLEITUNG_ID, "Paula", "Leitung", Rolle.PROJEKTLEITUNG, true);
        MitarbeiterInfo anna = person(ANNA, "Anna", "Berger", Rolle.MITARBEITER, true);
        MitarbeiterInfo bernd = person(BERND, "Bernd", "Albers", Rolle.MITARBEITER, true);
        List<MitarbeiterInfo> alle = List.of(paula, anna, bernd);
        for (MitarbeiterInfo info : alle) {
            when(mitarbeiterAuskunft.finde(info.mitarbeiterId())).thenReturn(Optional.of(info));
        }

        websiteId = speichereProjekt(repository, "Website", PROJEKTLEITUNG_ID, ProjektStatus.AKTIV);
        ordneZu(zuordnungRepository, ANNA, websiteId);
    }

    @Test
    void projektleitungKannSichNichtSelbstZuordnen() {
        assertThatThrownBy(() -> service.zuordnen(PROJEKTLEITUNG_ID, Rolle.PROJEKTLEITUNG, websiteId,
                List.of(BERND, PROJEKTLEITUNG_ID)))
                .isInstanceOf(ZugriffVerweigertException.class)
                .hasMessageContaining("selbst");

        assertThat(alleZugeordneten(websiteId)).containsExactly(ANNA);
    }

    private List<Long> alleZugeordneten(long projektId) {
        return zuordnungRepository.findByProjektId(projektId).stream().map(Projektzuordnung::getMitarbeiterId).toList();
    }
}
