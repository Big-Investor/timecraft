package de.timecraft.zeiterfassung.service;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Service;

import de.timecraft.zeiterfassung.model.Arbeitsblock;

/**
 * Die Regeln zu Pausen und Höchstarbeitszeit (FA-M2-12 bis FA-M2-15). Für Erwachsene gilt das Arbeitszeitgesetz
 * (ArbZG), für Minderjährige das Jugendarbeitsschutzgesetz (JArbSchG).
 * <p>
 * Diese Klasse rechnet nur mit den übergebenen Werten und braucht keine Datenbank. So lässt sich jede Regel einzeln
 * testen. Alle Zeiten sind ganze Minuten.
 *
 * @author Noah Cipa
 */
@Service
public class PausenRegelService {

    /** Kürzere Unterbrechungen zählen nicht als Pause (FA-M2-13). */
    public static final int KUERZESTE_PAUSE_MINUTEN = 15;
    /** So viele Minuten vor der Grenze beginnt die Warnung zur Höchstarbeitszeit (FA-M2-15). */
    public static final int VORWARNUNG_MINUTEN = 30;
    /** 40 Stunden in der Woche, nur für Minderjährige (§ 8 JArbSchG). */
    public static final int WOCHEN_HOECHST_MINUTEN_MINDERJAEHRIGE = 40 * 60;

    /**
     * Minderjährig bis zum Tag vor dem 18. Geburtstag (FA-M2-12). Ohne Geburtsdatum gelten die Regeln
     * für Erwachsene.
     */
    public boolean istMinderjaehrig(LocalDate geburtsdatum, LocalDate tag) {
        if (geburtsdatum == null) {
            return false;
        }
        return tag.isBefore(geburtsdatum.plusYears(18));
    }

    /**
     * Die vorgeschriebene Pause zu einer Arbeitszeit am Tag. Eine Grenze gilt erst, wenn sie überschritten ist: Bei
     * genau 6 Stunden braucht ein Erwachsener noch keine Pause.
     * <ul>
     *   <li>Erwachsene (§ 4 ArbZG): 30 Minuten bei mehr als 6 Stunden, 45 Minuten bei mehr als 9 Stunden.</li>
     *   <li>Minderjährige (§ 11 JArbSchG): 30 Minuten bei mehr als 4,5 Stunden, 60 Minuten bei mehr als 6
     *       Stunden.</li>
     * </ul>
     */
    public int mindestPauseMinuten(int arbeitsMinuten, boolean minderjaehrig) {
        if (minderjaehrig) {
            if (arbeitsMinuten > 6 * 60) {
                return 60;
            }
            if (arbeitsMinuten > 4 * 60 + 30) {
                return 30;
            }
            return 0;
        }
        if (arbeitsMinuten > 9 * 60) {
            return 45;
        }
        if (arbeitsMinuten > 6 * 60) {
            return 30;
        }
        return 0;
    }

    /** Summe der Pausen, die zählen: nur Pausen ab 15 Minuten (FA-M2-13). */
    public int anrechenbarePausenMinuten(List<Duration> pausen) {
        int summe = 0;
        for (Duration pause : pausen) {
            if (pause.toMinutes() >= KUERZESTE_PAUSE_MINUTEN) {
                summe = summe + (int) pause.toMinutes();
            }
        }
        return summe;
    }

    /** Wie viele Minuten Pflichtpause noch fehlen. Mehr Pause als nötig ergibt 0, nie einen negativen Wert. */
    public int fehlendePauseMinuten(int arbeitsMinuten, List<Duration> pausen, boolean minderjaehrig) {
        int fehlend = mindestPauseMinuten(arbeitsMinuten, minderjaehrig) - anrechenbarePausenMinuten(pausen);
        return Math.max(fehlend, 0);
    }

