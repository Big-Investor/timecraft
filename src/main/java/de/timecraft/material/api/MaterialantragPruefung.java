package de.timecraft.material.api;

import de.timecraft.benutzer.api.Rolle;
import java.util.List;

/**
 * Materialanpassungsanträge (Mehrbedarf) für die gemeinsame Seite „Anträge prüfen“ von M5.
 * <p>
 * Die Schnittstelle gibt es, damit die Projektleitung alle Anträge an einer Stelle entscheiden kann,
 * ohne dass M5 auf Service oder Tabellen von M4 zugreift. Die Fachregeln bleiben in M4: Entscheiden darf
 * die verantwortliche Projektleitung des Projekts (Geschäftsführung nicht); die Freigabe erhöht die
 * Soll-Menge und protokolliert sie.
 * <p>
 * Anders als die übrigen Schnittstellen prüft diese die Rechte selbst (Regeln von M4), deshalb werden
 * Person und Rolle übergeben.
 *
 * @author Alper Sayar
 */
public interface MaterialantragPruefung {

    /**
     * Alle Materialanträge (jeder Status) der Projekte, für die die Person entscheiden darf:
     * die verantworteten Projekte der Projektleitung; für die Geschäftsführung leer.
     */
    List<MaterialantragInfo> antraegeZurPruefung(long mitarbeiterId, Rolle rolle);

    /** Genehmigt einen offenen Antrag und erhöht die Soll-Menge (eine Transaktion). */
    void freigeben(long mitarbeiterId, Rolle rolle, long antragId);

    /** Lehnt einen offenen Antrag ab; der Kommentar ist Pflicht, Mengen bleiben unverändert. */
    void ablehnen(long mitarbeiterId, Rolle rolle, long antragId, String kommentar);
}
