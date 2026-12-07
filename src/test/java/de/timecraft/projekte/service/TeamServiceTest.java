package de.timecraft.projekte.service;

import static de.timecraft.projekte.Testdaten.person;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.projekte.model.Projekt;
import de.timecraft.projekte.model.Projektzuordnung;
import de.timecraft.projekte.model.TeamEintrag;
import de.timecraft.projekte.model.TeamFilter;
import de.timecraft.projekte.repository.ProjektRepository;
import de.timecraft.projekte.repository.ProjektzuordnungRepository;
import de.timecraft.zeiterfassung.api.BuchungsAuskunft;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Prüft die Datensparsamkeit der Team-Übersicht (FA-M3-08, FA-M3-10, QA-M3-03), ohne Datenbank:
 * Ein zugeordneter Mitarbeiter sieht nur Namen, alle ohne Zuordnung und ohne Verantwortung haben keinen Zugriff.
 * <p>
 * Das Projekt verantwortet Person 2. Zugeordnet sind Anna Berger (11) und Bernd Albers (12).
 *
 * @author Tim Stukenbröker
 */
class TeamServiceTest {

    private static final long PROJEKT_ID = 1L;
    private static final long PROJEKTLEITUNG_ID = 2L;
    private static final long ANNA = 11L;
    private static final long BERND = 12L;
    private static final TeamFilter OHNE_FILTER = new TeamFilter(null, null);

    private final ProjektRepository repository = mock(ProjektRepository.class);
    private final ProjektzuordnungRepository zuordnungRepository = mock(ProjektzuordnungRepository.class);
    private final MitarbeiterAuskunft mitarbeiterAuskunft = mock(MitarbeiterAuskunft.class);
    private final BuchungsAuskunft buchungsAuskunft = mock(BuchungsAuskunft.class);
    private final TeamService service = new TeamService(repository, zuordnungRepository, new ProjektBerechtigung(),
            mitarbeiterAuskunft, buchungsAuskunft);

    @BeforeEach
    void legeBeispieldatenAn() {
        when(repository.findById(PROJEKT_ID)).thenReturn(Optional.of(new Projekt(
                PROJEKTLEITUNG_ID, "Website", null, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31))));
        when(zuordnungRepository.findByProjektId(PROJEKT_ID)).thenReturn(List.of(zuordnung(BERND), zuordnung(ANNA)));
        when(mitarbeiterAuskunft.finde(ANNA))
                .thenReturn(Optional.of(person(ANNA, "Anna", "Berger", Rolle.MITARBEITER)));
        when(mitarbeiterAuskunft.finde(BERND))
                .thenReturn(Optional.of(person(BERND, "Bernd", "Albers", Rolle.MITARBEITER)));
    }

    @Test
    void zugeordneterMitarbeiterSiehtNurDieNamenSeinesTeams() {
        when(zuordnungRepository.existsByMitarbeiterIdAndProjektId(BERND, PROJEKT_ID)).thenReturn(true);

        List<TeamEintrag> team = service.teamAnsehen(BERND, Rolle.MITARBEITER, PROJEKT_ID, OHNE_FILTER);

        assertThat(team).containsExactly(
                new TeamEintrag(ANNA, "Anna Berger", null, null, null),
                new TeamEintrag(BERND, "Bernd Albers", null, null, null));
        verifyNoInteractions(buchungsAuskunft);
    }

    // Admin, Geschäftsführung, Projektleitung eines anderen Projekts, nicht zugeordneter Mitarbeiter
    @ParameterizedTest
    @CsvSource({"3, ADMIN", "4, GF", "5, PROJEKTLEITUNG", "13, MITARBEITER"})
    void ohneZuordnungUndVerantwortungGibtEsKeinenZugriff(long mitarbeiterId, Rolle rolle) {
        assertThatThrownBy(() -> service.teamAnsehen(mitarbeiterId, rolle, PROJEKT_ID, OHNE_FILTER))
                .isInstanceOf(ZugriffVerweigertException.class);
        verifyNoInteractions(buchungsAuskunft);
    }

    private Projektzuordnung zuordnung(long mitarbeiterId) {
        return new Projektzuordnung(mitarbeiterId, PROJEKT_ID, LocalDateTime.of(2026, 1, 1, 8, 0));
    }
}
