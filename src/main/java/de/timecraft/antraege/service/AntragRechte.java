package de.timecraft.antraege.service;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.NichtAngemeldetException;
import de.timecraft.geruest.common.ZugriffVerweigertException;

/**
 * Rollenprüfungen der M5-Services (QA-A-01). Rolle null heißt: niemand angemeldet.
 *
 * @author Alper Sayar
 */
final class AntragRechte {

    private AntragRechte() {
    }

    /** Anträge stellen und eigene ansehen dürfen alle Rollen außer Admin. */
    static void pruefeAntragsteller(Rolle rolle) {
        pruefeAngemeldet(rolle);
        if (rolle == Rolle.ADMIN) {
            throw new ZugriffVerweigertException("Administratoren haben in der Antragsverwaltung keine Aufgaben.");
        }
    }

    /** Anträge prüfen und entscheiden dürfen nur Projektleitung und Geschäftsführung. */
    static void pruefeProjektleitung(Rolle rolle) {
        pruefeAngemeldet(rolle);
        if (!rolle.istLeitung()) {
            throw new ZugriffVerweigertException("Nur Projektleitung und Geschäftsführung dürfen Anträge prüfen und entscheiden.");
        }
    }

    /** Ohne Rolle ist niemand angemeldet. */
    private static void pruefeAngemeldet(Rolle rolle) {
        if (rolle == null) {
            throw new NichtAngemeldetException("Bitte melden Sie sich an.");
        }
    }
}
