package de.timecraft.kalender.service;

import static de.timecraft.kalender.service.Testdaten.BERLIN;
import static de.timecraft.kalender.service.Testdaten.instant;
import static de.timecraft.kalender.service.Testdaten.person;
import static de.timecraft.kalender.service.Testdaten.projekt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.kalender.model.KalenderEintrag;
import de.timecraft.kalender.model.KalenderFilter;
import de.timecraft.kalender.model.KalenderInhalt;
import de.timecraft.kalender.model.Kalenderansicht;
import de.timecraft.projekte.api.ProjektAuskunft;
import de.timecraft.zeiterfassung.api.BuchungInfo;
import de.timecraft.zeiterfassung.api.BuchungsAuskunft;
import de.timecraft.zeiterfassung.api.Standort;
import de.timecraft.zeiterfassung.api.ZeitSegment;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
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

    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);

    private final BuchungsAuskunft buchungen = mock(BuchungsAuskunft.class);
    private final ProjektAuskunft projekte = mock(ProjektAuskunft.class);
    private final MitarbeiterAuskunft personen = mock(MitarbeiterAuskunft.class);
    // Donnerstag, 22.10.2026, 10:28 Uhr
    private final KalenderService service = new KalenderService(buchungen, projekte, personen,
            Clock.fixed(Instant.parse("2026-10-22T08:28:00Z"), BERLIN));

    /** Legt die Personen und Projekte an, aus denen sich die Rechte der Projektleitung Petra ergeben. */
    @BeforeEach
    void vorbereiten() {
        // Nicht vorbelegt bleibt: finde(999) = leer, istZugeordnet = false (Ben ist entfernt)
        for (var p : List.of(person(MIA_FREMDES_TEAM, "Mia", "Fischer", Rolle.MITARBEITER, true),
                person(BEN_ENTFERNT, "Ben", "Becker", Rolle.MITARBEITER, true),
                person(NORA_NUR_ARCHIV, "Nora", "Hahn", Rolle.MITARBEITER, true),
                person(KARL_EHEMALIG, "Karl", "Engel", Rolle.MITARBEITER, false))) {
            when(personen.finde(p.mitarbeiterId())).thenReturn(Optional.of(p));
        }
        var einbaukueche = projekt(KUECHE, "Einbauküche Wagner", PETRA_PL, true);
        var treppe = projekt(TREPPE, "Treppe Lindenstraße", PETRA_PL, true);
        var altbau = projekt(ARCHIV, "Altbau Sanierung", PETRA_PL, false);
        when(projekte.finde(KUECHE)).thenReturn(Optional.of(einbaukueche));
        when(projekte.finde(TREPPE)).thenReturn(Optional.of(treppe));
        when(projekte.verantworteteProjekte(PETRA_PL)).thenReturn(List.of(einbaukueche, treppe, altbau));
        when(projekte.istZugeordnet(JONAS, KUECHE)).thenReturn(true);
        when(projekte.istZugeordnet(NORA_NUR_ARCHIV, ARCHIV)).thenReturn(true);
        when(projekte.istZugeordnet(MIA_FREMDES_TEAM, FREMD)).thenReturn(true);
    }

    /** Prueft, ob eine Buchung ueber Mitternacht auf beiden Tagen erscheint und in beide Summen eingeht. */
    @Test
    void buchungUeberMitternachtWirdAufBeideTageAufgeteilt() {
        segmente(segment(1, KUECHE, Standort.BUERO, "2026-10-20", "2026-10-20T22:00", "2026-10-21T00:00", 120),
                segment(1, KUECHE, Standort.BUERO, "2026-10-21", "2026-10-21T00:00", "2026-10-21T02:30", 150));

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

    /** Prueft, ob Projekt- und Standortfilter zusammen wirken und nur die passenden Buchungen mitzaehlen. */
    @Test
    void beideFilterWirkenGemeinsamAuchAufDieSummen() {
        // Mo Kueche unterwegs 4 h, Di Treppe Buero 3 h, Mi Kueche Buero 2 h,
        // Do Kueche unterwegs, laeuft seit 07:02 (bis jetzt 10:28 = 206 Minuten)
        segmente(segment(1, KUECHE, Standort.UNTERWEGS, "2026-10-19", "2026-10-19T08:00", "2026-10-19T12:00", 240),
                segment(2, TREPPE, Standort.BUERO, "2026-10-20", "2026-10-20T08:00", "2026-10-20T11:00", 180),
                segment(3, KUECHE, Standort.BUERO, "2026-10-21", "2026-10-21T08:00", "2026-10-21T10:00", 120));
        when(buchungen.buchungen(any(Long.class), any(), any())).thenReturn(List.of(
                new BuchungInfo(4, JONAS, KUECHE, Standort.UNTERWEGS, instant("2026-10-22T07:02"), null, 0, 0, false)));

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

    /** Laedt die Woche ab Montag aus dem eigenen Kalender von Jonas. */
    private KalenderInhalt eigeneWoche(KalenderFilter filter) {
        return service.eigenerKalender(JONAS, Rolle.MITARBEITER, Kalenderansicht.WOCHE, MONTAG, filter);
    }

    /** Ein Tagesteil einer Buchung von Jonas, wie M2 ihn liefert. */
    private static ZeitSegment segment(long id, long projektId, Standort standort, String tag, String beginn,
            String ende, int minuten) {
        return new ZeitSegment(id, JONAS, projektId, standort, LocalDate.parse(tag), instant(beginn), instant(ende),
                minuten);
    }

    /** Legt fest, welche Tagesteile M2 fuer Jonas im Oktober liefert. */
    private void segmente(ZeitSegment... segmente) {
        when(buchungen.segmente(JONAS, OKTOBER)).thenReturn(List.of(segmente));
    }
}
