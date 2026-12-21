
// Schnittstellenvertrag des Teams (bestätigt am 04.11.2026) – nur nach Absprache ändern, Besitzer ist Modul M1.

package de.timecraft.benutzer.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Keine Rechteprüfung hier: Die aufrufende Service-Schicht prüft die Rechte.
 * @author Leon-Selim Kannenberg */

public interface MitarbeiterAuskunft {
    /** Angemeldete Person (aus der Sitzung). Wirft eine Fachausnahme, wenn niemand angemeldet ist. */
    MitarbeiterInfo angemeldetePerson();
    /** Auch deaktivierte Mitarbeiter. */
    Optional<MitarbeiterInfo> finde(long mitarbeiterId);
    /** Nur aktive Mitarbeiter, deaktivierte fehlen. */
    List<MitarbeiterInfo> aktive();
    /** Inklusive ehemaliger Mitarbeiter. */
    List<MitarbeiterInfo> alle();
    /** Urlaubsanspruch und Übertrag für ein Jahr. Leer, wenn für das Jahr nichts hinterlegt ist. */
    Optional<UrlaubsDaten> urlaubsdaten(long mitarbeiterId, int jahr);
    /** Vertraulich (nur Projektleitung/Admin dürfen es sehen) – für M4. */
    Optional<BigDecimal> stundensatz(long mitarbeiterId);
}
