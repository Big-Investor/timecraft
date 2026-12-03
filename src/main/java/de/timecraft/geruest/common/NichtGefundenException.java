package de.timecraft.geruest.common;

/**
 * Ein gesuchter Datensatz existiert nicht.
 *
 * @author Tim Stukenbröker
 */
public class NichtGefundenException extends RuntimeException {

    public NichtGefundenException(String meldung) {
        super(meldung);
    }
}
