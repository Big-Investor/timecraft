package de.timecraft.material.service;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.MitarbeiterInfo;
import org.springframework.stereotype.Component;

/**
 * Namen zu Mitarbeiter-IDs ueber die api von M1.
 *
 * @author Tharsan Arumuganathar
 */
@Component
class Personennamen {

    private final MitarbeiterAuskunft mitarbeiterAuskunft;

    /**
     * @param mitarbeiterAuskunft Mitarbeiterdaten aus M1
     */
    Personennamen(MitarbeiterAuskunft mitarbeiterAuskunft) {
        this.mitarbeiterAuskunft = mitarbeiterAuskunft;
    }

    /**
     * @param mitarbeiterId Person, darf leer sein
     * @return Vor- und Nachname, leer ohne ID, sonst {@code "Mitarbeiter <id>"}
     */
    String name(Long mitarbeiterId) {
        if (mitarbeiterId == null) {
            return "";
        }
        return mitarbeiterAuskunft.finde(mitarbeiterId).map(MitarbeiterInfo::name)
                .orElse("Mitarbeiter " + mitarbeiterId);
    }
}
