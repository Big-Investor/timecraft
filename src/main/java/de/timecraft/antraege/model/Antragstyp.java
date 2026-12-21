package de.timecraft.antraege.model;

/**
 * Antragstyp aus Sicht der Person (FA-M5-01). In der Datenbank steht der Typ als Diskriminator
 * (ZEITKORREKTUR, ABWESENHEIT, STORNO); Urlaub, Krankheit und sonstige Abwesenheit unterscheidet
 * abwesenheitsantrag.art. Eine Änderung ist ein Antrag dieser Typen mit Bezugsantrag.
 * MATERIALANPASSUNG stellt M4 bereit (Schnittstelle MaterialantragPruefung); {@link #von} liefert dafür null.
 *
 * @author Alper Sayar
 */
public enum Antragstyp {
    ZEITKORREKTUR("Zeitkorrektur"),
    URLAUB("Urlaub"),
    KRANKHEIT("Krankheit"),
    SONSTIGE_ABWESENHEIT("Sonstige Abwesenheit"),
    STORNO("Storno"),
    /** Mehrbedarf aus M4: nur zum Anzeigen und Filtern in "Anträge prüfen", nicht im Formular wählbar. */
    MATERIALANPASSUNG("Materialanpassung");

    private final String bezeichnung;

    Antragstyp(String bezeichnung) {
        this.bezeichnung = bezeichnung;
    }

    /** Text für die Oberfläche. */
    public String bezeichnung() {
        return bezeichnung;
    }

    /** Typ eines M5-Antrags; null für Anträge anderer Module (Materialanpassung kommt über die api von M4). */
    public static Antragstyp von(Antrag antrag) {
        if (antrag instanceof Zeitkorrekturantrag) {
            return ZEITKORREKTUR;
        }
        if (antrag instanceof Stornoantrag) {
            return STORNO;
        }
        if (antrag instanceof Abwesenheitsantrag abwesenheit) {
            return switch (abwesenheit.getArt()) {
                case URLAUB -> URLAUB;
                case KRANKHEIT -> KRANKHEIT;
                case SONSTIGE -> SONSTIGE_ABWESENHEIT;
            };
        }
        return null;
    }
}
