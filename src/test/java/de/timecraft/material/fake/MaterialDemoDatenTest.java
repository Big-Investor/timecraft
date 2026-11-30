package de.timecraft.material.fake;

import static org.assertj.core.api.Assertions.assertThat;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.material.service.AnpassungsantragService;
import de.timecraft.material.service.MaterialService;
import de.timecraft.material.service.Projektkopf;
import de.timecraft.material.service.VorkalkulationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Die ganze Anwendung mit den echten Modulen im Profil "fake": Die Beispieldaten werden einmal angelegt.
 * Eigene Datenbank, damit die gemeinsame Testdatenbank leer bleibt.
 *
 * @author Tharsan Arumuganathar
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:materialdemo;MODE=PostgreSQL;"
        + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
@ActiveProfiles({"test", "fake"})
class MaterialDemoDatenTest {

    @Autowired
    private MaterialDemoDaten demoDaten;

    @Autowired
    private MaterialService materialService;

    @Autowired
    private VorkalkulationService vorkalkulation;

    @Autowired
    private AnpassungsantragService antraege;

    @Test
    void legtPlanungUndMehrbedarfEinmalAn() {
        demoDaten.anlegenFallsLeer();

        long kueche = vorkalkulation.projekte(2, Rolle.PROJEKTLEITUNG).stream()
                .filter(p -> p.name().contains("Einbauküche")).map(Projektkopf::projektId).findFirst().orElseThrow();
        assertThat(materialService.alle(Rolle.ADMIN)).hasSize(6);
        assertThat(vorkalkulation.vorkalkulation(2, Rolle.PROJEKTLEITUNG, kueche).summeKosten())
                .isEqualByComparingTo("2447.80");
        assertThat(antraege.offeneAntraege(2, Rolle.PROJEKTLEITUNG, kueche)).hasSize(1);
    }
}
