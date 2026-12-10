package de.timecraft.projekte;

import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;

/**
 * Beispieldaten, die mehrere Tests von M3 gleich brauchen. Alle Personen sind frei erfunden.
 *
 * @author Tim Stukenbröker
 */
public final class Testdaten {

    private Testdaten() {
    }

    /** Eine aktive Person ohne Arbeitszeitmodell; die Personalnummer ist "P" plus ID. */
    public static MitarbeiterInfo person(long id, String vorname, String nachname, Rolle rolle) {
        return new MitarbeiterInfo(id, "P" + id, vorname, nachname, rolle, true, null, null, null, null, null, 0);
    }
}
