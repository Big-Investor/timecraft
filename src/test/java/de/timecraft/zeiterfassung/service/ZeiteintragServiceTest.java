package de.timecraft.zeiterfassung.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.zeiterfassung.api.Standort;
import de.timecraft.zeiterfassung.fake.FakeMitarbeiterAuskunft;
import de.timecraft.zeiterfassung.fake.FakeProjektAuskunft;
import de.timecraft.zeiterfassung.model.Pause;
import de.timecraft.zeiterfassung.model.Zeiteintrag;
import de.timecraft.zeiterfassung.repository.PauseRepository;
import de.timecraft.zeiterfassung.repository.ZeiteintragRepository;

/** @author Noah Cipa */
class ZeiteintragServiceTest {

    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final Clock FESTE_UHR = Clock.fixed(Instant.parse("2026-10-22T07:30:00Z"), BERLIN);
    private static final Instant JETZT = Instant.parse("2026-10-22T07:30:00Z");

    private final ZeiteintragRepository zeiteintragRepository = mock(ZeiteintragRepository.class);
    private final PauseRepository pauseRepository = mock(PauseRepository.class);
    private final AbwesenheitService abwesenheitService = mock(AbwesenheitService.class);
    private final FeiertagService feiertagService = mock(FeiertagService.class);
    private final ZeiteintragService service = new ZeiteintragService(
            zeiteintragRepository, pauseRepository, new PausenRegelService(),
            new FakeMitarbeiterAuskunft(Rolle.MITARBEITER), new FakeProjektAuskunft(), abwesenheitService,
            feiertagService, new ZugriffsPruefung(new FakeProjektAuskunft(), new FakeMitarbeiterAuskunft(Rolle.MITARBEITER)), FESTE_UHR);

    @BeforeEach
    void speichernLiefertDasGespeicherte() {
        when(zeiteintragRepository.save(any(Zeiteintrag.class))).thenAnswer(aufruf -> aufruf.getArgument(0));
        when(pauseRepository.save(any(Pause.class))).thenAnswer(aufruf -> aufruf.getArgument(0));
    }

    @Test
    void einstempelnSpeichertEintragMitServerzeit() {
        Zeiteintrag eintrag = service.einstempeln(1, Rolle.MITARBEITER, Standort.HOMEOFFICE, null);

        assertThat(eintrag.getBeginn()).isEqualTo(JETZT);
        assertThat(eintrag.getEnde()).isNull();
        assertThat(eintrag.getStandort()).isEqualTo(Standort.HOMEOFFICE);
    }
}
