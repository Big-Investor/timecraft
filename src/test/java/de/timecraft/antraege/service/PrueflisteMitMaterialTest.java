package de.timecraft.antraege.service;

import static de.timecraft.antraege.Beispiele.FESTE_UHR;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.ADMIN;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.JONAS;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.LENA;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.MEHMET;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.SARA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.timecraft.antraege.M5Testumgebung;
import de.timecraft.antraege.fake.FakeMaterialantragPruefung;
import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.antraege.model.Antragstyp;
import de.timecraft.antraege.model.Urlaubsart;
import de.timecraft.antraege.repository.AntragRepository;
import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.geruest.common.NichtAngemeldetException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Gemeinsame Seite "Anträge prüfen": M5-Antraege und Materialanpassungsantraege aus M4 in einer Liste,
 * Materialantraege werden ueber die Schnittstelle von M4 entschieden (Wunsch Alper Sayar, 02.12.2026).
 *
 * @author Alper Sayar
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(M5Testumgebung.class)
class PrueflisteMitMaterialTest {

    private static final LocalDate MO = LocalDate.of(2026, 12, 7);
    private static final LocalDate FR = LocalDate.of(2026, 12, 11);
    private static final Instant VORGESTERN = FESTE_UHR.instant().minus(Duration.ofDays(2));

    @Autowired
    private AntragService antraege;

    @Autowired
    private EntscheidungService entscheidung;

    @Autowired
    private AntragRepository repository;

    @Autowired
    private FakeMaterialantragPruefung material;

    private long urlaub;

    @BeforeEach
    void antraegeAnlegen() {
        urlaub = antraege.abwesenheitBeantragen(JONAS, Rolle.MITARBEITER,
                new AbwesenheitsDaten(AbwesenheitsArt.URLAUB, Urlaubsart.ERHOLUNGSURLAUB, MO, FR, null)).getId();
        material.hinzufuegen(FakeMaterialantragPruefung.offen(900, MEHMET, VORGESTERN));
        material.hinzufuegen(FakeMaterialantragPruefung.offen(901, SARA, VORGESTERN.minusSeconds(60)));
    }

    @AfterEach
    void aufraeumen() {
        repository.deleteAll();
        material.leeren();
    }

    @Test
    void alleAntraegeStehenInEinerListeNeuesteZuerst() {
        List<Pruefeintrag> liste = antraege.pruefliste(LENA, Rolle.PROJEKTLEITUNG, AntragFilter.alle());

        assertThat(liste).extracting(Pruefeintrag::antragId).containsExactly(urlaub, 900L, 901L);
        assertThat(liste).extracting(Pruefeintrag::typ)
                .containsExactly(Antragstyp.URLAUB, Antragstyp.MATERIALANPASSUNG, Antragstyp.MATERIALANPASSUNG);
        Pruefeintrag materialantrag = liste.get(1);
        assertThat(materialantrag.istMaterial()).isTrue();
        assertThat(materialantrag.antragstellerName()).isEqualTo("Mehmet Yılmaz");
        assertThat(materialantrag.status()).isEqualTo(Antragsstatus.OFFEN);
        assertThat(materialantrag.material().projektname()).isEqualTo("Einbauküche Wagner");
        assertThat(liste.get(0).istMaterial()).isFalse();
        assertThat(liste.get(0).antragstellerName()).isEqualTo("Jonas Becker");
    }

    @Test
    void filterGeltenAuchFuerMaterialantraege() {
        assertThat(filter(new AntragFilter(Antragstyp.MATERIALANPASSUNG, null, null, null, null)))
                .extracting(Pruefeintrag::antragId).containsExactly(900L, 901L);
        assertThat(filter(new AntragFilter(Antragstyp.URLAUB, null, null, null, null)))
                .extracting(Pruefeintrag::antragId).containsExactly(urlaub);
        assertThat(filter(new AntragFilter(null, Antragsstatus.GENEHMIGT, null, null, null))).isEmpty();
        assertThat(filter(new AntragFilter(null, null, SARA, null, null)))
                .extracting(Pruefeintrag::antragId).containsExactly(901L);
        LocalDate tagDerEinreichung = LocalDate.ofInstant(VORGESTERN, FESTE_UHR.getZone());
        assertThat(filter(new AntragFilter(Antragstyp.MATERIALANPASSUNG, null, null, tagDerEinreichung,
                tagDerEinreichung))).hasSize(2);
        assertThat(filter(new AntragFilter(Antragstyp.MATERIALANPASSUNG, null, null, tagDerEinreichung.plusDays(1),
                null))).isEmpty();
    }

    private List<Pruefeintrag> filter(AntragFilter filter) {
        return antraege.pruefliste(LENA, Rolle.PROJEKTLEITUNG, filter);
    }

    @Test
    void mitarbeiterfilterEnthaeltAuchAntragstellerDerMaterialantraege() {
        assertThat(antraege.zugeordneteMitarbeiter(LENA, Rolle.PROJEKTLEITUNG))
                .extracting(MitarbeiterInfo::mitarbeiterId).contains(JONAS, MEHMET, SARA);
    }

    @Test
    void geschaeftsfuehrungSiehtMaterialantraegeAuchOhneEigenesTeam() {
        assertThat(antraege.pruefliste(99, Rolle.GF, AntragFilter.alle()))
                .extracting(Pruefeintrag::antragId).containsExactly(900L, 901L);
    }

    @Test
    void materialantraegeWerdenUeberM4Entschieden() {
        entscheidung.materialGenehmigen(LENA, Rolle.PROJEKTLEITUNG, 900);
        entscheidung.materialAblehnen(LENA, Rolle.PROJEKTLEITUNG, 901, "Restbestand reicht");

        assertThat(material.aufrufe()).containsExactly("freigeben 900 durch 2",
                "ablehnen 901 durch 2: Restbestand reicht");
        assertThat(repository.findById(urlaub).orElseThrow().getStatus()).isEqualTo(Antragsstatus.OFFEN);
    }

    @Test
    void ablehnungEinesMaterialantragsBrauchtEinenKommentar() {
        assertThatThrownBy(() -> entscheidung.materialAblehnen(LENA, Rolle.PROJEKTLEITUNG, 900, " "))
                .isInstanceOf(FachlicheException.class)
                .hasMessage("Bitte begründen Sie die Ablehnung.");
        assertThat(material.aufrufe()).isEmpty();
    }

    @Test
    void nurLeitungDarfDieListeSehenUndMaterialantraegeEntscheiden() {
        assertThatThrownBy(() -> antraege.pruefliste(JONAS, Rolle.MITARBEITER, AntragFilter.alle()))
                .isInstanceOf(ZugriffVerweigertException.class);
        assertThatThrownBy(() -> antraege.pruefliste(ADMIN, Rolle.ADMIN, AntragFilter.alle()))
                .isInstanceOf(ZugriffVerweigertException.class);
        assertThatThrownBy(() -> antraege.pruefliste(LENA, null, AntragFilter.alle()))
                .isInstanceOf(NichtAngemeldetException.class);
        assertThatThrownBy(() -> entscheidung.materialGenehmigen(JONAS, Rolle.MITARBEITER, 900))
                .isInstanceOf(ZugriffVerweigertException.class);
        assertThatThrownBy(() -> entscheidung.materialAblehnen(ADMIN, Rolle.ADMIN, 900, "nein"))
                .isInstanceOf(ZugriffVerweigertException.class);
        assertThatThrownBy(() -> entscheidung.materialGenehmigen(LENA, null, 900))
                .isInstanceOf(NichtAngemeldetException.class);
        assertThat(material.aufrufe()).isEmpty();
    }
}
