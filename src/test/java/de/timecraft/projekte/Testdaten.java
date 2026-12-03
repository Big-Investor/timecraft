package de.timecraft.projekte;

import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.projekte.model.Projekt;
import de.timecraft.projekte.model.ProjektStatus;
import de.timecraft.projekte.model.Projektzuordnung;
import de.timecraft.projekte.repository.ProjektRepository;
import de.timecraft.projekte.repository.ProjektzuordnungRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Kleine Bausteine für Beispieldaten, die mehrere Datenbanktests von M3 gleich brauchen.
 * Alle Personen und Projekte sind frei erfunden.
 *
 * @author Tim Stukenbröker
 */
public final class Testdaten {

    private Testdaten() {
    }

    /** Eine Person ohne Arbeitszeitmodell; die Personalnummer ist "P" plus ID. */
    public static MitarbeiterInfo person(long id, String vorname, String nachname, Rolle rolle, boolean aktiv) {
        return new MitarbeiterInfo(id, "P" + id, vorname, nachname, rolle, aktiv, null, null, null, null, null, 0);
    }

    /** Wie {@link #person(long, String, String, Rolle, boolean)}, aber immer aktiv. */
    public static MitarbeiterInfo person(long id, String vorname, String nachname, Rolle rolle) {
        return person(id, vorname, nachname, rolle, true);
    }

    /** Speichert ein Projekt für das ganze Jahr 2026 ohne Beschreibung und gibt die vergebene ID zurück. */
    public static long speichereProjekt(ProjektRepository repository, String name, long projektleitungId,
            ProjektStatus status) {
        Projekt projekt = new Projekt(projektleitungId, name, null, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
        projekt.setStatus(status);
        return repository.save(projekt).getProjektId();
    }

    /** Ordnet einen Mitarbeiter einem Projekt zu, mit festem Zeitpunkt (1.1.2026, 08:00). */
    public static void ordneZu(ProjektzuordnungRepository repository, long mitarbeiterId, long projektId) {
        repository.save(new Projektzuordnung(mitarbeiterId, projektId, LocalDateTime.of(2026, 1, 1, 8, 0)));
    }
}
