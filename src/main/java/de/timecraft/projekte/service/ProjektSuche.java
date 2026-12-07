package de.timecraft.projekte.service;

import de.timecraft.geruest.common.NichtGefundenException;
import de.timecraft.projekte.model.Projekt;
import de.timecraft.projekte.repository.ProjektRepository;

/**
 * Holt ein Projekt aus der Datenbank. ProjektService und TeamService brauchen genau das und teilen sich
 * deshalb diese eine Stelle.
 *
 * @author Tim Stukenbröker
 */
final class ProjektSuche {

    private ProjektSuche() {
    }

    /** Gibt es die ID nicht, kommt eine verständliche Meldung. */
    static Projekt lade(ProjektRepository repository, long projektId) {
        return repository.findById(projektId)
                .orElseThrow(() -> new NichtGefundenException("Das Projekt wurde nicht gefunden."));
    }
}
