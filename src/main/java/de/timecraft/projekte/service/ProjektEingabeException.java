package de.timecraft.projekte.service;

import de.timecraft.geruest.common.FachlicheException;

/**
 * Eine ungültige Eingabe beim Anlegen oder Ändern eines Projekts. Sie nennt zusätzlich zur Meldung das
 * betroffene Feld, damit das Formular die Meldung dort anzeigen kann (FA-M3-11).
 *
 * @author Tim Stukenbröker
 */
public class ProjektEingabeException extends FachlicheException {

    public enum Feld { NAME, STARTDATUM, ZIELDATUM, PROJEKTLEITUNG }

    private final Feld feld;

    public ProjektEingabeException(Feld feld, String meldung) {
        super(meldung);
        this.feld = feld;
    }

    public Feld feld() {
        return feld;
    }
}
