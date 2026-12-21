package de.timecraft.zeiterfassung.model;

import java.time.Duration;
import java.util.List;

/**
 * Eine Kalenderwoche der Zeitenübersicht.
 *
 * @param kalenderwoche Nummer der Kalenderwoche
 * @param tage          nur die Tage, zu denen es etwas anzuzeigen gibt
 * @param summe         Netto-Arbeitszeit der Woche
 *
 * @author Noah Cipa
 */
public record UebersichtWoche(int kalenderwoche, List<UebersichtTag> tage, Duration summe) {
}
