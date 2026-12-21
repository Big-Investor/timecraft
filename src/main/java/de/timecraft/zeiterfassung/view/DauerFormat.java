package de.timecraft.zeiterfassung.view;

import java.time.Duration;
/**
 * Zeigt Dauern und Salden als Stunden und Minuten, damit alle Seiten von M2 sie gleich schreiben.
 *
 * @author Noah Cipa
 */
public final class DauerFormat {

    private DauerFormat() {
        // Nur statische Methoden
    }

    /** Dauer als Stunden und Minuten, z. B. "7:05". Auch mehr als 24 Stunden bleiben Stunden ("38:30"). */
    public static String text(Duration dauer) {
        return dauer.toHours() + ":" + String.format("%02d", dauer.toMinutesPart());
    }

    /** Saldo in Minuten mit Vorzeichen, z. B. "+1:15" oder "−0:30". Null Minuten sind "+0:00". */
    public static String saldo(int minuten) {
        String vorzeichen = minuten < 0 ? "−" : "+";
        return vorzeichen + text(Duration.ofMinutes(Math.abs(minuten)));
    }
}
