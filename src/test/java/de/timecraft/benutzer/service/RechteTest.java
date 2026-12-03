package de.timecraft.benutzer.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.NichtAngemeldetException;
import de.timecraft.geruest.common.ZugriffVerweigertException;
import org.junit.jupiter.api.Test;

/**
 * Testet die Rechte je Rolle (QA-A-01), die die Services vor jeder Funktion prüfen.
 *
 * @author Leon-Selim Kannenberg
 */
class RechteTest {

    @Test
    void nurDerAdminDarfMitarbeiterVerwalten() {
        assertDoesNotThrow(() -> Rechte.nurAdmin(Rolle.ADMIN));
        assertThrows(ZugriffVerweigertException.class, () -> Rechte.nurAdmin(Rolle.PROJEKTLEITUNG));
        assertThrows(ZugriffVerweigertException.class, () -> Rechte.nurAdmin(Rolle.MITARBEITER));
    }

    @Test
    void ohneAnmeldungGehtNichts() {
        assertThrows(NichtAngemeldetException.class, () -> Rechte.nurAdmin(null));
        assertThrows(NichtAngemeldetException.class, () -> Rechte.projektleitungOderAdmin(null));
    }
}
