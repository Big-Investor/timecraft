package de.timecraft.antraege.service;

import static de.timecraft.antraege.Beispiele.FESTE_UHR;
import static de.timecraft.antraege.Beispiele.urlaub;
import static de.timecraft.antraege.fake.FakeMitarbeiterAuskunft.JONAS;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import de.timecraft.antraege.fake.FakeMitarbeiterAuskunft;
import de.timecraft.antraege.fake.FakeProjektAuskunft;
import de.timecraft.antraege.fake.FakeZeiterfassung;
import de.timecraft.antraege.model.Urlaubsart;
import de.timecraft.antraege.repository.AntragRepository;
import de.timecraft.benutzer.api.UrlaubsDaten;
import de.timecraft.geruest.common.FachlicheException;
import java.time.LocalDate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Äquivalenzklassentest der Urlaubsregeln (FA-M5-04, FA-M5-07, QA-M5-06), ohne Spring und ohne Datenbank.
 * Jonas hat 2026 einen Anspruch von 5 Tagen und noch keinen Urlaub. Montag 07.12. bis Freitag 11.12.
 * sind genau 5 Arbeitstage, 12./13.12. ist ein Wochenende.
 * <pre>
 * Eingabe         gültig                               ungültig
 * Zeitraum        Beginn = Ende (1 Tag), Ende danach   Ende vor Beginn
 * Arbeitstage     mindestens 1                         nur Wochenende (0 Tage)
 * Resturlaub      genau aufgebraucht (5 von 5)         einen Tag zu viel (6 von 5)
 * Urlaubsart      unbezahlt zählt nicht                Sonderurlaub zählt wie Erholungsurlaub
 * </pre>
 *
 * @author Alper Sayar
 */
class UrlaubsregelnTest {

    @ParameterizedTest
    @CsvSource({
        "ERHOLUNGSURLAUB,    2026-12-07, 2026-12-07, ''",
        "ERHOLUNGSURLAUB,    2026-12-07, 2026-12-11, ''",
        "ERHOLUNGSURLAUB,    2026-12-07, 2026-12-14, Der Urlaub übersteigt Ihren Resturlaub für 2026 (noch 5 Tage).",
        "SONDERURLAUB,       2026-12-07, 2026-12-14, Der Urlaub übersteigt Ihren Resturlaub für 2026 (noch 5 Tage).",
        "UNBEZAHLTER_URLAUB, 2026-12-07, 2026-12-18, ''",
        "ERHOLUNGSURLAUB,    2026-12-11, 2026-12-07, Das Ende darf nicht vor dem Beginn liegen.",
        "ERHOLUNGSURLAUB,    2026-12-12, 2026-12-13, Im gewählten Zeitraum liegt kein Arbeitstag."})
    void urlaubWirdNachZeitraumArbeitstagenUndResturlaubGeprueft(Urlaubsart art, LocalDate von, LocalDate bis,
            String fehlermeldung) {
        FakeMitarbeiterAuskunft mitarbeiter = FakeMitarbeiterAuskunft.beispiel();
        mitarbeiter.setzeUrlaubsdaten(JONAS, new UrlaubsDaten(2026, 5, 0));
        FakeZeiterfassung zeiterfassung = new FakeZeiterfassung();
        // Das Repository ist ein Mock ohne Daten: Jonas hat noch keine anderen Anträge.
        AntragRegelnService regeln = new AntragRegelnService(mock(AntragRepository.class), mitarbeiter,
                zeiterfassung, zeiterfassung, FakeProjektAuskunft.beispiel(), FESTE_UHR);

        if (fehlermeldung.isEmpty()) {
            assertDoesNotThrow(() -> regeln.pruefe(urlaub(JONAS, art, von, bis)));
        } else {
            FachlicheException fehler = assertThrows(FachlicheException.class,
                    () -> regeln.pruefe(urlaub(JONAS, art, von, bis)));
            assertEquals(fehlermeldung, fehler.getMessage());
        }
    }
}
