package de.timecraft.zeiterfassung.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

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
import de.timecraft.zeiterfassung.api.Standort;
import de.timecraft.zeiterfassung.model.Pause;
import de.timecraft.zeiterfassung.model.Zeiteintrag;
import de.timecraft.zeiterfassung.repository.PauseRepository;
import de.timecraft.zeiterfassung.repository.ZeiteintragRepository;

/** @author Noah Cipa */
@SpringJUnitConfig
class ZeiteintragServiceTest {

    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final Instant JETZT = Instant.parse("2026-10-22T07:30:00Z");

    @Configuration
    @Import({ZeiteintragService.class, PausenRegelService.class, ZugriffsPruefung.class})
    static class Konfiguration {
        @Bean
        Clock clock() {
            return Clock.fixed(JETZT, BERLIN);
        }
    }

    @MockitoBean
    private ZeiteintragRepository zeiteintragRepository;
    @MockitoBean
    private PauseRepository pauseRepository;
    @MockitoBean
    private AbwesenheitService abwesenheitService;
    @MockitoBean
    private FeiertagService feiertagService;
    @MockitoBean
    private MitarbeiterAuskunft mitarbeiterAuskunft;
    @MockitoBean
    private ProjektAuskunft projektAuskunft;
    @Autowired
    private ZeiteintragService service;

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
