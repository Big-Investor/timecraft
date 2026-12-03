package de.timecraft.benutzer.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Testet den Urlaubsanspruch im Mitarbeiterformular (QA-M1-07) mit Äquivalenzklassen.
 *
 * @author Leon-Selim Kannenberg
 */
class MitarbeiterPruefungTest {

    @Test
    void urlaubsanspruch() {
        // Gültig: 20 bis 365 Tage
        assertNull(meldungFuerUrlaub(20));
        assertNull(meldungFuerUrlaub(365));

        // Ungültig: weniger als 20 Tage
        assertEquals("Der Urlaubsanspruch muss mindestens 20 Tage betragen (gesetzlicher Mindesturlaub).",
                meldungFuerUrlaub(19));

        // Ungültig: mehr als 365 Tage
        assertEquals("Der Urlaubsanspruch darf höchstens 365 Tage betragen.", meldungFuerUrlaub(366));
    }

    /** Prüft den Urlaubsanspruch und gibt die Fehlermeldung zurück (null = kein Fehler). */
    private String meldungFuerUrlaub(int tage) {
        MitarbeiterDaten daten = new MitarbeiterDaten();
        daten.setUrlaubsanspruch(tage);
        Map<String, String> fehler = new HashMap<>();
        MitarbeiterPruefung.urlaubPruefen(daten, fehler);
        return fehler.get(MitarbeiterDaten.URLAUBSANSPRUCH);
    }
}
