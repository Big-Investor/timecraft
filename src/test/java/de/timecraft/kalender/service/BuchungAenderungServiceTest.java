package de.timecraft.kalender.service;

import static de.timecraft.kalender.service.Testdaten.BERLIN;
import static de.timecraft.kalender.service.Testdaten.instant;
import static de.timecraft.kalender.service.Testdaten.person;
import static de.timecraft.kalender.service.Testdaten.projekt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.kalender.model.BuchungAenderungEingabe;
import de.timecraft.kalender.service.UngueltigeAenderungException.Feld;
import de.timecraft.zeiterfassung.api.AenderungsArt;
import de.timecraft.projekte.api.ProjektAuskunft;
import de.timecraft.zeiterfassung.api.BuchungInfo;
import de.timecraft.zeiterfassung.api.BuchungsAenderung;
import de.timecraft.zeiterfassung.api.BuchungsAuskunft;
import de.timecraft.zeiterfassung.api.Standort;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

/**
 * Aendern einer Buchung: Normalfall der Projektleitung (FA-M6-08, 12) und ungueltige Eingaben
 * als Aequivalenzklassen (FA-M6-09, UC-M6-05 4a, 4c).
 *
 * @author Bennet Antonio Brinkmeier
 */
@SpringJUnitConfig
class BuchungAenderungServiceTest {

    private static final long JONAS = 1;
    private static final long PETRA_PL = 2;
    private static final long ADMIN = 3;
    private static final long KUECHE = 1024;   // Petra, aktiv: Jonas
    private static final long JONAS_KUECHE = 101;
    private static final String BEGRUENDUNG = "Ausstempeln vergessen";

    /** Montag, 02.11.2026, 10:28 Uhr (Winterzeit). */
    @Configuration
    @Import(BuchungAenderungService.class)
    static class Konfiguration {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-11-02T09:28:00Z"), BERLIN);
        }
    }

    @MockitoBean
    private BuchungsAuskunft buchungen;
    @MockitoBean
    private BuchungsAenderung aenderung;
    @MockitoBean
    private ProjektAuskunft projekte;
    @MockitoBean
    private MitarbeiterAuskunft personen;
    @Autowired
    private BuchungAenderungService service;

    @BeforeEach
    void vorbereiten() {
        when(personen.finde(JONAS)).thenReturn(Optional.of(person(JONAS, "Jonas", "Becker", Rolle.MITARBEITER, true)));
        when(projekte.verantworteteProjekte(PETRA_PL))
                .thenReturn(List.of(projekt(KUECHE, "Einbauküche Wagner", PETRA_PL, true)));
        when(projekte.istZugeordnet(JONAS, KUECHE)).thenReturn(true);
        when(buchungen.buchung(JONAS_KUECHE)).thenReturn(Optional.of(new BuchungInfo(JONAS_KUECHE, JONAS, KUECHE,
                Standort.BUERO, instant("2026-10-20T07:00"), instant("2026-10-20T15:30"), 0, 0, false)));
    }

    @Test
    void projektleitungAendertBuchungAufIhrProjektUndM2BekommtAlleWerte() {
        BuchungInfo stand = service.buchungZumAendern(PETRA_PL, Rolle.PROJEKTLEITUNG, JONAS_KUECHE);

        service.aendern(PETRA_PL, Rolle.PROJEKTLEITUNG, stand, eingabe("2026-10-20T07:30", "2026-10-20T16:00",
                Standort.HOMEOFFICE, "  " + BEGRUENDUNG + "  "));

        verify(aenderung).aendern(JONAS_KUECHE, instant("2026-10-20T07:30"), instant("2026-10-20T16:00"),
                Standort.HOMEOFFICE, KUECHE, AenderungsArt.AENDERUNG, PETRA_PL, BEGRUENDUNG);
    }

    /** Aequivalenzklassen ungueltiger Eingaben: je Klasse ein Vertreter, Meldung am Feld, nichts gespeichert. */
    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
        "2026-10-20T07:00, 2026-10-20T15:00, BUERO, null,   BEGRUENDUNG, Bitte geben Sie eine Begründung an.",
        "2026-10-20T07:00, 2026-10-20T15:00, BUERO, '   ',  BEGRUENDUNG, Bitte geben Sie eine Begründung an.",
        "2026-10-20T15:00, 2026-10-20T07:00, BUERO, Grund,  ENDE,        Das Ende muss nach dem Beginn liegen.",
        "2026-10-20T15:00, 2026-10-20T15:00, BUERO, Grund,  ENDE,        Das Ende muss nach dem Beginn liegen.",
        "2026-11-02T09:00, 2026-11-02T10:29, BUERO, Grund,  ENDE,        Das Ende darf nicht in der Zukunft liegen.",
        "null,             2026-10-20T15:00, BUERO, Grund,  BEGINN,      Bitte geben Sie den Beginn an.",
        "2026-10-20T07:00, null,             BUERO, Grund,  ENDE,        Bitte geben Sie das Ende an.",
        "2026-10-20T07:00, 2026-10-20T15:00, null,  Grund,  STANDORT,    Bitte wählen Sie einen Standort."
    })
    void ungueltigeEingabeWirdAmFeldGemeldetUndNichtsGespeichert(String beginn, String ende, Standort standort,
            String begruendung, Feld feld, String meldung) {
        BuchungInfo stand = service.buchungZumAendern(ADMIN, Rolle.ADMIN, JONAS_KUECHE);

        assertThatThrownBy(() -> service.aendern(ADMIN, Rolle.ADMIN, stand, eingabe(beginn, ende, standort, begruendung)))
                .isInstanceOfSatisfying(UngueltigeAenderungException.class,
                        fehler -> assertThat(fehler.feld()).isEqualTo(feld))
                .hasMessage(meldung);
        verifyNoInteractions(aenderung);
    }

    private static BuchungAenderungEingabe eingabe(String beginn, String ende, Standort standort, String begruendung) {
        return new BuchungAenderungEingabe(beginn == null ? null : LocalDateTime.parse(beginn),
                ende == null ? null : LocalDateTime.parse(ende), standort, KUECHE, begruendung);
    }
}
