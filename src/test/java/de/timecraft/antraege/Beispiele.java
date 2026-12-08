package de.timecraft.antraege;

import de.timecraft.antraege.model.Abwesenheitsantrag;
import de.timecraft.antraege.model.Urlaubsart;
import de.timecraft.zeiterfassung.api.AbwesenheitsArt;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Testdaten fuer M5. Die feste Uhr steht auf Freitag, 27.11.2026, 09:00 Uhr in Berlin.
 *
 * @author Alper Sayar
 */
public final class Beispiele {

    public static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    public static final Clock FESTE_UHR = Clock.fixed(Instant.parse("2026-11-27T08:00:00Z"), BERLIN);

    private Beispiele() {
    }

    public static Abwesenheitsantrag urlaub(long mitarbeiterId, Urlaubsart urlaubsart, LocalDate von, LocalDate bis) {
        Abwesenheitsantrag antrag = new Abwesenheitsantrag();
        antrag.setAntragstellerId(mitarbeiterId);
        antrag.setEingereichtAm(FESTE_UHR.instant());
        antrag.setArt(AbwesenheitsArt.URLAUB);
        antrag.setUrlaubsart(urlaubsart);
        antrag.setVon(von);
        antrag.setBis(bis);
        return antrag;
    }
}
