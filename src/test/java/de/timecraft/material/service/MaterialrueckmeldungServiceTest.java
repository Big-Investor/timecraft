package de.timecraft.material.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.geruest.common.NichtAngemeldetException;
import de.timecraft.geruest.common.NichtGefundenException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.material.api.MaterialInfo;
import de.timecraft.material.fake.FakeBuchungsAuskunft;
import de.timecraft.material.fake.FakeProjektAuskunft;
import de.timecraft.material.model.Einheit;
import de.timecraft.material.model.Material;
import de.timecraft.material.model.Materialposition;
import de.timecraft.material.repository.MaterialRepository;
import de.timecraft.material.repository.MaterialpositionRepository;
import de.timecraft.material.repository.MaterialrueckmeldungRepository;
import de.timecraft.projekte.api.ProjektInfo;
import de.timecraft.zeiterfassung.api.BuchungInfo;
import de.timecraft.zeiterfassung.api.Standort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Tests fuer MaterialrueckmeldungService (FA-M4-K2).
 *
 * @author Tharsan Arumuganathar
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({MaterialrueckmeldungService.class, ProjektZugriff.class, MaterialrueckmeldungServiceTest.Testumgebung.class})
class MaterialrueckmeldungServiceTest {

    static final long JONAS = 1;
    static final long LENA_PL = 2;
    static final long MEHMET = 4;
    static final long KUECHE = 1024;
    static final long BAD = 1025;
    static final long BUCHUNG_KUECHE = 501;
    static final long BUCHUNG_LAEUFT = 502;
    static final long BUCHUNG_OHNE_PROJEKT = 503;
    static final long BUCHUNG_BAD = 504;
    static final Instant BEGINN = Instant.parse("2026-12-01T07:00:00Z");

    @TestConfiguration
    static class Testumgebung {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-02T09:00:00Z"), ZoneId.of("Europe/Berlin"));
        }

        @Bean
        FakeProjektAuskunft projektAuskunft() {
            FakeProjektAuskunft projekte = new FakeProjektAuskunft();
            projekte.hinzufuegen(projekt(KUECHE), JONAS, MEHMET);
            projekte.hinzufuegen(projekt(BAD), JONAS);
            return projekte;
        }

        @Bean
        FakeBuchungsAuskunft buchungsAuskunft() {
            FakeBuchungsAuskunft buchungen = new FakeBuchungsAuskunft();
            buchungen.buchung(buchung(BUCHUNG_KUECHE, KUECHE, BEGINN.plusSeconds(8 * 3600)));
            buchungen.buchung(buchung(BUCHUNG_LAEUFT, KUECHE, null));
            buchungen.buchung(buchung(BUCHUNG_OHNE_PROJEKT, null, BEGINN.plusSeconds(3600)));
            buchungen.buchung(buchung(BUCHUNG_BAD, BAD, BEGINN.plusSeconds(3600)));
            return buchungen;
        }

        static ProjektInfo projekt(long id) {
            return new ProjektInfo(id, "Projekt " + id, LocalDate.of(2026, 11, 1), null, LENA_PL, true, null);
        }

