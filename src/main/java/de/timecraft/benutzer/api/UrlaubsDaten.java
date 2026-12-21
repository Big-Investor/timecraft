
// Schnittstellenvertrag des Teams (bestätigt am 04.11.2026) – nur nach Absprache ändern, Besitzer ist Modul M1.
package de.timecraft.benutzer.api;

/** Urlaubsdaten eines Mitarbeiters für ein Jahr: Anspruch und Übertrag aus dem Vorjahr in Tagen.
 * @author Leon-Selim Kannenberg */

public record UrlaubsDaten(int jahr, int anspruchTage, int uebertragTage) { }
