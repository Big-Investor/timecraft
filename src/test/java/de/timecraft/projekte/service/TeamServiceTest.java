package de.timecraft.projekte.service;

import static de.timecraft.projekte.Testdaten.ordneZu;
import static de.timecraft.projekte.Testdaten.person;
import static de.timecraft.projekte.Testdaten.speichereProjekt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.projekte.model.ProjektStatus;
import de.timecraft.projekte.model.TeamEintrag;
import de.timecraft.projekte.model.TeamFilter;
import de.timecraft.projekte.repository.ProjektRepository;
import de.timecraft.projekte.repository.ProjektzuordnungRepository;
import de.timecraft.zeiterfassung.api.BuchungInfo;
import de.timecraft.zeiterfassung.api.BuchungsAuskunft;
import de.timecraft.zeiterfassung.api.Standort;
import java.time.Instant;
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
 * Prüft die Datensparsamkeit der Team-Übersicht (FA-M3-08, FA-M3-10, QA-M3-03) mit einer echten Datenbank
 * (H2 im PostgreSQL-Modus): Ein zugeordneter Mitarbeiter sieht nur Namen, der Admin hat keinen Zugriff.
 * M1 und M2 sind Attrappen.
 * <p>
 * Die Personen (alle frei erfunden):
 * <pre>
 * ID  Name              Rolle            Zuordnung
 * 2   Paula Leitung     PROJEKTLEITUNG   verantwortet "Website"
 * 3   Adam Admin        ADMIN            -
 * 11  Anna Berger       MITARBEITER      "Website" (eingestempelt: Büro, ab 08:15)
 * 12  Bernd Albers      MITARBEITER      "Website" (nicht eingestempelt)
 * 13  Clara Zander      MITARBEITER      "Website" (eingestempelt: Homeoffice, ab 09:30)
 * </pre>
 *
 * @author Tim Stukenbröker
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({TeamService.class, ProjektBerechtigung.class})
class TeamServiceTest {

    private static final long PROJEKTLEITUNG_ID = 2L;
    private static final long ADMIN_ID = 3L;
    private static final long ANNA = 11L;
    private static final long BERND = 12L;
    private static final long CLARA = 13L;
    private static final TeamFilter OHNE_FILTER = new TeamFilter(null, null);
    private static final Instant ANNA_BEGINN = Instant.parse("2026-11-18T07:15:00Z");
    private static final Instant CLARA_BEGINN = Instant.parse("2026-11-18T08:30:00Z");

    @Autowired
    private TeamService service;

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
        zeigeAn(person(ANNA, "Anna", "Berger", Rolle.MITARBEITER));
        zeigeAn(person(BERND, "Bernd", "Albers", Rolle.MITARBEITER));
        zeigeAn(person(CLARA, "Clara", "Zander", Rolle.MITARBEITER));

        websiteId = speichereProjekt(repository, "Website", PROJEKTLEITUNG_ID, ProjektStatus.AKTIV);

        ordneZu(zuordnungRepository, ANNA, websiteId);
        ordneZu(zuordnungRepository, BERND, websiteId);
        ordneZu(zuordnungRepository, CLARA, websiteId);

        when(buchungsAuskunft.laufendeBuchungenAufProjekt(websiteId)).thenReturn(List.of(
                buchung(ANNA, Standort.BUERO, ANNA_BEGINN),
                buchung(CLARA, Standort.HOMEOFFICE, CLARA_BEGINN)));
    }

    @Test
    void zugeordneterMitarbeiterSiehtNurDieNamenSeinesTeamsEinschliesslichSichSelbst() {
        List<TeamEintrag> team = service.teamAnsehen(BERND, Rolle.MITARBEITER, websiteId, OHNE_FILTER);

        assertThat(team).containsExactly(
                new TeamEintrag(ANNA, "Anna Berger", null, null, null),
                new TeamEintrag(BERND, "Bernd Albers", null, null, null),
                new TeamEintrag(CLARA, "Clara Zander", null, null, null));
    }

    @Test
    void adminHatKeinenZugriffAufDenReiterTeam() {
        assertThatThrownBy(() -> service.teamAnsehen(ADMIN_ID, Rolle.ADMIN, websiteId, OHNE_FILTER))
                .isInstanceOf(ZugriffVerweigertException.class);
        verifyNoInteractions(buchungsAuskunft);
    }

    private void zeigeAn(MitarbeiterInfo info) {
        when(mitarbeiterAuskunft.finde(info.mitarbeiterId())).thenReturn(Optional.of(info));
    }

    private BuchungInfo buchung(long mitarbeiterId, Standort standort, Instant beginn) {
        return new BuchungInfo(mitarbeiterId * 100, mitarbeiterId, websiteId, standort, beginn, null, 0, 0, false);
    }
}
