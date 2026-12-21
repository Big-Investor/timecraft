package de.timecraft.zeiterfassung.model;

/**
 * Der Status einer Person auf der Startseite und in der Anwesenheit (FA-M2-05, FA-M2-22).
 * <p>
 * Er wird nicht gespeichert, sondern bei jedem Aufruf aus Zeiteintrag, Pause und Abwesenheit bestimmt (siehe
 * ZeiteintragService.statusVon).
 *
 * @author Noah Cipa
 */
public enum StempelStatus {
    EINGESTEMPELT,
    NICHT_EINGESTEMPELT,
    IN_PAUSE,
    ABWESEND
}
