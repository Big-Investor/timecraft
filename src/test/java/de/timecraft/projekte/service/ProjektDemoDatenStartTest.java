package de.timecraft.projekte.service;

import static org.assertj.core.api.Assertions.assertThat;

import de.timecraft.projekte.repository.ProjektRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Normaler Start ohne Profil auf leerer Datenbank: Erst legt M1 die Personen an, danach M3 die Projekte.
 * Eigene H2-Datenbank, damit die Demodaten andere Tests nicht stören.
 *
 * @author Tim Stukenbröker
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:demostart;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"})
class ProjektDemoDatenStartTest {

    @Autowired
    private ProjektRepository repository;

    @Test
    void normalerStartLegtDieDemoProjekteAn() {
        assertThat(repository.count()).isEqualTo(5);
    }
}
