package de.timecraft.zeiterfassung.model;

/**
 * Das Urlaubskonto eines Jahres (FA-M2-K5). Es wird nicht gespeichert, sondern bei jedem Aufruf berechnet.
 *
 * @param jahr           das Kalenderjahr
 * @param anspruchTage   Jahresanspruch aus M1, null ohne Urlaubsdaten
 * @param uebertragTage  Übertrag aus dem Vorjahr aus M1, null ohne Urlaubsdaten
 * @param genommenTage   alle genehmigten Urlaubstage des Jahres, auch künftige
 * @param resturlaubTage Anspruch plus Übertrag minus genommen, null ohne Urlaubsdaten
 *
 * @author Noah Cipa
 */
public record Urlaubskonto(int jahr, Integer anspruchTage, Integer uebertragTage, int genommenTage,
        Integer resturlaubTage) {
}
