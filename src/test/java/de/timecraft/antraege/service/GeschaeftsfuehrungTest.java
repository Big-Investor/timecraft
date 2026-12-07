package de.timecraft.antraege.service;

import static de.timecraft.antraege.Beispiele.buchung;
import static de.timecraft.antraege.Beispiele.zeit;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.GISELA;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.HANNA;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.JONAS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.timecraft.antraege.M5Testumgebung;
import de.timecraft.antraege.fake.FakeZeiterfassung;
import de.timecraft.antraege.model.Antrag;
import de.timecraft.antraege.model.Antragsstatus;
import de.timecraft.antraege.model.Urlaubsart;
import de.timecraft.antraege.repository.AntragRepository;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.FachlicheException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import de.timecraft.zeiterfassung.api.BuchungInfo;
import de.timecraft.zeiterfassung.api.Standort;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Geschaeftsfuehrung in M5: Eigene Antraege sind sofort genehmigt, die Antraege der ihr unterstellten
 * Projektleitungen entscheidet sie selbst.
 *
 * @author Alper Sayar
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(M5Testumgebung.class)
class GeschaeftsfuehrungTest {

    private static final LocalDate MO = LocalDate.of(2026, 12, 7);
    private static final LocalDate FR = LocalDate.of(2026, 12, 11);
    private static final LocalDate DI_VORWOCHE = LocalDate.of(2026, 11, 24);

    @Autowired
    private AntragService antraege;

    @Autowired
    private EntscheidungService entscheidung;

    @Autowired
    private AntragRepository repository;

    @Autowired
    private FakeZeiterfassung zeiterfassung;

    @AfterEach
    void aufraeumen() {
        repository.deleteAll();
        zeiterfassung.leeren();
    }

    private long urlaub(long mitarbeiterId, Rolle rolle) {
        return antraege.abwesenheitBeantragen(mitarbeiterId, rolle,
                new AbwesenheitsDaten(AbwesenheitsArt.URLAUB, Urlaubsart.ERHOLUNGSURLAUB, MO, FR, null)).getId();
    }

    private Antrag gelesen(long id) {
        return repository.findById(id).orElseThrow();
    }

    @Test
    void urlaubDerGeschaeftsfuehrungIstSofortGenehmigtUndInM2Uebernommen() {
        Antrag antrag = gelesen(urlaub(GISELA, Rolle.GF));

        assertThat(antrag.getStatus()).isEqualTo(Antragsstatus.GENEHMIGT);
        assertThat(antrag.getEntscheiderId()).isEqualTo(GISELA);
        assertThat(antrag.getEntschiedenAm()).isNotNull();
        assertThat(antrag.getEntscheidungshinweis()).isEqualTo("Automatisch genehmigt");
        assertThat(zeiterfassung.abwesenheiten()).singleElement()
                .satisfies(abwesenheit -> assertThat(abwesenheit.mitarbeiterId()).isEqualTo(GISELA));
    }

    @Test
    void stornoDerGeschaeftsfuehrungHebtDieAbwesenheitSofortAuf() {
        long urlaub = urlaub(GISELA, Rolle.GF);

        long storno = antraege.stornoBeantragen(GISELA, Rolle.GF, urlaub, "Termin verschoben").getId();

        assertThat(gelesen(storno).getStatus()).isEqualTo(Antragsstatus.GENEHMIGT);
        assertThat(zeiterfassung.abwesenheiten()).isEmpty();
    }

    @Test
    void zeitkorrekturDerGeschaeftsfuehrungAendertDieBuchungSofort() {
        BuchungInfo alt = buchung(9000, GISELA, DI_VORWOCHE, LocalTime.of(7, 0), LocalTime.of(14, 30), null);
        zeiterfassung.buchungHinzufuegen(alt);

        long id = antraege.zeitkorrekturBeantragen(GISELA, Rolle.GF, new ZeitkorrekturDaten(9000L, alt.beginn(),
                zeit(DI_VORWOCHE, 16, 15), Standort.BUERO, null, "Vergessen auszustempeln")).getId();

        assertThat(gelesen(id).getStatus()).isEqualTo(Antragsstatus.GENEHMIGT);
        assertThat(zeiterfassung.buchung(9000).orElseThrow().ende()).isEqualTo(zeit(DI_VORWOCHE, 16, 15));
    }

    @Test
    void scheitertDieUebernahmeInM2WirdBeiDerGeschaeftsfuehrungNichtsGespeichert() {
        zeiterfassung.setzeFehlermodus(true);

        assertThatThrownBy(() -> urlaub(GISELA, Rolle.GF)).isInstanceOf(FachlicheException.class);
        assertThat(repository.count()).isZero();
    }

    @Test
    void geschaeftsfuehrungGenehmigtUndLehntAntraegeDerProjektleitungAb() {
        long erster = urlaub(HANNA, Rolle.PROJEKTLEITUNG);
        assertThat(gelesen(erster).getStatus()).isEqualTo(Antragsstatus.OFFEN);
        assertThat(antraege.zustaendigeAntraege(GISELA, Rolle.GF, AntragFilter.alle()))
                .extracting(ansicht -> ansicht.antrag().getId()).containsExactly(erster);

        entscheidung.ablehnen(GISELA, Rolle.GF, erster, "Messewoche");
        long zweiter = urlaub(HANNA, Rolle.PROJEKTLEITUNG);
        entscheidung.genehmigen(GISELA, Rolle.GF, zweiter, null);

        assertThat(gelesen(erster).getStatus()).isEqualTo(Antragsstatus.ABGELEHNT);
        assertThat(gelesen(zweiter).getStatus()).isEqualTo(Antragsstatus.GENEHMIGT);
    }

    @Test
    void geschaeftsfuehrungEntscheidetKeineAntraegeVonMitarbeitern() {
        long id = urlaub(JONAS, Rolle.MITARBEITER);

        assertThatThrownBy(() -> entscheidung.genehmigen(GISELA, Rolle.GF, id, null))
                .isInstanceOf(ZugriffVerweigertException.class);
        assertThat(gelesen(id).getStatus()).isEqualTo(Antragsstatus.OFFEN);
    }
}
