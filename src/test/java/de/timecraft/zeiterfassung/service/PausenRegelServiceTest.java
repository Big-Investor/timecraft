package de.timecraft.zeiterfassung.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

/** @author Noah Cipa */
class PausenRegelServiceTest {

    private final PausenRegelService regeln = new PausenRegelService();

    @Test
    void fehlendePauseWirdBerechnet() {
        // 7 Stunden Arbeit, nur 10 Minuten Pause (zaehlt nicht) -> 30 Minuten fehlen
        assertThat(regeln.fehlendePauseMinuten(7 * 60, List.of(Duration.ofMinutes(10)), false)).isEqualTo(30);
        // 7 Stunden Arbeit, 20 Minuten Pause -> 10 Minuten fehlen
        assertThat(regeln.fehlendePauseMinuten(7 * 60, List.of(Duration.ofMinutes(20)), false)).isEqualTo(10);
    }
}