        static BuchungInfo buchung(long id, Long projektId, Instant ende) {
            return new BuchungInfo(id, JONAS, projektId, Standort.UNTERWEGS, BEGINN, ende, 0,
                    ende == null ? 0 : 60, false);
        }
    }

    @Autowired
    private MaterialrueckmeldungService service;

    @Autowired
    private MaterialRepository materialRepository;

    @Autowired
    private MaterialpositionRepository positionRepository;

    @Autowired
    private MaterialrueckmeldungRepository repository;

    private Material holz;
    private Material leim;
    private Material fremd;

    @BeforeEach
    void ausgangslage() {
        holz = materialRepository.save(new Material("ART-1", "Holz", null, Einheit.QUADRATMETER,
                new BigDecimal("40.00"), new BigDecimal("60.00")));
        leim = materialRepository.save(new Material("ART-2", "Leim", null, Einheit.STUECK,
                new BigDecimal("5.00"), new BigDecimal("8.00")));
        fremd = materialRepository.save(new Material("ART-3", "Fliesen", null, Einheit.QUADRATMETER,
                new BigDecimal("20.00"), new BigDecimal("30.00")));
        positionRepository.save(new Materialposition(KUECHE, holz, new BigDecimal("10.00")));
        positionRepository.save(new Materialposition(KUECHE, leim, new BigDecimal("4.00")));
        positionRepository.save(new Materialposition(BAD, fremd, new BigDecimal("8.00")));
    }

    @Test
    void zeigtEingeplanteMaterialienOhnePreise() {
        List<MaterialInfo> materialien = service.materialienZurBuchung(JONAS, Rolle.MITARBEITER, BUCHUNG_KUECHE);

        assertThat(materialien).containsExactly(new MaterialInfo(holz.getId(), "Holz", "m²"),
                new MaterialInfo(leim.getId(), "Leim", "Stk."));
    }

    @Test
    void buchungOhneProjektHatKeineMaterialien() {
        assertThat(service.materialienZurBuchung(JONAS, Rolle.MITARBEITER, BUCHUNG_OHNE_PROJEKT)).isEmpty();
    }

    @Test
    void speichertNurAusgefuellteMengenUndSummiertDenVerbrauch() {
        Map<Long, BigDecimal> mengen = new HashMap<>();
        mengen.put(holz.getId(), new BigDecimal("2.345"));
        mengen.put(leim.getId(), null);

        service.melden(JONAS, Rolle.MITARBEITER, BUCHUNG_KUECHE, mengen);

        assertThat(repository.findByMaterialpositionProjektId(KUECHE)).singleElement().satisfies(r -> {
            assertThat(r.getMenge()).isEqualTo(new BigDecimal("2.35"));
            assertThat(r.getMitarbeiterId()).isEqualTo(JONAS);
            assertThat(r.getZeiteintragId()).isEqualTo(BUCHUNG_KUECHE);
            assertThat(r.getZeitpunkt()).isEqualTo(LocalDate.of(2026, 12, 2).atTime(10, 0));
        });
        assertThat(service.verbrauch(LENA_PL, Rolle.PROJEKTLEITUNG, KUECHE)).containsExactly(
                new MaterialrueckmeldungService.Verbrauch("Holz", Einheit.QUADRATMETER, new BigDecimal("10.00"),
                        new BigDecimal("2.35")));
    }

    @Test
    void nachDerRueckmeldungKeinZweitesMal() {
        service.melden(JONAS, Rolle.MITARBEITER, BUCHUNG_KUECHE, Map.of(holz.getId(), BigDecimal.ONE));

        assertThat(service.materialienZurBuchung(JONAS, Rolle.MITARBEITER, BUCHUNG_KUECHE)).isEmpty();
        assertThatThrownBy(() -> service.melden(JONAS, Rolle.MITARBEITER, BUCHUNG_KUECHE,
                Map.of(holz.getId(), BigDecimal.ONE)))
                .isInstanceOf(FachlicheException.class)
                .hasMessage("Für diese Buchung wurde das Material schon zurückgemeldet.");
    }

    @Test
    void ohneMengeWirdNichtsGespeichert() {
        Map<Long, BigDecimal> leer = new HashMap<>();
        leer.put(holz.getId(), null);

        assertThatThrownBy(() -> service.melden(JONAS, Rolle.MITARBEITER, BUCHUNG_KUECHE, leer))
                .hasMessage("Bitte geben Sie mindestens eine verbrauchte Menge ein.");
        assertThat(repository.existsByZeiteintragId(BUCHUNG_KUECHE)).isFalse();
    }

    @Test
    void nullOderNegativeMengeWirdAbgelehnt() {
        assertThatThrownBy(() -> service.melden(JONAS, Rolle.MITARBEITER, BUCHUNG_KUECHE,
                Map.of(holz.getId(), new BigDecimal("0.004"))))
                .hasMessage("Bitte geben Sie die verbrauchte Menge größer als 0 ein.");
        assertThatThrownBy(() -> service.melden(JONAS, Rolle.MITARBEITER, BUCHUNG_KUECHE,
                Map.of(holz.getId(), new BigDecimal("-1"))))
                .isInstanceOf(FachlicheException.class);
    }

    @Test
    void materialEinesAnderenProjektsWirdAbgelehnt() {
        assertThatThrownBy(() -> service.melden(JONAS, Rolle.MITARBEITER, BUCHUNG_KUECHE,
                Map.of(fremd.getId(), BigDecimal.ONE)))
                .hasMessage("Dieses Material ist im Projekt nicht eingeplant.");
    }

    @Test
    void laufendeBuchungKannNichtZurueckgemeldetWerden() {
        assertThatThrownBy(() -> service.materialienZurBuchung(JONAS, Rolle.MITARBEITER, BUCHUNG_LAEUFT))
                .hasMessage("Bitte stempeln Sie zuerst aus.");
    }

    @Test
    void buchungOhneProjektKannNichtGemeldetWerden() {
        assertThatThrownBy(() -> service.melden(JONAS, Rolle.MITARBEITER, BUCHUNG_OHNE_PROJEKT,
                Map.of(holz.getId(), BigDecimal.ONE)))
                .hasMessage("Diese Buchung gehört zu keinem Projekt.");
    }

    @Test
    void fremdeBuchungIstVerboten() {
        assertThatThrownBy(() -> service.materialienZurBuchung(MEHMET, Rolle.MITARBEITER, BUCHUNG_KUECHE))
                .isInstanceOf(ZugriffVerweigertException.class);
        assertThatThrownBy(() -> service.melden(MEHMET, Rolle.MITARBEITER, BUCHUNG_KUECHE,
                Map.of(holz.getId(), BigDecimal.ONE)))
                .isInstanceOf(ZugriffVerweigertException.class);
    }

    @Test
    void unbekannteBuchungUndOhneAnmeldung() {
        assertThatThrownBy(() -> service.materialienZurBuchung(JONAS, Rolle.MITARBEITER, 999))
                .isInstanceOf(NichtGefundenException.class);
        assertThatThrownBy(() -> service.materialienZurBuchung(JONAS, null, BUCHUNG_KUECHE))
                .isInstanceOf(NichtAngemeldetException.class);
    }

    @Test
    void verbrauchSehenNurVerantwortlicheUndAdmin() {
        assertThat(service.verbrauch(99, Rolle.ADMIN, KUECHE)).isEmpty();
        assertThat(service.verbrauch(98, Rolle.GF, KUECHE)).isEmpty();
        assertThatThrownBy(() -> service.verbrauch(JONAS, Rolle.MITARBEITER, KUECHE))
                .isInstanceOf(ZugriffVerweigertException.class);
        assertThatThrownBy(() -> service.verbrauch(7, Rolle.PROJEKTLEITUNG, KUECHE))
                .isInstanceOf(ZugriffVerweigertException.class);
    }
}
