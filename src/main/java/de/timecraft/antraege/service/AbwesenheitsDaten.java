package de.timecraft.antraege.service;

import de.timecraft.antraege.model.Urlaubsart;
import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import java.time.LocalDate;

/**
 * Eingaben aus dem Formular für Urlaub, Krankheit oder sonstige Abwesenheit.
 * <p>
 * Die View sammelt die Werte nur ein, ohne sie zu prüfen. Ob sie vollständig und gültig sind, prüft der
 * {@link AntragRegelnService}. Die {@code urlaubsart} gehört nur zum Urlaub und bleibt sonst leer.
 *
 * @author Alper Sayar
 */
public record AbwesenheitsDaten(AbwesenheitsArt art, Urlaubsart urlaubsart, LocalDate von, LocalDate bis,
        String begruendung) {
}
