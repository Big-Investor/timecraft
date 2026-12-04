package de.timecraft.kalender.service;

import static de.timecraft.kalender.service.Testdaten.BERLIN;
import static de.timecraft.kalender.service.Testdaten.instant;
import static de.timecraft.kalender.service.Testdaten.projekt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.kalender.fake.FakeBuchungsAuskunft;
import de.timecraft.kalender.fake.FakeMitarbeiterAuskunft;
import de.timecraft.kalender.fake.FakeProjektAuskunft;
import de.timecraft.kalender.model.KalenderEintrag;
import de.timecraft.kalender.model.KalenderFilter;
import de.timecraft.kalender.model.KalenderInhalt;
import de.timecraft.kalender.model.Kalenderansicht;
import de.timecraft.zeiterfassung.api.BuchungInfo;
import de.timecraft.zeiterfassung.api.Standort;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Kalender lesen: Mitternachts-Split und Summen (FA-M6-04, QA-M6-01), Filter (FA-M6-06)
 * und Rechte der Projektleitung beim fremden Kalender (FA-M6-07, QA-M6-03).
 *
 * @author Bennet Antonio Brinkmeier
 */
class KalenderServiceTest {

    private static final LocalDate MONTAG = LocalDate.of(2026, 10, 19);

    // Personen
    private static final long JONAS = 1;
    private static final long PETRA_PL = 2;
    private static final long KARL_EHEMALIG = 5;
    private static final long MIA_FREMDES_TEAM = 6;
    private static final long OTTO_PL = 7;
    private static final long BEN_ENTFERNT = 8;
    private static final long NORA_NUR_ARCHIV = 9;

    // Projekte
    private static final long KUECHE = 1024;   // Petra, aktiv: Jonas, Karl
    private static final long TREPPE = 1031;   // Petra, aktiv: Jonas
    private static final long ARCHIV = 1001;   // Petra, archiviert: Nora
    private static final long FREMD = 2001;    // Otto, aktiv: Mia

    private final FakeBuchungsAuskunft buchungen = new FakeBuchungsAuskunft();
    private final FakeProjektAuskunft projekte = new FakeProjektAuskunft();
    private final FakeMitarbeiterAuskunft personen = new FakeMitarbeiterAuskunft();
    // Donnerstag, 22.10.2026, 10:28 Uhr
    private final KalenderService service = new KalenderService(buchungen, projekte, personen,
            Clock.fixed(Instant.parse("2026-10-22T08:28:00Z"), BERLIN));

    KalenderServiceTest() {
        personen.hinzufuegen(JONAS, "Jonas", "Becker", Rolle.MITARBEITER, true);
        personen.hinzufuegen(PETRA_PL, "Petra", "Schulz", Rolle.PROJEKTLEITUNG, true);
        personen.hinzufuegen(KARL_EHEMALIG, "Karl", "Engel", Rolle.MITARBEITER, false);
        personen.hinzufuegen(MIA_FREMDES_TEAM, "Mia", "Fischer", Rolle.MITARBEITER, true);
        personen.hinzufuegen(OTTO_PL, "Otto", "Graf", Rolle.PROJEKTLEITUNG, true);
        personen.hinzufuegen(BEN_ENTFERNT, "Ben", "Becker", Rolle.MITARBEITER, true);
        personen.hinzufuegen(NORA_NUR_ARCHIV, "Nora", "Hahn", Rolle.MITARBEITER, true);

        projekte.hinzufuegen(projekt(KUECHE, "Einbauküche Wagner", PETRA_PL, true), JONAS, KARL_EHEMALIG);
        projekte.hinzufuegen(projekt(TREPPE, "Treppe Lindenstraße", PETRA_PL, true), JONAS);
        projekte.hinzufuegen(projekt(ARCHIV, "Altbau Sanierung", PETRA_PL, false), NORA_NUR_ARCHIV);
        projekte.hinzufuegen(projekt(FREMD, "Dachstuhl Meier", OTTO_PL, true), MIA_FREMDES_TEAM);
    }

