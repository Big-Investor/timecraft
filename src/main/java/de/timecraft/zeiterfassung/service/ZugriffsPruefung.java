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
 * liest zusätzlich die Daten der Mitarbeiter ihrer verantworteten Projekte (aktiv und archiviert),
 * die Geschäftsführung die Daten aller Personen außer den Admins (auch der Projektleitungen,
 * Entscheidung Noah 08.12.2026).
 * Ändern darf jeder nur seine eigenen Zeiteinträge, dafür gibt es keine Ausnahme. Admins führen keine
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

    /** Ohne Anmeldung darf niemand etwas. Eine Rolle null bedeutet: Es ist niemand angemeldet. */
    public static void pruefeAngemeldet(Rolle rolle) {
        if (rolle == null) {
            throw new NichtAngemeldetException("Bitte melden Sie sich an.");
        }
    }

    /** Zeiten und Zeitkonten gibt es für alle Rollen außer Admin. */
    public void pruefeZeiterfassung(Rolle rolle) {
        pruefeAngemeldet(rolle);
        if (rolle == Rolle.ADMIN) {
            throw new ZugriffVerweigertException(
                    "Admins führen keine Zeiten und kein Zeitkonto.");
        }
    }

    /**
     * Wirft eine Ausnahme mit deutscher Meldung, wenn die angemeldete Person die Zeiten dieses Mitarbeiters nicht
     * lesen darf.
     */
    public void pruefeLesen(long angemeldeteId, Rolle rolle, long mitarbeiterId) {
        pruefeZeiterfassung(rolle);
        if (!darfLesen(angemeldeteId, rolle, mitarbeiterId)) {
            throw new ZugriffVerweigertException("Sie dürfen die Zeiten dieser Person nicht ansehen.");
        }
    }

    /** Die eigenen Daten darf jeder lesen, fremde nur nach {@link #projektMitarbeiter}. */
    private boolean darfLesen(long angemeldeteId, Rolle rolle, long mitarbeiterId) {
        return angemeldeteId == mitarbeiterId
                || projektMitarbeiter(angemeldeteId, rolle).contains(mitarbeiterId);
    }

    /**
     * Personen, die die Leitungsrolle zusätzlich lesen darf: Projektleitung die Mitarbeiter ihrer verantworteten
     * Projekte, Geschäftsführung alle Personen außer Admins (auch ehemalige). Leer ohne Leitungsrolle.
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
