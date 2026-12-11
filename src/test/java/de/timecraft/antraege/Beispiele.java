package de.timecraft.antraege;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.MitarbeiterInfo;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.benutzer.api.UrlaubsDaten;
import de.timecraft.zeiterfassung.api.AbwesenheitsUebernahme;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;

/**
 * Testdaten fuer M5: feste Uhr (Freitag, 27.11.2026, 09:00 Uhr in Berlin) und die Personen, die die
 * Mocks fuer M1 und M2 liefern. Jonas (Mitarbeiter) hat Lena (Projektleitung) als Vorgesetzte.
 *
 * @author Alper Sayar
 */
public final class Beispiele {

    public static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    public static final Clock FESTE_UHR = Clock.fixed(Instant.parse("2026-11-27T08:00:00Z"), BERLIN);

    public static final long JONAS = 1;
    public static final long LENA = 2;
    public static final long ADMIN = 3;
    public static final long PETER = 7;

    private Beispiele() {
    }

    /**
     * Stellt die Mocks von M1 und M2 auf: Jonas mit Vorgesetzter Lena und dem angegebenen Urlaubsanspruch,
     * Urlaubstage = Montag bis Freitag im Zeitraum, keine bestehenden Abwesenheiten.
     */
    public static void auskuenfte(MitarbeiterAuskunft mitarbeiter, AbwesenheitsUebernahme abwesenheiten,
            int urlaubsanspruch) {
        when(mitarbeiter.finde(JONAS)).thenReturn(Optional.of(person(JONAS, "Jonas", "Becker", Rolle.MITARBEITER, LENA)));
        when(mitarbeiter.finde(LENA)).thenReturn(Optional.of(person(LENA, "Lena", "Schröder", Rolle.PROJEKTLEITUNG, null)));
        when(mitarbeiter.urlaubsdaten(anyLong(), anyInt()))
                .thenAnswer(aufruf -> Optional.of(new UrlaubsDaten(aufruf.getArgument(1), urlaubsanspruch, 0)));
        when(abwesenheiten.urlaubstage(anyLong(), any(), any()))
                .thenAnswer(aufruf -> arbeitstage(aufruf.getArgument(1), aufruf.getArgument(2)));
    }

    private static MitarbeiterInfo person(long id, String vorname, String nachname, Rolle rolle, Long vorgesetzterId) {
        return new MitarbeiterInfo(id, "P-" + id, vorname, nachname, rolle, true, vorgesetzterId,
                LocalDate.of(1990, 1, 1), new BigDecimal("40"),
                Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                LocalDate.of(2026, 1, 1), 0);
    }

    /** Montag bis Freitag im Zeitraum, ohne Feiertage. */
    private static int arbeitstage(LocalDate von, LocalDate bis) {
        int tage = 0;
        for (LocalDate tag = von; !tag.isAfter(bis); tag = tag.plusDays(1)) {
            if (tag.getDayOfWeek().getValue() <= 5) {
                tage++;
            }
        }
        return tage;
    }
}
