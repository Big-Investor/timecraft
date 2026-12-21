package de.timecraft.zeiterfassung.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Prüft die Pausenregel für Erwachsene (FA-M2-13) mit Äquivalenzklassen und Grenzwerten: Pausen unter 15 Minuten
 * zählen nicht, ab 15 Minuten zählen sie. Bei zu kurzer Pause fehlt nur der Rest (Testfall M2-1).
 *
 * @author Noah Cipa
 */
class PausenRegelServiceTest {

    private final PausenRegelService regeln = new PausenRegelService();

    @Test
    void fehlendePauseWirdBerechnet() {
        // Jeweils 7 Stunden Arbeit, dafür sind 30 Minuten Pause Pflicht

        // Klasse "zählt nicht": 10 Minuten Pause -> 30 Minuten fehlen
        assertThat(regeln.fehlendePauseMinuten(7 * 60, List.of(Duration.ofMinutes(10)), false)).isEqualTo(30);
        // Klasse "zählt nicht", Grenzwert: 14 Minuten Pause -> 30 Minuten fehlen
        assertThat(regeln.fehlendePauseMinuten(7 * 60, List.of(Duration.ofMinutes(14)), false)).isEqualTo(30);

        // Klasse "zählt", Grenzwert: 15 Minuten Pause -> 15 Minuten fehlen
        assertThat(regeln.fehlendePauseMinuten(7 * 60, List.of(Duration.ofMinutes(15)), false)).isEqualTo(15);
        // Klasse "zählt": 20 Minuten Pause -> 10 Minuten fehlen
        assertThat(regeln.fehlendePauseMinuten(7 * 60, List.of(Duration.ofMinutes(20)), false)).isEqualTo(10);
    }
}
