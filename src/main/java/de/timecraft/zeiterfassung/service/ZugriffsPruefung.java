package de.timecraft.zeiterfassung.service;

import java.util.LinkedHashSet;
import java.util.Set;

import org.springframework.stereotype.Component;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.NichtAngemeldetException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.projekte.api.ProjektAuskunft;
import de.timecraft.projekte.api.ProjektInfo;

/**
 * Rechte in M2 (FA-M2-10, FA-M2-17, QA-A-01): Jeder liest seine eigenen Daten. Die Projektleitung
 * liest zusaetzlich die Daten der Mitarbeiter ihrer verantworteten Projekte (aktiv und archiviert),
 * die Geschaeftsfuehrung die Daten aller Personen ausser den Admins (auch der Projektleitungen,
 * Entscheidung Noah 08.12.2026).
 * Aendern darf jeder nur seine eigenen Zeiteintraege, dafuer gibt es keine Ausnahme. Admins fuehren keine
 * Zeiten und kein Zeitkonto (Anhang A, Entscheidung Noah 27.11.2026).
 *
 * @author Noah Cipa
 */
@Component
public class ZugriffsPruefung {

    private final ProjektAuskunft projektAuskunft;
    private final MitarbeiterAuskunft mitarbeiterAuskunft;

    public ZugriffsPruefung(ProjektAuskunft projektAuskunft, MitarbeiterAuskunft mitarbeiterAuskunft) {
        this.projektAuskunft = projektAuskunft;
        this.mitarbeiterAuskunft = mitarbeiterAuskunft;
    }

    public static void pruefeAngemeldet(Rolle rolle) {
        if (rolle == null) {
            throw new NichtAngemeldetException("Bitte melden Sie sich an.");
        }
    }

    /** Zeiten und Zeitkonten gibt es fuer alle Rollen ausser Admin. */
    public void pruefeZeiterfassung(Rolle rolle) {
        pruefeAngemeldet(rolle);
        if (rolle == Rolle.ADMIN) {
            throw new ZugriffVerweigertException(
                    "Admins führen keine Zeiten und kein Zeitkonto.");
        }
    }

    public void pruefeLesen(long angemeldeteId, Rolle rolle, long mitarbeiterId) {
        pruefeZeiterfassung(rolle);
        if (!darfLesen(angemeldeteId, rolle, mitarbeiterId)) {
            throw new ZugriffVerweigertException("Sie dürfen die Zeiten dieser Person nicht ansehen.");
        }
    }

    private boolean darfLesen(long angemeldeteId, Rolle rolle, long mitarbeiterId) {
        return angemeldeteId == mitarbeiterId
                || projektMitarbeiter(angemeldeteId, rolle).contains(mitarbeiterId);
    }

    /**
     * Personen, die die Leitungsrolle zusaetzlich lesen darf: Projektleitung die Mitarbeiter ihrer verantworteten
     * Projekte, Geschaeftsfuehrung alle Personen ausser Admins (auch ehemalige). Leer ohne Leitungsrolle.
     */
    Set<Long> projektMitarbeiter(long angemeldeteId, Rolle rolle) {
        Set<Long> mitarbeiterIds = new LinkedHashSet<>();
        if (rolle == null || !rolle.istLeitung()) {
            return mitarbeiterIds;
        }
        if (rolle == Rolle.GF) {
            for (MitarbeiterInfo person : mitarbeiterAuskunft.alle()) {
                if (person.rolle() != Rolle.ADMIN) {
                    mitarbeiterIds.add(person.mitarbeiterId());
                }
            }
            return mitarbeiterIds;
        }
        for (ProjektInfo projekt : projektAuskunft.verantworteteProjekte(angemeldeteId)) {
            mitarbeiterIds.addAll(projektAuskunft.zugeordneteMitarbeiter(projekt.projektId()));
        }
        return mitarbeiterIds;
    }
}
