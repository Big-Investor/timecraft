// Schnittstellenvertrag des Teams (bestätigt am 04.11.2026) – nur nach Absprache ändern, Besitzer ist Modul M1.
package de.timecraft.benutzer.api;

/** @author Leon-Selim Kannenberg */
public enum Rolle {
    // Mitarbeiter, Projektleitung und Admin (Verwaltung). Jedes Konto hat genau eine Rolle.
    MITARBEITER, PROJEKTLEITUNG, ADMIN,
    /** Geschäftsführung, der Projektleitung übergeordnet. Kurzname, weil die Spalte rolle VARCHAR(15) ist. */
    GF;

    /** Projektleitung oder Geschäftsführung: Rollen mit Leitungsrechten. */
    public boolean istLeitung() {
        return this == PROJEKTLEITUNG || this == GF;
    }
}
