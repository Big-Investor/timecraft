package de.timecraft.zeiterfassung.service;

import static de.timecraft.zeiterfassung.fake.FakeMitarbeiterAuskunft.JONAS_BECKER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Set;

import org.junit.jupiter.api.Test;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.zeiterfassung.fake.FakeMitarbeiterAuskunft;
import de.timecraft.zeiterfassung.fake.FakeProjektAuskunft;
import de.timecraft.zeiterfassung.model.ZeitkontoMonat;
import de.timecraft.zeiterfassung.repository.AbwesenheitRepository;

/**
 * Jonas Becker (Fake): 40 Stunden, Montag bis Freitag, Konto ab 01.01.2026, Startsaldo 0.
 *
 * @author Noah Cipa
 */
class ZeitkontoServiceTest {

    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final Clock UHR_OKTOBER = Clock.fixed(Instant.parse("2026-10-22T07:30:00Z"), BERLIN);
    private static final Clock UHR_JANUAR = Clock.fixed(Instant.parse("2026-01-07T07:30:00Z"), BERLIN);

    private final ZeiteintragService zeiteintragService = mock(ZeiteintragService.class);
    private final FeiertagService feiertagService = mock(FeiertagService.class);
    private final AbwesenheitRepository abwesenheitRepository = mock(AbwesenheitRepository.class);
    private final MitarbeiterAuskunft fake = new FakeMitarbeiterAuskunft(Rolle.MITARBEITER);
    private final ZeitkontoService service = service(UHR_OKTOBER, fake);

    private ZeitkontoService service(Clock uhr, MitarbeiterAuskunft mitarbeiterAuskunft) {
        ZugriffsPruefung zugriffsPruefung = new ZugriffsPruefung(new FakeProjektAuskunft(), mitarbeiterAuskunft);
        AbwesenheitService abwesenheitService = new AbwesenheitService(abwesenheitRepository, feiertagService,
                mitarbeiterAuskunft, zugriffsPruefung);
        return new ZeitkontoService(zeiteintragService, abwesenheitService, mitarbeiterAuskunft, zugriffsPruefung, uhr);
    }

    private void feiertagAm(LocalDate tag) {
        when(feiertagService.datenImZeitraum(any(), any())).thenReturn(Set.of(tag));
    }

    private void zweiEintraegeMitAchtUndNeunStunden() {
        when(zeiteintragService.istMinuten(anyLong(), any(), any())).thenReturn(17 * 60);
    }

    @Test
    void saldoStimmtMitHandrechnungUeberein() {
        ZeitkontoService januarService = service(UHR_JANUAR, fake);
        feiertagAm(LocalDate.of(2026, 1, 1));
        zweiEintraegeMitAchtUndNeunStunden();

        ZeitkontoMonat januar = januarService.monat(JONAS_BECKER, Rolle.MITARBEITER, JONAS_BECKER, YearMonth.of(2026, 1));

        // 01.01. Feiertag, 02.01. Freitag, 05.01. und 06.01.: 3 Tage * 480 = 1440; Ist 17 h = 1020
        assertThat(januar.sollMinuten()).isEqualTo(24 * 60);
        assertThat(januar.istMinuten()).isEqualTo(17 * 60);
        assertThat(januar.saldoMonatMinuten()).isEqualTo(-420);
        assertThat(januar.gesamtsaldoMinuten()).isEqualTo(-420);
    }
}
