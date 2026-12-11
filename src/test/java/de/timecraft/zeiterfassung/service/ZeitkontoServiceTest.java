package de.timecraft.zeiterfassung.service;

import static de.timecraft.zeiterfassung.service.Testdaten.JONAS_BECKER;
import static de.timecraft.zeiterfassung.service.Testdaten.jonas;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;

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
import de.timecraft.projekte.api.ProjektAuskunft;
import de.timecraft.zeiterfassung.model.ZeitkontoMonat;
import de.timecraft.zeiterfassung.repository.AbwesenheitRepository;

/**
 * Jonas Becker: 40 Stunden, Montag bis Freitag, Konto ab 01.01.2026, Startsaldo 0.
 *
 * @author Noah Cipa
 */
@SpringJUnitConfig
class ZeitkontoServiceTest {

    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    @Configuration
    @Import({ZeitkontoService.class, AbwesenheitService.class, ZugriffsPruefung.class})
    static class Konfiguration {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-01-07T07:30:00Z"), BERLIN);
        }
    }

    @MockitoBean
    private ZeiteintragService zeiteintragService;
    @MockitoBean
    private FeiertagService feiertagService;
    @MockitoBean
    private AbwesenheitRepository abwesenheitRepository;
    @MockitoBean
    private MitarbeiterAuskunft mitarbeiterAuskunft;
    @MockitoBean
    private ProjektAuskunft projektAuskunft;
    @Autowired
    private ZeitkontoService service;

    @BeforeEach
    void jonasArbeitetVierzigStundenMontagBisFreitag() {
        when(mitarbeiterAuskunft.finde(JONAS_BECKER)).thenReturn(Optional.of(jonas()));
    }

    private void feiertagAm(LocalDate tag) {
        when(feiertagService.datenImZeitraum(any(), any())).thenReturn(Set.of(tag));
    }

    private void zweiEintraegeMitAchtUndNeunStunden() {
        when(zeiteintragService.istMinuten(anyLong(), any(), any())).thenReturn(17 * 60);
    }

    @Test
    void saldoStimmtMitHandrechnungUeberein() {
        feiertagAm(LocalDate.of(2026, 1, 1));
        zweiEintraegeMitAchtUndNeunStunden();

        ZeitkontoMonat januar = service.monat(JONAS_BECKER, Rolle.MITARBEITER, JONAS_BECKER, YearMonth.of(2026, 1));

        // 01.01. Feiertag, 02.01. Freitag, 05.01. und 06.01.: 3 Tage * 480 = 1440; Ist 17 h = 1020
        assertThat(januar.sollMinuten()).isEqualTo(24 * 60);
        assertThat(januar.istMinuten()).isEqualTo(17 * 60);
        assertThat(januar.saldoMonatMinuten()).isEqualTo(-420);
        assertThat(januar.gesamtsaldoMinuten()).isEqualTo(-420);
    }
}