    /**
     * Pausenregel je Tag (FA-M2-13, FA-M2-14, Entscheidung Noah 27.11.2026): Die Arbeitszeit aller Blöcke
     * eines Tages zählt zusammen. Als Pause zählen erfasste Pausen und Lücken zwischen zwei Blöcken, jeweils
     * ab 15 Minuten. Die fehlende Zeit wird vom spätesten Block her abgezogen, nie mehr als dessen Arbeitszeit.
     *
     * @param bloecke Blöcke eines Tages ohne Überschneidung, sortiert nach Beginn
     * @return Abzug in Minuten je Block, in derselben Reihenfolge
     */
    public List<Integer> pflichtpausenAbzuege(List<Arbeitsblock> bloecke, boolean minderjaehrig) {
        // Arbeitszeit und Pausen aller Blöcke zusammenzählen, die Lücke zum vorigen Block ist auch eine Pause.
        int arbeitsMinuten = 0;
        List<Duration> pausen = new ArrayList<>();
        for (int i = 0; i < bloecke.size(); i++) {
            arbeitsMinuten = arbeitsMinuten + bloecke.get(i).arbeitsMinuten();
            pausen.addAll(bloecke.get(i).pausen());
            if (i > 0) {
                pausen.add(Duration.between(bloecke.get(i - 1).ende(), bloecke.get(i).beginn()));
            }
        }
        int offen = fehlendePauseMinuten(arbeitsMinuten, pausen, minderjaehrig);
        // Von hinten nach vorne abziehen: Reicht der späteste Block nicht, trägt der Block davor den Rest.
        Integer[] abzuege = new Integer[bloecke.size()];
        for (int i = bloecke.size() - 1; i >= 0; i--) {
            abzuege[i] = Math.min(offen, bloecke.get(i).arbeitsMinuten());
            offen = offen - abzuege[i];
        }
        return Arrays.asList(abzuege);
    }

    /** Höchstarbeitszeit am Tag: Erwachsene 10 h (§ 3 ArbZG), Minderjährige 8 h (§ 8 JArbSchG). */
    public int tagesHoechstMinuten(boolean minderjaehrig) {
        if (minderjaehrig) {
            return 8 * 60;
        }
        return 10 * 60;
    }

    /** Liegt die Arbeitszeit über der Tagesgrenze? Genau die Grenze ist noch erlaubt. */
    public boolean hoechstarbeitszeitUeberschritten(int arbeitsMinuten, boolean minderjaehrig) {
        return arbeitsMinuten > tagesHoechstMinuten(minderjaehrig);
    }

    /** Laufender Eintrag: Warnung ab 30 Minuten vor Erreichen der Tagesgrenze (FA-M2-15). */
    public boolean vorwarnungTag(int arbeitsMinuten, boolean minderjaehrig) {
        return arbeitsMinuten >= tagesHoechstMinuten(minderjaehrig) - VORWARNUNG_MINUTEN;
    }

    /** Nur Minderjährige haben eine Wochengrenze: mehr als 40 h (§ 8 JArbSchG). */
    public boolean wochenhoechstarbeitszeitUeberschritten(int wochenMinuten, boolean minderjaehrig) {
        return minderjaehrig && wochenMinuten > WOCHEN_HOECHST_MINUTEN_MINDERJAEHRIGE;
    }

    /** Genau an der Wochengrenze der Minderjährigen. */
    public boolean wochenhoechstarbeitszeitErreicht(int wochenMinuten, boolean minderjaehrig) {
        return minderjaehrig && wochenMinuten == WOCHEN_HOECHST_MINUTEN_MINDERJAEHRIGE;
    }

    /** Laufender Eintrag: Warnung ab 30 Minuten vor Erreichen der Wochengrenze für Minderjährige (FA-M2-15). */
    public boolean vorwarnungWoche(int wochenMinuten, boolean minderjaehrig) {
        return minderjaehrig && wochenMinuten >= WOCHEN_HOECHST_MINUTEN_MINDERJAEHRIGE - VORWARNUNG_MINUTEN;
    }
}
