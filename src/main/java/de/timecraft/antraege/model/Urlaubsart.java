package de.timecraft.antraege.model;

/**
 * Art eines Urlaubs (Entscheidung Alper Sayar). Erholungs- und Sonderurlaub zählen gegen
 * den Urlaubsanspruch; unbezahlter Urlaub nicht, er wird als Sondergenehmigung gekennzeichnet.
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
