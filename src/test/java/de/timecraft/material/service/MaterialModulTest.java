package de.timecraft.material.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.material.fake.FakeAngebotspreisPflege;
import de.timecraft.material.fake.FakeBuchungsAuskunft;
import de.timecraft.material.fake.FakeMitarbeiterAuskunft;
import de.timecraft.material.fake.FakeProjektAuskunft;
import de.timecraft.material.model.Einheit;
import de.timecraft.material.model.Kostendeckung;
import de.timecraft.material.model.Kostenuebersicht;
import de.timecraft.material.model.Material;
import de.timecraft.material.model.Materialanpassungsantrag;
import de.timecraft.material.model.Materialposition;
import de.timecraft.material.model.Materialprotokoll;
import de.timecraft.material.model.Protokollaktion;
import de.timecraft.material.repository.MaterialpositionRepository;
import de.timecraft.material.repository.MaterialprotokollRepository;
import de.timecraft.projekte.api.ProjektInfo;
import de.timecraft.zeiterfassung.api.BuchungInfo;
import de.timecraft.zeiterfassung.api.Standort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Die fuenf wichtigsten Fachregeln von M4, je ein Test: Materialstamm und Rechte, Vorkalkulation mit
 * Rundung, Mehrbedarf mit Protokoll, Kosten mit Unterdeckung sowie Rechnung und Materialrueckmeldung.
 *
 * @author Tharsan Arumuganathar
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({MaterialService.class, VorkalkulationService.class, AnpassungsantragService.class, KostenService.class,
        RechnungService.class, MaterialrueckmeldungService.class, ProjektZugriff.class, Personennamen.class,
        MaterialModulTest.Testumgebung.class})
class MaterialModulTest {

