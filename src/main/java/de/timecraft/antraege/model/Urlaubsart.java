package de.timecraft.antraege.model;

/**
 * Art eines Urlaubs (Entscheidung Alper Sayar).
 * <p>
 * Erholungs- und Sonderurlaub zählen gegen den Urlaubsanspruch und werden beim Beantragen gegen den
 * Resturlaub geprüft. Unbezahlter Urlaub zählt nicht gegen den Anspruch; er gilt als Sondergenehmigung,
 * die die Prüfansicht deutlich kennzeichnet.
 *
 * @author Alper Sayar
 */
public enum Urlaubsart {
    ERHOLUNGSURLAUB("Erholungsurlaub"),
    SONDERURLAUB("Sonderurlaub"),
    UNBEZAHLTER_URLAUB("Unbezahlter Urlaub");

    private final String bezeichnung;

    Urlaubsart(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    /** Text für die Oberfläche. */
    public String bezeichnung() {
        return bezeichnung;
    }
}
