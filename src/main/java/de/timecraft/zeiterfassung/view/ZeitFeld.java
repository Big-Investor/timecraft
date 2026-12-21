package de.timecraft.zeiterfassung.view;

import java.util.Locale;

import com.vaadin.flow.component.timepicker.TimePicker;

/**
 * Uhrzeitfeld im deutschen Format, das unlesbare Eingaben erkennt (sonst gälte das Feld als leer).
 *
 * @author Noah Cipa
 */
class ZeitFeld extends TimePicker {

    ZeitFeld(String beschriftung) {
        super(beschriftung);
        setLocale(Locale.GERMANY);
        setManualValidation(true);
    }

    /** Steht im Feld ein Text, der keine Uhrzeit ist, z. B. "abc"? */
    boolean unlesbar() {
        return isInputUnparsable();
    }
}
