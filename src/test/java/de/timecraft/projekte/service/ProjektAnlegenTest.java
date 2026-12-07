package de.timecraft.projekte.service;

import static de.timecraft.projekte.Testdaten.person;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import de.timecraft.benutzer.api.MitarbeiterAuskunft;
import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import de.timecraft.projekte.model.ProjektDaten;
import de.timecraft.projekte.repository.ProjektRepository;
import de.timecraft.projekte.service.ProjektEingabeException.Feld;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Äquivalenzklassentests für das Anlegen eines Projekts (FA-M3-01, FA-M3-10, FA-M3-11), ohne Datenbank.
 * <pre>
 * Eingabe        gültig                  ungültig                getestete Werte
 * Name (Länge)   1 bis 100 Zeichen       0 oder über 100         0, 1, 100, 101
 * Zieldatum      am oder nach dem Start  vor dem Start           -1, 0, +1 Tag
 * Rolle          ADMIN                   alle anderen Rollen     jede einmal
 * </pre>
 *
 * @author Tim Stukenbröker
 */
class ProjektAnlegenTest {

    private static final long PROJEKTLEITUNG_ID = 2L;
    private static final LocalDate START = LocalDate.of(2026, 1, 10);

    private final ProjektRepository repository = mock(ProjektRepository.class);
    private final MitarbeiterAuskunft mitarbeiterAuskunft = mock(MitarbeiterAuskunft.class);
    // Zuordnungen, Buchungen und Uhr braucht das Anlegen nicht.
    private final ProjektService service =
            new ProjektService(repository, null, new ProjektBerechtigung(), mitarbeiterAuskunft, null, null);

    @BeforeEach
    void dieProjektleitungGibtEs() {
        when(mitarbeiterAuskunft.finde(PROJEKTLEITUNG_ID)).thenReturn(
                Optional.of(person(PROJEKTLEITUNG_ID, "Paula", "Leitung", Rolle.PROJEKTLEITUNG)));
    }

    @ParameterizedTest
    @CsvSource({"0, false", "1, true", "100, true", "101, false"})
    void projektnameMussEinsBisHundertZeichenLangSein(int laenge, boolean gueltig) {
        pruefeAnlegen(new ProjektDaten("a".repeat(laenge), null, START, START, PROJEKTLEITUNG_ID), gueltig, Feld.NAME);
    }

    @ParameterizedTest
    @CsvSource({"-1, false", "0, true", "1, true"})
    void zieldatumDarfNichtVorDemStartdatumLiegen(int tageNachStart, boolean gueltig) {
        LocalDate ziel = START.plusDays(tageNachStart);

        pruefeAnlegen(new ProjektDaten("Website", null, START, ziel, PROJEKTLEITUNG_ID), gueltig, Feld.ZIELDATUM);
    }

    @ParameterizedTest
    @EnumSource(value = Rolle.class, names = "ADMIN", mode = EnumSource.Mode.EXCLUDE)
    void nurDerAdminDarfAnlegen(Rolle rolle) {
        ProjektDaten daten = new ProjektDaten("Website", null, START, START, PROJEKTLEITUNG_ID);

        assertThatThrownBy(() -> service.anlegen(rolle, daten)).isInstanceOf(ZugriffVerweigertException.class);
        verifyNoInteractions(repository);
    }

    /** Gültige Daten werden gespeichert, ungültige mit Meldung am Feld abgelehnt, ohne etwas zu speichern. */
    private void pruefeAnlegen(ProjektDaten daten, boolean gueltig, Feld feld) {
        if (gueltig) {
            service.anlegen(Rolle.ADMIN, daten);
            verify(repository).save(any());
        } else {
            assertThatThrownBy(() -> service.anlegen(Rolle.ADMIN, daten))
                    .isInstanceOfSatisfying(ProjektEingabeException.class,
                            fehler -> assertThat(fehler.feld()).isEqualTo(feld));
            verifyNoInteractions(repository);
        }
    }
}
