package de.timecraft.zeiterfassung.model;

import java.time.LocalDate;

import de.timecraft.zeiterfassung.api.AbwesenheitsArt;

/**
 * Ein Arbeitstag mit genehmigter Abwesenheit. Damit markiert "Meine Zeiten" den Tag (FA-M2-08).
 *
 * @param datum der Arbeitstag
 * @param art   null, wenn die angemeldete Person die Art nicht sehen darf
 *
 * @author Noah Cipa
 */
public record AbwesenheitsTag(LocalDate datum, AbwesenheitsArt art) {
}
