package de.timecraft.antraege;

import de.timecraft.antraege.fake.FakeMaterialantragPruefung;
import de.timecraft.antraege.fake.FakeMitarbeiterAuskunft;
import de.timecraft.antraege.fake.FakeProjektAuskunft;
import de.timecraft.antraege.fake.FakeZeiterfassung;
import java.time.Clock;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Testumgebung fuer die Spring-Tests von M5, nur per {@code @Import(M5Testumgebung.class)} eingebunden:
 * feste Uhr ({@link Beispiele#FESTE_UHR}) und aufzeichnende Fakes fuer M1, M2, M3 und M4. Sie stehen mit
 * {@code @Primary} vor den echten Modulen, damit die Tests eigene Beispieldaten und den Fehlermodus
 * nutzen koennen. Ausserhalb dieser Tests sind die Fakes keine Beans.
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
    public FakeMitarbeiterAuskunft m5FakeMitarbeiterAuskunft() {
        return FakeMitarbeiterAuskunft.beispiel();
    }

    @Bean
    @Primary
    public FakeProjektAuskunft m5FakeProjektAuskunft() {
        return FakeProjektAuskunft.beispiel();
    }

    /** Materialantraege aus M4 fuer die gemeinsame Pruefansicht. */
    @Bean
    @Primary
    public FakeMaterialantragPruefung m5FakeMaterialantragPruefung() {
        return new FakeMaterialantragPruefung();
    }

    /** Ein Fake fuer BuchungsAuskunft, AbwesenheitsUebernahme und BuchungsAenderung (gemeinsamer Speicher). */
    @Bean
    @Primary
    public FakeZeiterfassung m5FakeZeiterfassung() {
        return new FakeZeiterfassung();
    }
}
