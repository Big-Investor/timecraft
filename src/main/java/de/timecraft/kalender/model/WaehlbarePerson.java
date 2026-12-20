package de.timecraft.kalender.model;

/**
 * Eine Person in der Auswahl „Person waehlen“ (FA-M6-07). Nur ID und Name, damit die Oberflaeche
 * keine weiteren Personendaten (Saldo, Geburtsdatum …) bekommt (QA-M6-04).
 *
 * @author Bennet Antonio Brinkmeier
 */
public record WaehlbarePerson(long mitarbeiterId, String name) { }
