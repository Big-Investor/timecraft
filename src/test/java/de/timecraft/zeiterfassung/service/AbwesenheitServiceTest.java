package de.timecraft.zeiterfassung.service;

import static de.timecraft.zeiterfassung.service.Testdaten.JONAS_BECKER;
import static de.timecraft.zeiterfassung.service.Testdaten.jonas;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.benutzer.api.UrlaubsDaten;
import de.timecraft.projekte.api.ProjektAuskunft;
import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import de.timecraft.zeiterfassung.model.Abwesenheit;
import de.timecraft.zeiterfassung.model.Urlaubskonto;
import de.timecraft.zeiterfassung.repository.AbwesenheitRepository;

/** @author Noah Cipa */
@SpringJUnitConfig
class AbwesenheitServiceTest {

    private static final LocalDate MONTAG = LocalDate.of(2026, 10, 19);
    private static final LocalDate SONNTAG = LocalDate.of(2026, 10, 25);

    @Configuration
    @Import({AbwesenheitService.class, ZugriffsPruefung.class})
    static class Konfiguration {
    }

    @MockitoBean
    private AbwesenheitRepository abwesenheitRepository;
    @MockitoBean
    private FeiertagService feiertagService;
    @MockitoBean
    private MitarbeiterAuskunft mitarbeiterAuskunft;
    @MockitoBean
    private ProjektAuskunft projektAuskunft;
    @Autowired
    private AbwesenheitService service;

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

        // 30 Anspruch + 2 Uebertrag - 5 Urlaubstage, Krankheit und Sonstiges zaehlen nicht
        assertThat(service.urlaubskonto(JONAS_BECKER, Rolle.MITARBEITER, 2026))
                .isEqualTo(new Urlaubskonto(2026, 30, 2, 5, 27));
    }

    private void abwesenheitenVonJonas(Abwesenheit... abwesenheiten) {
        when(abwesenheitRepository.findByMitarbeiterIdAndVonLessThanEqualAndBisGreaterThanEqual(anyLong(), any(), any()))
                .thenReturn(List.of(abwesenheiten));
    }
}