    @Test
    void buchungUeberMitternachtWirdAufBeideTageAufgeteilt() {
        buchung(1, KUECHE, Standort.BUERO, "2026-10-20T22:00", "2026-10-21T02:30");

        KalenderInhalt inhalt = eigeneWoche(KalenderFilter.KEINER);

        assertThat(inhalt.eintraege()).hasSize(2);
        KalenderEintrag erster = inhalt.eintraege().get(0);
        KalenderEintrag zweiter = inhalt.eintraege().get(1);
        assertThat(erster.tag()).isEqualTo(LocalDate.of(2026, 10, 20));
        assertThat(erster.ende()).isEqualTo(LocalDateTime.parse("2026-10-21T00:00"));
        assertThat(zweiter.tag()).isEqualTo(LocalDate.of(2026, 10, 21));
        assertThat(zweiter.beginn()).isEqualTo(LocalDateTime.parse("2026-10-21T00:00"));
        assertThat(inhalt.tagessummen().get(LocalDate.of(2026, 10, 20))).isEqualTo(120);
        assertThat(inhalt.tagessummen().get(LocalDate.of(2026, 10, 21))).isEqualTo(150);
        assertThat(inhalt.gesamtMinuten()).isEqualTo(270);
    }

    @Test
    void beideFilterWirkenGemeinsamAuchAufDieSummen() {
        // Mo Kueche unterwegs 4 h, Di Treppe Buero 3 h, Mi Kueche Buero 2 h,
        // Do Kueche unterwegs, laeuft seit 07:02 (bis jetzt 10:28 = 206 Minuten)
        buchung(1, KUECHE, Standort.UNTERWEGS, "2026-10-19T08:00", "2026-10-19T12:00");
        buchung(2, TREPPE, Standort.BUERO, "2026-10-20T08:00", "2026-10-20T11:00");
        buchung(3, KUECHE, Standort.BUERO, "2026-10-21T08:00", "2026-10-21T10:00");
        buchungen.hinzufuegen(new BuchungInfo(4, JONAS, KUECHE, Standort.UNTERWEGS,
                instant("2026-10-22T07:02"), null, 0, 0, false));

        KalenderInhalt inhalt = eigeneWoche(new KalenderFilter(KUECHE, Standort.UNTERWEGS));

        assertThat(inhalt.eintraege()).extracting(KalenderEintrag::zeiteintragId).containsExactly(1L, 4L);
        assertThat(inhalt.tagessummen().get(LocalDate.of(2026, 10, 21))).isZero();
        assertThat(inhalt.gesamtMinuten()).isEqualTo(240 + 206);
    }

    /** Aequivalenzklassen: entfernt, fremdes Team, nur archiviertes Projekt, deaktiviert, unbekannt (UC-M6-04 1a, 3a). */
    @ParameterizedTest
    @ValueSource(longs = {BEN_ENTFERNT, MIA_FREMDES_TEAM, NORA_NUR_ARCHIV, KARL_EHEMALIG, 999})
    void projektleitungDarfNurIhrTeamDirektAufrufen(long person) {
        assertThatThrownBy(() -> service.fremderKalender(PETRA_PL, Rolle.PROJEKTLEITUNG, person,
                Kalenderansicht.WOCHE, MONTAG, KalenderFilter.KEINER))
                .isInstanceOf(ZugriffVerweigertException.class)
                .hasMessage("Sie dürfen nur Kalender von Mitarbeitern Ihrer aktiven Projekte öffnen.");
    }

    private KalenderInhalt eigeneWoche(KalenderFilter filter) {
        return service.eigenerKalender(JONAS, Rolle.MITARBEITER, Kalenderansicht.WOCHE, MONTAG, filter);
    }

    private void buchung(long id, long projektId, Standort standort, String beginn, String ende) {
        buchungen.hinzufuegen(new BuchungInfo(id, JONAS, projektId, standort, instant(beginn), instant(ende), 0, 0, false));
    }
}
