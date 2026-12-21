package de.timecraft.benutzer.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Testet Urlaubsanspruch und Wochenstunden im Mitarbeiterformular (QA-M1-07) mit Äquivalenzklassen.
 * Die Prüfung schreibt Fehler in die Map {@code fehler}. Kein Eintrag heißt: Eingabe ist gültig.
 *
 * @author Leon-Selim Kannenberg
 */
class MitarbeiterPruefungTest {

    private final MitarbeiterDaten daten = new MitarbeiterDaten();
    private final Map<String, String> fehler = new HashMap<>();

    /** Äquivalenzklassen: 20–365 Tage gültig, unter 20 und über 365 ungültig, Grenzwerte geprüft. */
    @Test
    void urlaubsanspruch() {
        // Gültig: untere Grenze 20 Tage
        daten.setUrlaubsanspruch(20);
        MitarbeiterPruefung.urlaubPruefen(daten, fehler);
        assertNull(fehler.get(MitarbeiterDaten.URLAUBSANSPRUCH));

        // Gültig: obere Grenze 365 Tage
        daten.setUrlaubsanspruch(365);
        MitarbeiterPruefung.urlaubPruefen(daten, fehler);
        assertNull(fehler.get(MitarbeiterDaten.URLAUBSANSPRUCH));

        // Ungültig: weniger als 20 Tage
        daten.setUrlaubsanspruch(19);
        MitarbeiterPruefung.urlaubPruefen(daten, fehler);
        assertEquals("Der Urlaubsanspruch muss mindestens 20 Tage betragen (gesetzlicher Mindesturlaub).",
                fehler.get(MitarbeiterDaten.URLAUBSANSPRUCH));

        // Ungültig: mehr als 365 Tage
        daten.setUrlaubsanspruch(366);
        MitarbeiterPruefung.urlaubPruefen(daten, fehler);
        assertEquals("Der Urlaubsanspruch darf höchstens 365 Tage betragen.",
                fehler.get(MitarbeiterDaten.URLAUBSANSPRUCH));
    }

    /** Äquivalenzklassen: über 0 bis 60 Stunden gültig, 0 und über 60 ungültig, Grenzwerte geprüft. */
    @Test
    void wochenstunden() {
        // Gültig: wenige Stunden (1 Stunde)
        daten.setWochenstunden(new BigDecimal("1"));
        MitarbeiterPruefung.arbeitszeitPruefen(daten, fehler);
        assertNull(fehler.get(MitarbeiterDaten.WOCHENSTUNDEN));

        // Gültig: obere Grenze 60 Stunden
        daten.setWochenstunden(new BigDecimal("60"));
        MitarbeiterPruefung.arbeitszeitPruefen(daten, fehler);
        assertNull(fehler.get(MitarbeiterDaten.WOCHENSTUNDEN));

        // Ungültig: 0 Stunden
        daten.setWochenstunden(new BigDecimal("0"));
        MitarbeiterPruefung.arbeitszeitPruefen(daten, fehler);
        assertEquals("Die Wochenstunden müssen größer als 0 und höchstens 60 sein.",
                fehler.get(MitarbeiterDaten.WOCHENSTUNDEN));

        // Ungültig: mehr als 60 Stunden
        daten.setWochenstunden(new BigDecimal("61"));
        MitarbeiterPruefung.arbeitszeitPruefen(daten, fehler);
        assertEquals("Die Wochenstunden müssen größer als 0 und höchstens 60 sein.",
                fehler.get(MitarbeiterDaten.WOCHENSTUNDEN));
    }
}
