package de.timecraft.zeiterfassung.service;

import static de.timecraft.zeiterfassung.service.Testdaten.JONAS_BECKER;
import static de.timecraft.zeiterfassung.service.Testdaten.jonas;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.benutzer.api.UrlaubsDaten;
import de.timecraft.projekte.api.ProjektAuskunft;
import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import de.timecraft.zeiterfassung.model.Abwesenheit;
import de.timecraft.zeiterfassung.model.Urlaubskonto;
import de.timecraft.zeiterfassung.repository.AbwesenheitRepository;

/**
 * Prüft die Berechnung des Resturlaubs (FA-M2-K5), ohne Datenbank.
 *
 * @author Noah Cipa
 */
class AbwesenheitServiceTest {

    private static final LocalDate MONTAG = LocalDate.of(2026, 10, 19);
    private static final LocalDate SONNTAG = LocalDate.of(2026, 10, 25);

    private final AbwesenheitRepository abwesenheitRepository = mock(AbwesenheitRepository.class);
    private final FeiertagService feiertagService = mock(FeiertagService.class);
    private final MitarbeiterAuskunft mitarbeiterAuskunft = mock(MitarbeiterAuskunft.class);
    private final ProjektAuskunft projektAuskunft = mock(ProjektAuskunft.class);
    private final AbwesenheitService service = new AbwesenheitService(abwesenheitRepository, feiertagService,
            mitarbeiterAuskunft, new ZugriffsPruefung(projektAuskunft, mitarbeiterAuskunft));

    @BeforeEach
    void jonasHat30UrlaubstageUndZweiUebertrag() {
        when(mitarbeiterAuskunft.finde(JONAS_BECKER)).thenReturn(Optional.of(jonas()));
        when(mitarbeiterAuskunft.urlaubsdaten(JONAS_BECKER, 2026)).thenReturn(Optional.of(new UrlaubsDaten(2026, 30, 2)));
    }

    @Test
    void resturlaubIstAnspruchPlusUebertragMinusUrlaub() {
        abwesenheitenVonJonas(new Abwesenheit(1, 50L, AbwesenheitsArt.URLAUB, MONTAG, SONNTAG),
                new Abwesenheit(1, 51L, AbwesenheitsArt.KRANKHEIT, MONTAG.plusDays(14), MONTAG.plusDays(15)),
                new Abwesenheit(1, 52L, AbwesenheitsArt.SONSTIGE, MONTAG.plusDays(21), MONTAG.plusDays(21)));

        // 30 Anspruch + 2 Übertrag - 5 Urlaubstage, Krankheit und Sonstiges zählen nicht
        assertThat(service.urlaubskonto(JONAS_BECKER, Rolle.MITARBEITER, 2026))
                .isEqualTo(new Urlaubskonto(2026, 30, 2, 5, 27));
    }

    /** Diese Abwesenheiten liefert das Repository, egal nach welchem Zeitraum gefragt wird. */
    private void abwesenheitenVonJonas(Abwesenheit... abwesenheiten) {
        when(abwesenheitRepository.findByMitarbeiterIdAndVonLessThanEqualAndBisGreaterThanEqual(anyLong(), any(), any()))
                .thenReturn(List.of(abwesenheiten));
    }
}
