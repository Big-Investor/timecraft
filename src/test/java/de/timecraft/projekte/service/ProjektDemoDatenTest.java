package de.timecraft.projekte.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.projekte.FesteUhr;
import de.timecraft.projekte.model.Projekt;
import de.timecraft.projekte.model.ProjektStatus;
import de.timecraft.projekte.repository.ProjektRepository;
import de.timecraft.projekte.repository.ProjektzuordnungRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Prüft die Demoprojekte mit einer echten Datenbank (H2 im PostgreSQL-Modus). Die Klasse ist im
 * Testprofil keine Bean und wird hier von Hand erzeugt. Die Mitarbeiter-IDs sind absichtlich andere
 * als in den Demodaten von M1: Gesucht wird über die Personalnummer.
 *
 * @author Tim Stukenbröker
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class ProjektDemoDatenTest {

    private static final long JONAS = 21;
    private static final long LENA = 22;
    private static final long MEHMET = 24;
    private static final long ANNA = 25;
    private static final long FELIX = 26;

    @Autowired
    private ProjektRepository repository;

    @Autowired
    private ProjektzuordnungRepository zuordnungRepository;

    @MockitoBean
    private MitarbeiterAuskunft mitarbeiterAuskunft;

    private ProjektDemoDaten demoDaten;

    @BeforeEach
    void bereiteVor() {
        when(mitarbeiterAuskunft.aktive()).thenReturn(List.of(person(JONAS, "1012"), person(LENA, "1004"),
                person(MEHMET, "1015"), person(ANNA, "1018"), person(FELIX, "1021")));
        demoDaten = new ProjektDemoDaten(repository, zuordnungRepository, mitarbeiterAuskunft, FesteUhr.UHR);
    }

    @Test
    void legtFuenfProjekteDerProjektleitungAnDavonEinesArchiviert() {
        demoDaten.anlegenFallsLeer();

        assertThat(repository.findAll()).hasSize(5).extracting(Projekt::getProjektleitungId).containsOnly(LENA);
        assertThat(repository.findAll()).filteredOn(projekt -> projekt.getStatus() == ProjektStatus.ARCHIVIERT)
                .extracting(Projekt::getName).containsExactly("Einbauschrank Praxis Dr. Ohm");
    }

    @Test
    void ordnetDieDemoPersonenUeberIhrePersonalnummerZu() {
        demoDaten.anlegenFallsLeer();

        long kueche = repository.findAll().stream()
                .filter(projekt -> projekt.getName().equals("Einbauküche Familie Wagner"))
                .findFirst().orElseThrow().getProjektId();
        assertThat(zuordnungRepository.findByProjektId(kueche)).extracting("mitarbeiterId")
                .containsExactlyInAnyOrder(JONAS, MEHMET, ANNA, FELIX);
    }

    @Test
    void zweiterStartLegtNichtNochEinmalDieselbenProjekteAn() {
        demoDaten.anlegenFallsLeer();
        demoDaten.anlegenFallsLeer();

        assertThat(repository.count()).isEqualTo(5);
    }

    @Test
    void fehltEineDemoPersonWirdNichtsAngelegt() {
        when(mitarbeiterAuskunft.aktive()).thenReturn(List.of(person(JONAS, "1012"), person(LENA, "1004")));

        demoDaten.anlegenFallsLeer();

        assertThat(repository.count()).isZero();
        assertThat(zuordnungRepository.count()).isZero();
    }

    private static MitarbeiterInfo person(long id, String personalnummer) {
        return new MitarbeiterInfo(id, personalnummer, "Test", "Person", Rolle.MITARBEITER, true, null,
                LocalDate.of(1990, 1, 1), null, Set.of(), null, 0);
    }
}
