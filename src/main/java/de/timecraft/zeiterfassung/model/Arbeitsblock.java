package de.timecraft.zeiterfassung.model;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Ein Zeiteintrag eines Tages mit seinen erfassten Pausen. Mit diesen Blöcken rechnet der PausenRegelService, ohne
 * die Datenbank zu kennen.
 *
 * @param beginn Beginn des Zeiteintrags
 * @param ende   Ende des Zeiteintrags, bei einem laufenden Eintrag der aktuelle Zeitpunkt
 * @param pausen Dauer jeder erfassten Pause
 *
 * @author Noah Cipa
 */
public record Arbeitsblock(Instant beginn, Instant ende, List<Duration> pausen) {

    /** Dauer ohne alle erfassten Pausen, auch ohne die unter 15 Minuten. */
    public int arbeitsMinuten() {
        Duration arbeit = Duration.between(beginn, ende);
        for (Duration pause : pausen) {
            arbeit = arbeit.minus(pause);
        }
        return (int) arbeit.toMinutes();
    }
}