    static final long JONAS = 1;
    static final long LENA_PL = 2;
    static final long KUECHE = 1024;
    static final long BUCHUNG = 501;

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
                    true, new BigDecimal("1000.00")), JONAS);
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
            personen.hinzufuegen(LENA_PL, "Lena", "Schröder", Rolle.PROJEKTLEITUNG, null);
            return personen;
        }

        /** Jonas hat 600 min auf der Kueche gearbeitet (600 x 30 €/h / 60 = 300,00 €). */
        @Bean
        FakeBuchungsAuskunft buchungsAuskunft() {
            FakeBuchungsAuskunft buchungen = new FakeBuchungsAuskunft();
            buchungen.segment(JONAS, KUECHE, LocalDate.of(2026, 11, 10), 600);
            Instant beginn = Instant.parse("2026-12-01T07:00:00Z");
            buchungen.buchung(new BuchungInfo(BUCHUNG, JONAS, KUECHE, Standort.UNTERWEGS, beginn,
                    beginn.plusSeconds(3600), 0, 60, false));
            return buchungen;
        }
    }

    @Autowired
    private MaterialService materialService;

    @Autowired
    private VorkalkulationService vorkalkulationService;

    @Autowired
    private AnpassungsantragService antragService;

    @Autowired
    private KostenService kostenService;

    @Autowired
    private RechnungService rechnungService;

    @Autowired
    private MaterialrueckmeldungService rueckmeldungService;

    @Autowired
    private MaterialpositionRepository positionRepository;

    @Autowired
    private MaterialprotokollRepository protokollRepository;

    /** FA-M4-01, QA-M4-02: Nur der Admin pflegt den Stamm, Mitarbeiter sehen keine Preise. */
    @Test
    void materialstammNurAdminUndKeinePreiseFuerMitarbeiter() {
        Material holz = material("ART-1", "40.00", "60.00");

        assertThat(holz.isAktiv()).isTrue();
        assertThatThrownBy(() -> material("ART-1", "1.00", "2.00"))
                .isInstanceOf(FachlicheException.class)
                .hasMessage("Die Artikelnummer ART-1 ist bereits vergeben.");
        assertThatThrownBy(() -> materialService.anlegen(Rolle.PROJEKTLEITUNG, daten("ART-2", "1.00", "2.00")))
                .isInstanceOf(ZugriffVerweigertException.class);
        assertThatThrownBy(() -> materialService.alle(Rolle.MITARBEITER))
                .isInstanceOf(ZugriffVerweigertException.class);
        assertThat(materialService.alle(Rolle.PROJEKTLEITUNG)).hasSize(1);
    }

    /** FA-M4-02/03, QA-M4-03: Vorkalkulation kaufmaennisch gerundet, Protokoll GEBUCHT. */
    @Test
    void vorkalkulationRundetKaufmaennischUndProtokolliert() {
        Material leim = material("ART-3", "0.25", "0.45");

        vorkalkulationService.positionHinzufuegen(LENA_PL, Rolle.PROJEKTLEITUNG, KUECHE, leim.getId(),
                new BigDecimal("0.5"));

        Vorkalkulation kalkulation = vorkalkulationService.vorkalkulation(LENA_PL, Rolle.PROJEKTLEITUNG, KUECHE);
        // 0,5 x 0,25 = 0,125 -> 0,13 (HALF_UP); 0,5 x 0,45 = 0,225 -> 0,23
        assertThat(kalkulation.summeKosten()).isEqualTo(new BigDecimal("0.13"));
        assertThat(kalkulation.summeVerkauf()).isEqualTo(new BigDecimal("0.23"));
        assertThat(kalkulation.summeDeckungsbeitrag()).isEqualTo(new BigDecimal("0.10"));
        assertThat(protokoll()).extracting(Materialprotokoll::getAktion).containsExactly(Protokollaktion.GEBUCHT);
        assertThatThrownBy(() -> vorkalkulationService.positionHinzufuegen(JONAS, Rolle.MITARBEITER, KUECHE,
                leim.getId(), BigDecimal.ONE)).isInstanceOf(ZugriffVerweigertException.class);
    }

    /** FA-M4-04/05/06, QA-M4-01: Mehrbedarf ablehnen nur mit Kommentar, Freigabe erhoeht die Soll-Menge. */
    @Test
    void mehrbedarfFreigebenErhoehtSollMengeUndProtokolliert() {
        Materialposition position = planen("12.00");
        Materialanpassungsantrag antrag = antragService.einreichen(JONAS, Rolle.MITARBEITER, position.getId(),
                new BigDecimal("1.5"), Mehrbedarfsgrund.VERSCHNITT, "Verschnitt bei den Seitenteilen");
        assertThat(antrag.getStatus()).isEqualTo(Antragsstatus.OFFEN);

        assertThatThrownBy(() -> antragService.ablehnen(LENA_PL, Rolle.PROJEKTLEITUNG, antrag.getId(), " "))
                .isInstanceOf(FachlicheException.class);
        antragService.freigeben(LENA_PL, Rolle.PROJEKTLEITUNG, antrag.getId());

        assertThat(antrag.getStatus()).isEqualTo(Antragsstatus.GENEHMIGT);
        assertThat(positionRepository.findById(position.getId()).orElseThrow().getSollMenge())
                .isEqualByComparingTo("13.50");
        Materialprotokoll freigabe = protokoll().get(1);
        assertThat(freigabe.getAktion()).isEqualTo(Protokollaktion.GENEHMIGT);
        assertThat(freigabe.getAlterWert()).isEqualByComparingTo("12.00");
        assertThat(freigabe.getNeuerWert()).isEqualByComparingTo("13.50");
        assertThatThrownBy(() -> antragService.freigeben(LENA_PL, Rolle.PROJEKTLEITUNG, antrag.getId()))
                .isInstanceOf(FachlicheException.class);
    }

    /** FA-M4-07/08: Personal plus Material, Unterdeckung wenn der Angebotspreis darunter liegt. */
    @Test
    void kostenAusPersonalUndMaterialMitUnterdeckungswarnung() {
        planen("5.00");

        Kostenuebersicht kosten = kostenService.kosten(LENA_PL, Rolle.PROJEKTLEITUNG, KUECHE);
        assertThat(kosten.materialkosten()).isEqualByComparingTo("200.00");
        assertThat(kosten.personalkosten()).isEqualByComparingTo("300.00");
        assertThat(kosten.gesamtkosten()).isEqualByComparingTo("500.00");

        kostenService.setzeAngebotspreis(LENA_PL, Rolle.PROJEKTLEITUNG, KUECHE, new BigDecimal("499.99"));
        assertThat(kostenService.kosten(LENA_PL, Rolle.PROJEKTLEITUNG, KUECHE).kostendeckung())
                .isEqualTo(Kostendeckung.UNTERDECKUNG);
        kostenService.setzeAngebotspreis(LENA_PL, Rolle.PROJEKTLEITUNG, KUECHE, new BigDecimal("1000.00"));
        assertThatThrownBy(() -> kostenService.kosten(JONAS, Rolle.MITARBEITER, KUECHE))
                .isInstanceOf(ZugriffVerweigertException.class);
    }

    /** FA-M4-K1 und K2: Rechnung mit Marge und MwSt, Materialrueckmeldung zur eigenen Buchung. */
    @Test
    void rechnungUndMaterialrueckmeldung() {
        Material holz = planen("5.00").getMaterial();

        // Selbstkosten 500,00 x 1,15 = 575,00 netto; x 1,19 = 684,25 brutto
        assertThat(rechnungService.rechnung(LENA_PL, Rolle.PROJEKTLEITUNG, KUECHE).brutto())
                .isEqualByComparingTo("684.25");
        assertThat(new String(rechnungService.pdf(LENA_PL, Rolle.PROJEKTLEITUNG, KUECHE), 0, 5)).isEqualTo("%PDF-");

        rueckmeldungService.melden(JONAS, Rolle.MITARBEITER, BUCHUNG, Map.of(holz.getId(), new BigDecimal("2.345")));
        assertThat(rueckmeldungService.verbrauch(LENA_PL, Rolle.PROJEKTLEITUNG, KUECHE))
                .singleElement().satisfies(v -> assertThat(v.verbraucht()).isEqualByComparingTo("2.35"));
        assertThatThrownBy(() -> rueckmeldungService.melden(JONAS, Rolle.MITARBEITER, BUCHUNG,
                Map.of(holz.getId(), BigDecimal.ONE))).isInstanceOf(FachlicheException.class);
    }

    private Material material(String artikelnummer, String ek, String vk) {
        return materialService.anlegen(Rolle.ADMIN, daten(artikelnummer, ek, vk));
    }

    private static MaterialDaten daten(String artikelnummer, String ek, String vk) {
        return new MaterialDaten(artikelnummer, "Material " + artikelnummer, null, Einheit.QUADRATMETER,
                new BigDecimal(ek), new BigDecimal(vk));
    }

    /** Plant Holz (EK 40 €, VK 60 €) mit der angegebenen Soll-Menge in der Kueche ein. */
    private Materialposition planen(String menge) {
        Material holz = material("ART-1", "40.00", "60.00");
        return vorkalkulationService.positionHinzufuegen(LENA_PL, Rolle.PROJEKTLEITUNG, KUECHE, holz.getId(),
                new BigDecimal(menge));
    }

    private List<Materialprotokoll> protokoll() {
        return protokollRepository.findByMaterialpositionProjektIdOrderByZeitpunktAscIdAsc(KUECHE);
    }
}
