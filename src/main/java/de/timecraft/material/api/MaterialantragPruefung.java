package de.timecraft.material.api;

import de.timecraft.benutzer.api.Rolle;
import java.util.List;

/**
 * Materialanpassungsantraege (Mehrbedarf) fuer die gemeinsame Seite "Anträge prüfen" von M5.
 * Die Fachregeln bleiben in M4: Entscheiden darf die verantwortliche Projektleitung des Projekts
 * oder die Geschaeftsfuehrung; die Freigabe erhoeht die Soll-Menge und protokolliert sie.
 * Anders als die uebrigen Schnittstellen prueft diese die Rechte selbst (Regeln von M4), deshalb
 * werden Person und Rolle uebergeben.
 *
 * @author Alper Sayar
 */
public interface MaterialantragPruefung {

    /**
     * Alle Materialantraege (jeder Status) der Projekte, fuer die die Person entscheiden darf:
     * die verantworteten Projekte der Projektleitung, bei der Geschaeftsfuehrung alle.
     */
    List<MaterialantragInfo> antraegeZurPruefung(long mitarbeiterId, Rolle rolle);

    /** Genehmigt einen offenen Antrag und erhoeht die Soll-Menge (eine Transaktion). */
    void freigeben(long mitarbeiterId, Rolle rolle, long antragId);

    /** Lehnt einen offenen Antrag ab; der Kommentar ist Pflicht, Mengen bleiben unveraendert. */
    void ablehnen(long mitarbeiterId, Rolle rolle, long antragId, String kommentar);
}
