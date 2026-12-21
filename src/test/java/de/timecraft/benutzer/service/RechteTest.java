package de.timecraft.benutzer.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.NichtAngemeldetException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import org.junit.jupiter.api.Test;

/**
 * Testet die Rechte je Rolle (QA-A-01), die die Services vor jeder Funktion prüfen.
 * Je Äquivalenzklasse reicht ein Vertreter.
 *
 * @author Leon-Selim Kannenberg
 */
class RechteTest {

    /** Admin darf, andere Rolle wird abgewiesen, ohne Anmeldung kommt „nicht angemeldet“. */
    @Test
    void nurDerAdminDarfMitarbeiterAnlegen() {
        // Gültig: Admin
        assertDoesNotThrow(() -> Rechte.nurAdmin(Rolle.ADMIN));

        // Ungültig: andere Rolle
        assertThrows(ZugriffVerweigertException.class, () -> Rechte.nurAdmin(Rolle.MITARBEITER));

        // Ungültig: nicht angemeldet
        assertThrows(NichtAngemeldetException.class, () -> Rechte.nurAdmin(null));
    }

    /** Projektleitung darf die Liste sehen, ein Mitarbeiter nicht. */
    @Test
    void projektleitungDarfMitarbeiterlisteSehen() {
        // Gültig: Projektleitung
        assertDoesNotThrow(() -> Rechte.projektleitungOderAdmin(Rolle.PROJEKTLEITUNG));

        // Ungültig: Mitarbeiter
        assertThrows(ZugriffVerweigertException.class, () -> Rechte.projektleitungOderAdmin(Rolle.MITARBEITER));
    }
}
