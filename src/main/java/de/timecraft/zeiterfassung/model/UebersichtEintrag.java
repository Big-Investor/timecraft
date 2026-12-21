package de.timecraft.zeiterfassung.model;

import java.time.Duration;

/**
 * Ein Zeiteintrag in "Meine Zeiten" mit den berechneten Werten (FA-M2-08).
 *
 * @param eintrag              der gespeicherte Zeiteintrag
 * @param projektName          null ohne Projekt oder wenn M3 das Projekt nicht kennt
 * @param pausen               Summe der Pausen
 * @param netto                Netto-Arbeitszeit nach Abzug der Pausen und der fehlenden Pflichtpause
 * @param fehlendePauseMinuten Abzug für fehlende Pflichtpause, 0 bei einem laufenden Eintrag
 *
 * @author Noah Cipa
 */
public record UebersichtEintrag(Zeiteintrag eintrag, String projektName, Duration pausen, Duration netto,
        int fehlendePauseMinuten) {
}
