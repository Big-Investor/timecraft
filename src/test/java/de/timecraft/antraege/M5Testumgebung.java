package de.timecraft.antraege;

import static org.mockito.Mockito.mock;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.zeiterfassung.api.AbwesenheitsUebernahme;
import java.time.Clock;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Testumgebung fuer die Spring-Tests von M5, nur per {@code @Import(M5Testumgebung.class)} eingebunden:
 * feste Uhr ({@link Beispiele#FESTE_UHR}) und Mockito-Mocks fuer M1 und M2. Die Mocks sind zusaetzliche
 * Beans mit {@code @Primary}: M5 bekommt sie ueber die Schnittstelle, die echten Module bleiben im Kontext
 * (M2 bindet seine eigene Klasse direkt ein). Die Tests setzen sie vor jedem Lauf mit {@code reset} zurueck.
 *
 * @author Alper Sayar
 */
@TestConfiguration
public class M5Testumgebung {

    @Bean
    @Primary
    public Clock festeUhr() {
        return Beispiele.FESTE_UHR;
    }

    @Bean
    @Primary
    public MitarbeiterAuskunft m5MitarbeiterAuskunft() {
        return mock(MitarbeiterAuskunft.class);
    }

    @Bean
    @Primary
    public AbwesenheitsUebernahme m5AbwesenheitsUebernahme() {
        return mock(AbwesenheitsUebernahme.class);
    }
}
