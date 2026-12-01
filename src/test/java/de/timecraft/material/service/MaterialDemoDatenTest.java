package de.timecraft.material.service;

import static org.assertj.core.api.Assertions.assertThat;

import de.timecraft.benutzer.api.Rolle;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Normaler Start mit den echten Modulen: Das Beispielmaterial wird nach den Demodaten von M1 und M3 angelegt.
 * Eigene Datenbank, damit die gemeinsame Testdatenbank leer bleibt.
 *
 * @author Tharsan Arumuganathar
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:materialdemo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"})
class MaterialDemoDatenTest {

    @Autowired
    private MaterialService materialService;

    @Autowired
    private VorkalkulationService vorkalkulation;

    @Autowired
    private AnpassungsantragService antraege;

    @Test
    void normalerStartLegtPlanungUndMehrbedarfAn() {
        long kueche = vorkalkulation.projekte(3, Rolle.ADMIN).stream()
                .filter(p -> p.name().contains("Einbauküche")).map(Projektkopf::projektId).findFirst().orElseThrow();
        assertThat(materialService.alle(Rolle.ADMIN)).hasSize(6);
        assertThat(vorkalkulation.vorkalkulation(3, Rolle.ADMIN, kueche).summeKosten())
                .isEqualByComparingTo("2447.80");
        assertThat(antraege.offeneAntraege(3, Rolle.ADMIN, kueche)).hasSize(1);
    }
}
