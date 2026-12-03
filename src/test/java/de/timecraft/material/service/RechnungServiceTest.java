package de.timecraft.material.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.NichtAngemeldetException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.material.fake.FakeAngebotspreisPflege;
import de.timecraft.material.fake.FakeBuchungsAuskunft;
import de.timecraft.material.fake.FakeMitarbeiterAuskunft;
import de.timecraft.material.fake.FakeProjektAuskunft;
import de.timecraft.material.model.Einheit;
import de.timecraft.material.model.Kostendeckung;
import de.timecraft.material.model.Kostenuebersicht;
import de.timecraft.material.model.Material;
import de.timecraft.material.model.Materialposition;
import de.timecraft.material.repository.MaterialRepository;
import de.timecraft.material.repository.MaterialpositionRepository;
import de.timecraft.projekte.api.ProjektInfo;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Tests fuer RechnungService und die Rechnungsformel (FA-M4-K1).
 *
 * @author Tharsan Arumuganathar
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({RechnungService.class, KostenService.class, ProjektZugriff.class, Personennamen.class,
        RechnungServiceTest.Testumgebung.class})
class RechnungServiceTest {

    static final long JONAS = 1;
    static final long LENA_PL = 2;
    static final long ADMIN = 3;
    static final long OTTO_PL = 7;
    static final long KUECHE = 1024;

    @TestConfiguration
    static class Testumgebung {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-02T09:00:00Z"), ZoneId.of("Europe/Berlin"));
        }

        @Bean
        FakeProjektAuskunft projektAuskunft() {
            FakeProjektAuskunft projekte = new FakeProjektAuskunft();
            projekte.hinzufuegen(new ProjektInfo(KUECHE, "Einbauküche", LocalDate.of(2026, 11, 1), null, LENA_PL,
                    true, null), JONAS);
            return projekte;
        }

        @Bean
        FakeAngebotspreisPflege angebotspreisPflege(FakeProjektAuskunft projekte) {
            return new FakeAngebotspreisPflege(projekte);
        }

        @Bean
        FakeMitarbeiterAuskunft mitarbeiterAuskunft() {
            FakeMitarbeiterAuskunft personen = new FakeMitarbeiterAuskunft();
            personen.hinzufuegen(JONAS, "Jonas", "Becker", Rolle.MITARBEITER, new BigDecimal("30.00"));
            return personen;
        }

        @Bean
        FakeBuchungsAuskunft buchungsAuskunft() {
            FakeBuchungsAuskunft buchungen = new FakeBuchungsAuskunft();
            buchungen.segment(JONAS, KUECHE, LocalDate.of(2026, 11, 10), 600);
            return buchungen;
        }
    }

    @Autowired
    private RechnungService service;

    @Autowired
    private MaterialRepository materialRepository;

    @Autowired
    private MaterialpositionRepository positionRepository;

    private void materialEinplanen() {
        Material holz = materialRepository.save(new Material("ART-1", "Holz", null, Einheit.QUADRATMETER,
                new BigDecimal("40.00"), new BigDecimal("60.00")));
        positionRepository.save(new Materialposition(KUECHE, holz, new BigDecimal("5.00")));
    }

    @Test
    void rechnungAusPersonalUndMaterialMitMargeUndMwst() {
        materialEinplanen();

        Rechnung rechnung = service.rechnung(LENA_PL, Rolle.PROJEKTLEITUNG, KUECHE);

        // Personal 600 min x 30 €/h = 300,00; Material 5 x 40,00 = 200,00
        assertThat(rechnung.projektname()).isEqualTo("Einbauküche");
        assertThat(rechnung.datum()).isEqualTo(LocalDate.of(2026, 12, 2));
        assertThat(rechnung.personalkosten()).isEqualByComparingTo("300.00");
        assertThat(rechnung.materialkosten()).isEqualByComparingTo("200.00");
        assertThat(rechnung.selbstkosten()).isEqualByComparingTo("500.00");
        assertThat(rechnung.gewinnzuschlag()).isEqualByComparingTo("75.00");
        assertThat(rechnung.netto()).isEqualByComparingTo("575.00");
        assertThat(rechnung.mehrwertsteuer()).isEqualByComparingTo("109.25");
        assertThat(rechnung.brutto()).isEqualByComparingTo("684.25");
    }

    @Test
    void jederSchrittWirdKaufmaennischGerundet() {
        // 0,30 x 1,15 = 0,345 -> 0,35 (HALF_UP, nicht 0,34); 0,35 x 1,19 = 0,4165 -> 0,42
        Rechnung rechnung = Rechnung.aus("P", LocalDate.of(2026, 12, 2), kosten("0.30"));

        assertThat(rechnung.netto()).isEqualTo(new BigDecimal("0.35"));
        assertThat(rechnung.gewinnzuschlag()).isEqualTo(new BigDecimal("0.05"));
        assertThat(rechnung.brutto()).isEqualTo(new BigDecimal("0.42"));
        assertThat(rechnung.mehrwertsteuer()).isEqualTo(new BigDecimal("0.07"));
    }

    @Test
    void ohneKostenIstDieRechnungNull() {
        Rechnung rechnung = Rechnung.aus("P", LocalDate.of(2026, 12, 2), kosten("0.00"));

        assertThat(rechnung.brutto()).isEqualByComparingTo("0.00");
    }

    @Test
    void pdfIstEinePdfDatei() {
        materialEinplanen();

        byte[] pdf = service.pdf(ADMIN, Rolle.ADMIN, KUECHE);

        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(pdf.length).isGreaterThan(500);
    }

    @Test
    void geschaeftsfuehrungDarfDieRechnungErstellen() {
        assertThat(service.rechnung(99, Rolle.GF, KUECHE).brutto()).isEqualByComparingTo("410.55");
    }

    @Test
    void mitarbeiterBekommtKeineRechnung() {
        assertThatThrownBy(() -> service.pdf(JONAS, Rolle.MITARBEITER, KUECHE))
                .isInstanceOf(ZugriffVerweigertException.class);
    }

    @Test
    void fremdeProjektleitungBekommtKeineRechnung() {
        assertThatThrownBy(() -> service.pdf(OTTO_PL, Rolle.PROJEKTLEITUNG, KUECHE))
                .isInstanceOf(ZugriffVerweigertException.class);
    }

    @Test
    void ohneAnmeldungKeineRechnung() {
        assertThatThrownBy(() -> service.pdf(LENA_PL, null, KUECHE))
                .isInstanceOf(NichtAngemeldetException.class);
    }

    private static Kostenuebersicht kosten(String gesamt) {
        BigDecimal betrag = new BigDecimal(gesamt);
        return new Kostenuebersicht(betrag, BigDecimal.ZERO, 0, betrag, null, null,
                Kostendeckung.ANGEBOTSPREIS_FEHLT, List.of());
    }
}
