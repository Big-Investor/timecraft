package de.timecraft.antraege.service;

/**
 * Urlaubstage eines geplanten Urlaubs und der danach verbleibende Resturlaub im Jahr des Beginns.
 * <p>
 * Das Formular zeigt das schon während der Eingabe an, damit die Person sieht, ob ihr Urlaub reicht.
 * {@code resturlaubDanach} ist null, wenn der Urlaub nicht gegen den Anspruch zählt (unbezahlter Urlaub).
 *
 * @author Alper Sayar
 */
public record Urlaubsvorschau(int urlaubstage, Integer resturlaubDanach) {
}
